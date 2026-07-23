/*
 * ============================================================================
 * MemoryService.java — 分层记忆系统（核心服务）
 * ============================================================================
 *
 * 【功能定位】
 * 这是项目"记忆系统"的核心，负责：
 *   ① 对话消息的持久化与查询（chat_messages 表）
 *   ② 用户画像的读写与维护（user_profiles 表）
 *   ③ System Prompt 组装——每次对话前把用户画像+规划+执行数据拼成一段文本
 *   ④ 自笔记机制——对话中自动触发 LLM 总结更新用户画像
 *   ⑤ 信息包导出——供 Agent 切换时续接上下文
 *   ⑥ 日报 prompt 组装与日报保存
 *
 * 【答辩要点——需求层面】
 * AI 每次对话都能"记住"用户是谁，靠的不是大模型的固有记忆，
 * 而是在每次调用 API 之前，从数据库实时查询用户的完整信息，
 * 拼到 System Prompt 里告诉 AI。这样即使换模型（DeepSeek/GPT/Claude），
 * 只要 System Prompt 格式一致，AI 就能"认识"用户。
 *
 * 【分层记忆结构】
 *   第一层（核心画像）: user_profiles 表 — 目标/背景/强弱项（结构化存储）
 *   第二层（动态状态）: plans + plan_tasks — 当前规划摘要
 *   第三层（执行数据）: task_completions + pomodoro_records — 今日/本周执行
 *   第四层（变更历史）: task_change_log — 近期手动调整记录
 *   第五层（Agent报告）: agent_reports — 定制 Agent 的能力简报
 *
 * 【数据流——System Prompt 组装路径】
 * assembleSystemPrompt(userId)
 *   → buildFullPrompt(userId, profile)
 *     → userProfileMapper.findByUserId()     ← 用户画像
 *     → planMapper.findByUserIdAndStatus()    ← 当前规划
 *     → planPhaseMapper.findByPlanId()        ← 阶段列表
 *     → planTaskMapper.findByPhaseId()        ← 任务明细
 *     → taskCompletionMapper...               ← 完成状态
 *     → taskChangeLogService.getRecentChanges() ← 变更记录
 *     → pomodoroRecordMapper.getStats()       ← 番茄钟统计
 *     → agentReportMapper.findNewByUserId()   ← Agent 报告
 *     → 拼成一段完整文本返回
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.ChatMessage;
import com.aethel.entity.ConversationSummary;
import com.aethel.entity.DailyReport;
import java.io.IOException;
import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PomodoroRecord;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskChangeLog;
import com.aethel.entity.TaskCompletion;
import com.aethel.entity.Todo;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
import com.aethel.mapper.ChatMessageMapper;
import com.aethel.mapper.ConversationSummaryMapper;
import com.aethel.mapper.DailyReportMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import com.aethel.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;

/**
 * 记忆系统业务逻辑
 *
 * <p>提供对话记录的持久化和查询功能，用于恢复对话上下文和分析用户行为模式。
 * 版本 2.0 扩展：新增用户画像（{@link UserProfile}）的读写、System Prompt 组装、
 * 信息包导出等功能，实现分层记忆系统。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryService {

    /* ====================================================================
     * 依赖注入（共 16 个依赖，覆盖所有数据源）
     * ====================================================================
     * 【数据层 Mapper】
     * chatMessageMapper      — chat_messages 表（对话消息）
     * userProfileMapper      — user_profiles 表（用户画像）
     * planMapper             — plans 表（规划）
     * planPhaseMapper        — plan_phases 表（阶段）
     * planTaskMapper         — plan_tasks 表（任务）
     * todoMapper             — todos 表（手动 Todo）
     * taskCompletionMapper   — task_completions 表（完成记录）
     * pomodoroRecordMapper   — pomodoro_records 表（番茄钟记录）
     * agentReportMapper      — agent_reports 表（定制 Agent 报告）
     * agentMapper            — agents 表（定制 Agent）
     * dailyReportMapper      — daily_reports 表（日报）
     *
     * 【业务 Service】
     * taskChangeLogService   — 变更日志系统
     * llmService             — 大模型 API 调用
     * infoPackageUpdateService — 信息包完整更新
     * taskAggregationService — 任务聚合（Todo/日历/报告统一口径）
     * ====================================================================
     */
    private final ChatMessageMapper chatMessageMapper;
    private final UserProfileMapper userProfileMapper;
    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TodoMapper todoMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final TaskChangeLogService taskChangeLogService;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final AgentReportMapper agentReportMapper;
    private final AgentMapper agentMapper;
    private final DailyReportMapper dailyReportMapper;
    private final ConversationSummaryMapper conversationSummaryMapper;
    private final LLMService llmService;
    private final InfoPackageUpdateService infoPackageUpdateService;
    private final TaskAggregationService taskAggregationService;
    private final UserDateService userDateService;

    /*
     * 自笔记机制（Fix 8 引入，Session 21 扩展为全字段更新）
     * ─────────────────────────────────────────────────────────────
     * userMessageCounter   — 每个用户的累积消息计数
     * userLastSelfNote     — 每个用户的上次自笔记触发时间
     * SELF_NOTE_...        — 触发阈值：5 条消息 + 2 小时间隔
     * 逻辑：每次 chat() 末尾调用 maybeTriggerSelfNote()，
     *       检查是否达到阈值，达到则调 LLM 总结更新画像。
     *       如果有 Agent 新报告则跳过阈值检查立即触发。
     */
    private final Map<String, Integer> userMessageCounter = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> userLastSelfNote = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int SELF_NOTE_MESSAGE_THRESHOLD = 5;
    private static final long SELF_NOTE_COOLDOWN_HOURS = 2;

    /**
     * 获取指定会话的全部消息（按时间正序）。
     */
    public List<ChatMessage> getConversationMessages(String conversationId, String userId) {
        List<ChatMessage> messages = chatMessageMapper.findByConversationId(conversationId, userId);
        messages.sort(Comparator.comparing(ChatMessage::getCreatedAt));
        return messages;
    }

    /**
     * 保存一条对话消息。
     *
     * @param userId         用户 ID
     * @param conversationId 会话 ID
     * @param role           角色（user / assistant）
     * @param content        消息内容
     * @return 保存后的消息实体
     */
    public ChatMessage saveMessage(String userId, String conversationId, String role, String content) {
        ChatMessage msg = new ChatMessage();
        msg.setUserId(userId);
        msg.setConversationId(conversationId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(msg);
        return msg;
    }

    /**
     * 获取用户最近的对话历史。
     *
     * @param limit 返回的会话数量
     * @return 包含 conversations 列表和 total 计数的 Map
     */
    public Map<String, Object> getRecentConversations(int limit) {
        String userId = getCurrentUserId();
        List<String> convIds = chatMessageMapper.findRecentConversations(userId, limit);

        List<Map<String, Object>> conversations = new ArrayList<>();
        for (String convId : convIds) {
            List<ChatMessage> messages = chatMessageMapper.findByConversationId(convId, userId);
            if (messages.isEmpty()) continue;

            List<Map<String, String>> msgList = new ArrayList<>();
            for (ChatMessage msg : messages) {
                Map<String, String> m = new LinkedHashMap<>();
                m.put("role", msg.getRole());
                m.put("content", msg.getContent());
                msgList.add(m);
            }

            Map<String, Object> conv = new LinkedHashMap<>();
            conv.put("conversation_id", convId);
            conv.put("created_at", messages.get(0).getCreatedAt().toString());
            conv.put("messages", msgList);
            conversations.add(conv);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conversations", conversations);
        result.put("total", conversations.size());
        return result;
    }

    // ============================================================
    // 版本 2.0 — 用户画像（UserProfile）相关方法
    // ============================================================

    /**
     * 获取用户完整画像。
     *
     * @param userId 用户 ID
     * @return 用户画像，不存在时返回 null
     */
    public UserProfile getUserProfile(String userId) {
        return userProfileMapper.findByUserId(userId);
    }

    /**
     * 创建或更新用户画像。
     * <p>如果用户已有画像则更新，否则新建。</p>
     *
     * @param userId  用户 ID
     * @param profile 新的画像数据（非 null 字段将被写入）
     * @return 保存后的用户画像
     */
    public UserProfile saveUserProfile(String userId, UserProfile profile) {
        UserProfile existing = userProfileMapper.findByUserId(userId);
        profile.setUserId(userId);
        profile.setLastUpdated(LocalDateTime.now());

        if (existing != null) {
            profile.setProfileId(existing.getProfileId());
            profile.setCreatedAt(existing.getCreatedAt());
            // 版本递增
            String currentVer = existing.getVersion() != null ? existing.getVersion() : "v1.0";
            profile.setVersion(incrementVersion(currentVer));
            userProfileMapper.updateById(profile);
        } else {
            profile.setCreatedAt(LocalDateTime.now());
            if (profile.getVersion() == null) {
                profile.setVersion("v1.0");
            }
            userProfileMapper.insert(profile);
        }
        return profile;
    }

    /*
     * ========================================================================
     * assembleSystemPrompt() — System Prompt 组装（分层记忆系统的核心入口）
     * ========================================================================
     *
     * 【答辩重点——需求层面】
     * 这个方法是"分层记忆系统"的核心出口。每次用户发送消息时，
     * AgentController.chat() 都会先调这个方法，把用户的完整信息
     * 拼成一段文本，作为 System Prompt 传给大模型。
     *
     * 最终 AI 收到的是这样的 prompt（简化示例）：
     * ┌─────────────────────────────────────────────────────┐
     * │  你是用户的私人规划 Agent...                         │
     * │                                                    │
     * │  【用户目标】                                        │
     * │  终极目标：考研408，目标350+                          │
     * │                                                    │
     * │  【当前规划】                                        │
     * │  基础攻坚期（进行中） 2026-07-01 ~ 2026-09-30        │
     * │    每日任务：背单词(30min) ✅ 高数看课(2h) ❌       │
     * │                                                    │
     * │  【用户操作记录】                                    │
     * │  调整基础阶段每日任务 | 来源：manual | 时间：2026-...│
     * │                                                    │
     * │  【定制Agent能力报告】                               │
     * │  英语教练：推断题薄弱，建议每日专项训练                │
     * └─────────────────────────────────────────────────────┘
     *
     * 【技术链路】
     *   assembleSystemPrompt(userId)
     *     ├─ userProfileMapper.findByUserId()  → 用户画像
     *     ├─ 找到吗？
     *     │  ├─ 没找到 → buildBasePrompt()  ← 简短版本，引导用户创建规划
     *     │  └─ 找到 → buildFullPrompt()    ← 完整版本
     *     │       ├─ 【用户目标】 Part 1: goal/targetSchool/background
     *     │       ├─ 【当前状态】 Part 2: currentPhase/dailyCapacity
     *     │       ├─ 【用户信息包】 Part 3: summary 叙事文本
     *     │       ├─ 【认知标签】 Part 4: strengthTags/weaknessTags
     *     │       ├─ 【当前规划】 Part 5: 阶段列表 + 进行中阶段任务明细
     *     │       ├─ 【用户操作记录】 Part 6: 24h内 task_change_log
     *     │       ├─ 【定制Agent能力报告】 Part 7: new 状态报告
     *     │       ├─ 【今日任务快照】 Part 8: 手动Todo+规划任务+完成状态
     *     │       └─ 【本周执行数据】 Part 9: 完成率/连续未完成/周环比
     *     └─ 返回拼接后的完整 prompt 字符串
     *
     * 【数据结构——涉及的表】
     *   user_profiles     → 用户画像
     *   plans             → 规划
     *   plan_phases       → 阶段
     *   plan_tasks        → 任务
     *   task_completions  → 完成状态
     *   task_change_log   → 变更记录
     *   pomodoro_records  → 番茄钟统计
     *   todos             → 手动 Todo
     *   agent_reports     → Agent 报告
     *
     * 【设计要点】
     * - 任何查询异常都降级到 base prompt，保证对话不中断
     * - 没有用户画像时引导用户创建规划（冷启动）
     * ========================================================================
     */
    public String assembleSystemPrompt(String userId) {
        UserProfile profile;
        try {
            profile = userProfileMapper.findByUserId(userId);
        } catch (Exception e) {
            log.warn("查询用户画像失败，使用基础 prompt: {}", e.getMessage());
            return buildBasePrompt();
        }

        if (profile == null) {
            return buildBasePrompt();
        }

        // 整个"有 profile"分支加 try-catch，防止任何查询异常导致对话不可用
        try {
            return buildFullPrompt(userId, profile);
        } catch (Exception e) {
            log.error("构建完整 System Prompt 失败，降级到基础 prompt: {}", e.getMessage(), e);
            return buildBasePrompt();
        }
    }

    /*
     * ========================================================================
     * buildBasePrompt() — 无画像时的基础 prompt
     * ========================================================================
     * 新用户首次进入对话时，还没有 user_profiles 记录。
     * 这个 prompt 告诉 AI "用户是新人，引导他创建规划"。
     * 不输出 JSON/标签，只用自然语言交流。
     * ========================================================================
     */
    private String buildBasePrompt() {
        String today = java.time.LocalDate.now().toString();
        return "你是用户的私人规划 Agent，帮助用户制定和执行长期学习规划。\n"
                + "当前日期：" + today + "\n\n"
                + "你正在逐步了解用户，目前还没有完整的用户画像。\n\n"
                + "如果用户想确认或保存规划，请用自然语言总结规划要点，并提醒用户点击对话栏上方的「确认AI规划」按钮。"
                + "不要输出 JSON 或任何机器可读的规划标签。";
    }

    /*
     * ========================================================================
     * buildFullPrompt() — 完整 prompt（有用户画像时）
     * ========================================================================
     *
     * 【需求层面】
     * 这个方法拼接了 9 个信息块，告诉 AI 用户的完整情况。
     * 每个块都是实时从数据库查询的，不是缓存。
     *
     * 输出结构（按出现顺序）：
     *   ① 【用户目标】终极目标/学校/专业/背景
     *   ② 【当前状态】当前阶段/每日可用小时
     *   ③ 【用户信息包】summary 叙事文本（由 LLM 生成）
     *   ④ 【认知标签】优势/待加强（含置信度）
     *   ⑤ 【当前规划】各阶段状态 + 进行中阶段的任务明细 + 完成状态
     *   ⑥ 【用户操作记录】24h 内 task_change_log
     *   ⑦ 【定制Agent能力报告】new 状态的报告
     *   ⑧ 【今日任务快照】手动 Todo + 规划每日任务 + 完成率
     *   ⑨ 【本周执行数据】周完成率/连续未完成/周环比/各科专注时长
     *
     * 【技术要点】
     * - 用到 N+1 优化：14 天范围的 todo + completion 用 2 次 SQL 批量查完
     *   替代以前每天单独查询的 N 次调用
     * - 所有查询都有 safeList() 包裹 + try-catch 兜底
     * - prompt 总长度可能几百到一千多 token
     * ========================================================================
     */
    private String buildFullPrompt(String userId, UserProfile profile) {
        StringBuilder sb = new StringBuilder();
        long mark = System.currentTimeMillis();
        log.debug("buildFullPrompt: start for user={}", userId);

        try {
            String currentDate = userDateService.getToday(userId).toString();
            sb.append("你是用户的私人规划 Agent，帮助用户制定和执行长期学习规划。\n");
            sb.append("当前日期：").append(currentDate).append("\n\n");
            sb.append("以下是关于用户的完整信息，请基于此提供个性化协助：\n\n");

            // ── Part 1: 用户目标 ──
            sb.append("【用户目标】\n");
            sb.append("- 终极目标：").append(nullToEmpty(profile.getGoal())).append("\n");
            if (profile.getTargetSchool() != null) {
                sb.append("- 目标院校：").append(profile.getTargetSchool()).append("\n");
            }
            if (profile.getTargetMajor() != null) {
                sb.append("- 目标专业：").append(profile.getTargetMajor()).append("\n");
            }
            if (profile.getBackground() != null) {
                sb.append("- 个人背景：").append(profile.getBackground()).append("\n");
            }
            sb.append("\n");

            // ── Part 2: 当前状态 ──
            sb.append("【当前状态】\n");
            if (profile.getCurrentPhase() != null) {
                sb.append("- 当前阶段：").append(profile.getCurrentPhase()).append("\n");
            }
            if (profile.getDailyCapacity() != null) {
                sb.append("- 每日可用：").append(profile.getDailyCapacity()).append("h\n");
            }
            sb.append("\n");

            // ── Part 3: 信息包摘要（v2.1 叙事文本，优先使用） ──
            if (profile.getSummary() != null && !profile.getSummary().isBlank()) {
                sb.append("【用户信息包】\n").append(profile.getSummary()).append("\n\n");
            }

            // ── Part 4: 认知标签（v2.3 优化：JSON → 自然语言格式化） ──
            sb.append("【认知标签】\n");
            if (profile.getStrengthTags() != null && !profile.getStrengthTags().isBlank()) {
                sb.append("- 优势：").append(formatTagJson(profile.getStrengthTags())).append("\n");
            }
            if (profile.getWeaknessTags() != null && !profile.getWeaknessTags().isBlank()) {
                sb.append("- 待加强：").append(formatTagJson(profile.getWeaknessTags())).append("\n");
            }
            sb.append("\n");

            // ── Part 4: 当前规划（v2.1） ──
            {
                List<Plan> activePlans = safeList(planMapper.findByUserIdAndStatus(userId, "active"));
                if (!activePlans.isEmpty()) {
                    Plan plan = activePlans.get(0);
                    List<PlanPhase> phases = safeList(planPhaseMapper.findByPlanId(plan.getPlanId()));
                    sb.append("【当前规划】\n");
                    sb.append("- 目标：").append(nullToEmpty(plan.getGoal())).append("\n");
                    sb.append("- 版本：").append(nullToEmpty(plan.getVersion())).append("\n");
                    if (!phases.isEmpty()) {
                        sb.append("- 阶段列表：\n");
                        LocalDate today = userDateService.getToday(userId);
                        for (PlanPhase ph : phases) {
                            String status = "待开始";
                            if (ph.getEndDate() != null && today.isAfter(ph.getEndDate())) status = "已完成";
                            else if (ph.getStartDate() != null && !today.isBefore(ph.getStartDate())) status = "进行中";
                            sb.append("  · ").append(nullToEmpty(ph.getName()))
                                    .append(" (").append(status).append(")")
                                    .append(ph.getStartDate() != null ? " " + ph.getStartDate() : "")
                                    .append(ph.getEndDate() != null ? " ~ " + ph.getEndDate() : "")
                                    .append("\n");
                            // 进行中的阶段展示任务明细
                            if ("进行中".equals(status)) {
                                List<PlanTask> allTasks = safeList(planTaskMapper.findByPhaseId(ph.getPhaseId())).stream()
                                        .filter(t -> t.getEffectiveEndDate() == null || !t.getEffectiveEndDate().isBefore(today))
                                        .toList();
                                // 每日任务
                                List<PlanTask> dailies = allTasks.stream()
                                        .filter(t -> "daily_recurring".equals(t.getTaskCategory()))
                                        .toList();
                                if (!dailies.isEmpty()) {
                                    sb.append("    每日任务：\n");
                                    for (PlanTask dt : dailies) {
                                        int ignored = taskCompletionMapper.countIgnoredByUserAndTaskAndDate(
                                                userId, dt.getTaskId(), today);
                                        if (ignored > 0) continue; // 已忽略的不展示
                                        int done = taskCompletionMapper.countCompletedByUserAndTaskAndDate(
                                                userId, dt.getTaskId(), today);
                                        sb.append("    · ").append(nullToEmpty(dt.getTitle()));
                                        if (dt.getEstimatedMinutes() != null)
                                            sb.append(" (").append(dt.getEstimatedMinutes()).append("min)");
                                        sb.append(" ").append(done > 0 ? "✅" : "❌");
                                        sb.append("\n");
                                    }
                                }
                                // 周任务
                                List<PlanTask> weeklyTasks = allTasks.stream()
                                        .filter(t -> "weekly".equals(t.getTaskCategory()))
                                        .toList();
                                if (!weeklyTasks.isEmpty()) {
                                    sb.append("    周任务（按周几执行）：\n");
                                    for (PlanTask wt : weeklyTasks) {
                                        sb.append("    · ").append(nullToEmpty(wt.getTitle()));
                                        if (wt.getEstimatedMinutes() != null)
                                            sb.append(" (").append(wt.getEstimatedMinutes()).append("min)");
                                        if (wt.getWeeklySchedule() != null)
                                            sb.append(" [").append(wt.getWeeklySchedule()).append("]");
                                        sb.append("\n");
                                    }
                                }
                                // 里程碑
                                List<PlanTask> milestones = allTasks.stream()
                                        .filter(t -> "milestone".equals(t.getTaskCategory()))
                                        .toList();
                                if (!milestones.isEmpty()) {
                                    sb.append("    重要节点：\n");
                                    for (PlanTask ms : milestones) {
                                        sb.append("    · ").append(nullToEmpty(ms.getTitle()));
                                        if (ms.getMilestoneDate() != null)
                                            sb.append(" (").append(ms.getMilestoneDate()).append(")");
                                        sb.append("\n");
                                    }
                                }
                            }
                        }
                    }
                    sb.append("\n");
                }
            } log.trace("buildFullPrompt: Part 4 done, elapsed={}ms", System.currentTimeMillis() - mark);

            // ── Part 6: 用户操作变更记录（task_change_log，最近24h最多30条） ──
            /*
             * 为什么需要这部分？
             * 用户可能在规划页手动编辑了阶段/任务，AI 如果不读到这些变更，
             * 就不知道用户已经做了什么调整。task_change_log 记录了每次手动操作
             * （字段级：改了哪个字段、旧值、新值），AI 读到后可以主动询问：
             * "我注意到你把每日时长从6h调到了8h，最近学习强度加大了？"
             */
            List<TaskChangeLog> recentChanges = taskChangeLogService.getRecentChanges(userId);
            if (!recentChanges.isEmpty()) {
                sb.append("【用户操作记录】\n");
                for (TaskChangeLog ch : recentChanges) {
                    sb.append("- ").append(nullToEmpty(ch.getSummary()))
                            .append(" | 来源：").append(nullToEmpty(ch.getSource()))
                            .append(" | 时间：").append(ch.getCreatedAt() != null ? ch.getCreatedAt().toLocalDate() : "")
                            .append("\n");
                }
                sb.append("\n");
            }

            // ── Part 7: 定制 Agent 能力报告（每个关联主目标的 Agent 的最新报告） ──
            /*
             * 定制 Agent（如"英语教练"）可以生成能力报告，同步给主 Agent。
             * 主 Agent 在 System Prompt 中读到这些报告后，可以在对话中主动提及：
             * "我注意到英语教练说你推断题薄弱，要不要调整一下计划？"
             *
             * 状态说明：
             *   new              → 刚生成，尚未被主 Agent 讨论过
             *   in_info_package  → 已纳入信息包（已讨论过）
             *   archived         → 被更新报告取代
             */
            try {
                List<com.aethel.entity.Agent> linkedAgents = agentMapper.findLinkedByUserId(userId);
                if (!linkedAgents.isEmpty()) {
                    sb.append("【定制Agent能力报告】\n");
                    for (var agent : linkedAgents) {
                        com.aethel.entity.AgentReport latest = agentReportMapper.findLatestByAgentId(agent.getAgentId());
                        if (latest == null) continue;

                        sb.append("- Agent：").append(nullToEmpty(agent.getName())).append("（").append(nullToEmpty(agent.getRole())).append("）\n");
                        sb.append("  报告类型：").append(nullToEmpty(latest.getReportType())).append("\n");
                        sb.append("  生成时间：").append(latest.getCreatedAt() != null ? latest.getCreatedAt().toLocalDate() : "未知").append("\n");
                        if (latest.getPeriodStart() != null && latest.getPeriodEnd() != null) {
                            sb.append("  统计周期：").append(latest.getPeriodStart()).append(" ~ ").append(latest.getPeriodEnd()).append("\n");
                        }

                        if ("new".equals(latest.getStatus())) {
                            sb.append("  📌 状态：新报告（尚未讨论）\n");
                        }

                        if (latest.getTacticalSuggestion() != null && !latest.getTacticalSuggestion().isBlank()) {
                            sb.append("  策略建议：").append(latest.getTacticalSuggestion()).append("\n");
                        }
                        if (latest.getWeaknessTags() != null && !latest.getWeaknessTags().isBlank()) {
                            sb.append("  待加强项：").append(latest.getWeaknessTags()).append("\n");
                        }
                    }
                    sb.append("\n");
                }
            } catch (Exception e) {
                log.warn("加载定制Agent报告失败: {}", e.getMessage());
            }

            // ⚡ 能力报告须知：紧挨着报告数据
            sb.append("【Agent能力报告须知】⚠️ 优先级：高\n");
            sb.append("当系统提供了【定制Agent能力报告】时，请检查报告中是否有状态为“新报告（尚未讨论）”的报告。\n");
            sb.append("如果有，在对话开始时主动向用户提及，例如：“我注意到 Nico（英语教练）更新了能力评估报告，报告提到你最近在长难句分析方面有些薄弱……”。\n");
            sb.append("【用户操作记录】中如果有手动变更，主动询问用户变更原因。\n\n");

            LocalDate today = userDateService.getToday(userId);
            appendDailyTaskSnapshot(sb, userId, today);

            // ── Part 6.5: 本周执行数据（Fix 7: 周完成率/连续未完成/周环比/各科时长） ──
            // 优化: 14 天的 Todo+Completion 各 1 次批量查完，内存中构建日 map
            LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
            LocalDate weekEnd = today.with(java.time.DayOfWeek.SUNDAY);
            LocalDate lastWeekStart = weekStart.minusDays(7);
            LocalDate lastWeekEnd = weekEnd.minusDays(7);
            LocalDate streakStart = today.minusDays(14);

            // 批量查询 14 天范围（一次查完，替代 N 次逐日查询）
            List<Todo> rangeTodos = safeList(todoMapper.findByUserIdAndDueDateBetween(userId, streakStart, today));
            List<TaskCompletion> rangeCompletions = safeList(taskCompletionMapper.findByUserIdAndDateRange(userId, streakStart, today));

            // 按日期分组建索引
            Map<LocalDate, List<Todo>> todosByDay = rangeTodos.stream()
                    .filter(t -> t.getDueDate() != null)
                    .collect(java.util.stream.Collectors.groupingBy(Todo::getDueDate));
            Map<LocalDate, List<TaskCompletion>> compsByDay = rangeCompletions.stream()
                    .collect(java.util.stream.Collectors.groupingBy(com.aethel.entity.TaskCompletion::getCompletionDate));

            // 本周统计
            List<Todo> weekTodos = safeList(todosByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(weekStart) && !e.getKey().isAfter(weekEnd))
                    .flatMap(e -> e.getValue().stream())
                    .toList());
            long weekTodoTotal = weekTodos.size();
            long weekTodoComplete = weekTodos.stream().filter(t -> "completed".equals(t.getStatus())).count();
            long weekCompletionTotal = compsByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(weekStart) && !e.getKey().isAfter(weekEnd))
                    .mapToLong(e -> e.getValue().size()).sum();
            long weekCompletionDone = compsByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(weekStart) && !e.getKey().isAfter(weekEnd))
                    .flatMap(e -> e.getValue().stream())
                    .filter(c -> Boolean.TRUE.equals(c.getCompleted())).count();

            long weekTotalItems = weekTodoTotal + weekCompletionTotal;
            long weekTotalDone = weekTodoComplete + weekCompletionDone;
            double weekRate = weekTotalItems > 0 ? (double) weekTotalDone / weekTotalItems * 100 : 0;

            // 上周统计（从 batch 数据中按日期过滤）
            long lastWeekTodoTotal = todosByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(lastWeekStart) && !e.getKey().isAfter(lastWeekEnd))
                    .mapToLong(e -> e.getValue().size()).sum();
            long lastWeekTodoComplete = todosByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(lastWeekStart) && !e.getKey().isAfter(lastWeekEnd))
                    .flatMap(e -> e.getValue().stream())
                    .filter(t -> "completed".equals(t.getStatus())).count();
            long lastWeekCompletionTotal = compsByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(lastWeekStart) && !e.getKey().isAfter(lastWeekEnd))
                    .mapToLong(e -> e.getValue().size()).sum();
            long lastWeekCompletionDone = compsByDay.entrySet().stream()
                    .filter(e -> !e.getKey().isBefore(lastWeekStart) && !e.getKey().isAfter(lastWeekEnd))
                    .flatMap(e -> e.getValue().stream())
                    .filter(c -> Boolean.TRUE.equals(c.getCompleted())).count();

            long lastWeekTotalItems = lastWeekTodoTotal + lastWeekCompletionTotal;
            long lastWeekTotalDone = lastWeekTodoComplete + lastWeekCompletionDone;
            double lastWeekRate = lastWeekTotalItems > 0 ? (double) lastWeekTotalDone / lastWeekTotalItems * 100 : 0;
            double weekChange = lastWeekRate > 0 ? weekRate - lastWeekRate : 0;

            // 连续未完成天数（从 batch 数据的内存 map 计算，0 额外查询）
            int incompleteStreak = 0;
            for (int i = 1; i <= 14; i++) {
                LocalDate checkDate = today.minusDays(i);
                long dayTotal = todosByDay.getOrDefault(checkDate, List.of()).size()
                        + compsByDay.getOrDefault(checkDate, List.of()).size();
                long dayDone = todosByDay.getOrDefault(checkDate, List.of()).stream()
                        .filter(t -> "completed".equals(t.getStatus())).count()
                        + compsByDay.getOrDefault(checkDate, List.of()).stream()
                                .filter(c -> Boolean.TRUE.equals(c.getCompleted())).count();
                if (dayTotal > 0 && dayDone == 0) {
                    incompleteStreak++;
                } else if (dayTotal > 0 && dayDone > 0) {
                    break;
                }
            }

            LocalDateTime weekStartTime = weekStart.atStartOfDay();
            LocalDateTime weekEndTime = weekEnd.plusDays(1).atStartOfDay();
            List<PomodoroRecordMapper.TagStat> tagStats = safeList(pomodoroRecordMapper.getTagDistribution(userId, weekStartTime, weekEndTime));
            long totalSeconds = tagStats.stream().mapToLong(t -> t.count * 1500).sum();
            try {
                var statsList = pomodoroRecordMapper.getDailyStats(userId, weekStartTime, weekEndTime);
                if (statsList != null && !statsList.isEmpty()) {
                    totalSeconds = statsList.stream().mapToLong(s -> s.totalSeconds).sum();
                }
            } catch (Exception ignored) {}

            sb.append("【本周执行数据】\n");
            sb.append("- 本周完成率：").append(String.format("%.1f", weekRate)).append("%")
                    .append("（").append(weekTotalDone).append("/").append(weekTotalItems).append("）\n");
            if (lastWeekTotalItems > 0) {
                String trend = weekChange >= 0 ? "↑" : "↓";
                sb.append("- 对比上周：").append(trend).append(" ").append(String.format("%+.1f", weekChange)).append("%")
                        .append("（上周 ").append(String.format("%.1f", lastWeekRate)).append("%）\n");
            }
            if (incompleteStreak > 0) {
                sb.append("- 连续未完成：").append(incompleteStreak).append(" 天\n");
            }
            if (tagStats != null && !tagStats.isEmpty()) {
                sb.append("- 各科专注时长分布：\n");
                for (PomodoroRecordMapper.TagStat tag : tagStats) {
                    sb.append("  · ").append(nullToEmpty(tag.tag)).append("：").append(tag.count).append(" 次\n");
                }
            }
            if (totalSeconds > 0) {
                sb.append("- 本周专注总时长：").append(totalSeconds / 60).append(" 分钟\n");
            }
            sb.append("\n");

            // ── Part 7: 策略与风险 ──
            if (profile.getStrategyNotes() != null) {
                sb.append("【核心策略】\n").append(profile.getStrategyNotes()).append("\n\n");
            }
            if (profile.getRiskFactors() != null && !profile.getRiskFactors().isBlank()) {
                sb.append("【当前风险点】\n").append(profile.getRiskFactors()).append("\n\n");
            }

            sb.append("\n\n【完成率计算说明】\n");
            sb.append("本系统的完成率采用时间加权方式计算：\n");
            sb.append("- 每个任务的完成率 = min(实际番茄钟时长, 预计时长) / 预计时长 × 100%\n");
            sb.append("- 总完成率 = 所有任务实际番茄钟总时长 / 所有任务预计总时长 × 100%\n");
            sb.append("- 已忽略的任务不计入完成率。\n");

            sb.append("请基于以上信息，为用户提供个性化的学习规划和执行建议。");
            if (profile.getWeaknessTags() != null && !profile.getWeaknessTags().isBlank()) {
                sb.append("特别关注待加强项的提升。");
            }

            sb.append("\n\n【规划确认方式】\n");
            sb.append("如果用户想确认、保存或更新规划，请用自然语言总结当前规划要点，并提醒用户点击对话栏上方的「确认AI规划」按钮。\n");
            sb.append("不要输出 JSON 或其他机器可读的规划标签；规划草案由系统通过确认按钮单独提取。\n\n");

            log.debug("buildFullPrompt: complete for user={}, promptLen={}, elapsed={}ms",
                    userId, sb.length(), System.currentTimeMillis() - mark);
            return sb.toString();

        } catch (Exception e) {
            log.error("buildFullPrompt 构建失败 user={}, errorType={}, errorMsg={}",
                    userId, e.getClass().getSimpleName(), e.getMessage(), e);
            throw e; // 让外层 caller 的 try-catch 处理降级
        }
    }

    /** 安全包装 MyBatis 查询结果：防止返回 null 导致 NPE */
    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    private void appendDailyTaskSnapshot(StringBuilder sb, String userId, LocalDate date) {
        DailyTaskSnapshot snapshot = buildDailyTaskSnapshot(userId, date);

        // ── 批量查询当天番茄钟记录，按 task_id 聚合实际执行时间 ──
        Map<String, Long> actualMinutesByTaskId = new HashMap<>();
        long totalActualMinutes = 0;
        try {
            LocalDateTime[] todayRange = userDateService.getTodayRange(userId);
            List<PomodoroRecord> todayPomodoros = safeList(
                    pomodoroRecordMapper.findTodayByUserId(userId, todayRange[0], todayRange[1]));
            for (PomodoroRecord r : todayPomodoros) {
                if ("completed".equals(r.getStatus()) && r.getTaskId() != null) {
                    long sec = r.getDurationSeconds() != null ? r.getDurationSeconds() : 0;
                    long min = sec / 60;
                    actualMinutesByTaskId.merge(r.getTaskId(), min, Long::sum);
                    totalActualMinutes += min;
                }
            }
        } catch (Exception e) {
            log.warn("查询番茄钟实际时长失败: {}", e.getMessage());
        }

        sb.append("【今日任务快照】\n");
        sb.append("- 日期：").append(date).append("\n");
        sb.append("- 当前应执行任务：").append(snapshot.completed).append("/").append(snapshot.total).append(" 已完成")
                .append("（手动 ").append(snapshot.manual)
                .append("，每日规划 ").append(snapshot.dailyRecurring)
                .append("，周任务 ").append(snapshot.weekly).append("）\n");

        if (!snapshot.items.isEmpty()) {
            sb.append("- 明细：\n");
            long totalEstimated = 0;
            for (DailyTaskItem item : snapshot.items) {
                if (item.estimatedMinutes != null) totalEstimated += item.estimatedMinutes;

                sb.append("  ").append(item.completed ? "✅ " : "❌ ")
                        .append(item.title)
                        .append(" | 来源：").append(item.sourceLabel);
                if (item.phaseName != null && !item.phaseName.isBlank()) {
                    sb.append(" | 阶段：").append(item.phaseName);
                }
                if (item.estimatedMinutes != null) {
                    sb.append(" | 预计：").append(item.estimatedMinutes).append("min");
                }
                // v2.4: 显示重复周期
                if (item.repeatType != null && !item.repeatType.isBlank()) {
                    sb.append(" | 重复：").append(item.repeatType);
                    if (item.repeatConfig != null && !item.repeatConfig.isBlank()) {
                        sb.append("(").append(item.repeatConfig).append(")");
                    }
                }
                // ── 实际番茄钟时长 + 完成率 ──
                if (item.taskId != null && actualMinutesByTaskId.containsKey(item.taskId)) {
                    long actualMin = actualMinutesByTaskId.get(item.taskId);
                    sb.append(" | 实际：").append(actualMin).append("min");
                    if (item.estimatedMinutes != null && item.estimatedMinutes > 0) {
                        double rate = Math.min(100.0, (double) actualMin / item.estimatedMinutes * 100);
                        sb.append("（完成率 ").append(String.format("%.0f", rate)).append("%）");
                    }
                }
                sb.append("\n");
            }
            // ── 总预计 vs 总实际汇总行 ──
            sb.append("  ── 汇总：总预计 ").append(totalEstimated).append("min")
                    .append(" | 总实际 ").append(totalActualMinutes).append("min");
            if (totalEstimated > 0) {
                double totalRate = Math.min(100.0, (double) totalActualMinutes / totalEstimated * 100);
                sb.append(" | 时间加权完成率 ").append(String.format("%.1f", totalRate)).append("%");
            }
            sb.append("\n");
        }

        if (!snapshot.ignoredItems.isEmpty()) {
            sb.append("- 今日已忽略（不计入完成率）：\n");
            for (DailyTaskItem item : snapshot.ignoredItems) {
                sb.append("  · ").append(item.title).append(" | 来源：").append(item.sourceLabel).append("\n");
            }
        }
        sb.append("- 说明：以上为当前数据库在该日期的权威任务状态。完成率 = min(实际番茄钟, 预计时长) / 总预计时长（时间加权）。\n\n");
    }

    private DailyTaskSnapshot buildDailyTaskSnapshot(String userId, LocalDate date) {
        DailyTaskSnapshot snapshot = new DailyTaskSnapshot();
        TaskAggregationService.DailyTaskSnapshot source = taskAggregationService.getDailySnapshot(userId, date);
        snapshot.total = source.getTotal();
        snapshot.completed = source.getCompleted();
        snapshot.manual = source.getManual();
        snapshot.dailyRecurring = source.getDailyRecurring();
        snapshot.weekly = source.getWeekly();
        for (TaskAggregationService.TaskItem item : source.getItems()) {
            snapshot.items.add(toDailyTaskItem(item));
        }
        for (TaskAggregationService.TaskItem item : source.getIgnoredItems()) {
            snapshot.ignoredItems.add(toDailyTaskItem(item));
        }
        return snapshot;
    }

    private DailyTaskItem toDailyTaskItem(TaskAggregationService.TaskItem source) {
        DailyTaskItem item = new DailyTaskItem();
        item.title = nullToEmpty(source.getTitle());
        item.source = source.getSource();
        item.sourceLabel = source.getSourceLabel();
        item.completed = source.isCompleted();
        item.estimatedMinutes = source.getEstimatedMinutes();
        item.phaseName = source.getPhaseName();
        item.taskId = source.getTaskId();
        item.repeatType = source.getRepeatType();
        item.repeatConfig = source.getRepeatConfig();
        return item;
    }

    private DailyTaskSnapshot buildDailyTaskSnapshotLegacy(String userId, LocalDate date) {
        DailyTaskSnapshot snapshot = new DailyTaskSnapshot();
        Set<String> seenTitles = new HashSet<>();

        List<Todo> todos = safeList(todoMapper.findByUserIdAndDueDateBetween(userId, date, date));
        for (Todo todo : todos) {
            DailyTaskItem item = new DailyTaskItem();
            item.title = nullToEmpty(todo.getTitle());
            item.source = todo.getSource() != null ? todo.getSource() : "manual";
            item.sourceLabel = "manual".equals(item.source) ? "手动Todo" : item.source;
            item.completed = "completed".equals(todo.getStatus());
            item.estimatedMinutes = todo.getEstimatedMinutes();
            item.phaseName = todo.getStage();
            snapshot.items.add(item);
            snapshot.manual++;
            if (item.completed) snapshot.completed++;
            snapshot.total++;
            if (!item.title.isBlank()) seenTitles.add(item.title);
        }

        List<Plan> activePlans = safeList(planMapper.findByUserIdAndStatus(userId, "active"));
        for (Plan plan : activePlans) {
            List<PlanPhase> phases = safeList(planPhaseMapper.findActivePhasesByDate(plan.getPlanId(), date));
            for (PlanPhase phase : phases) {
                List<PlanTask> tasks = safeList(planTaskMapper.findByPhaseId(phase.getPhaseId()));
                for (PlanTask task : tasks) {
                    String category = task.getTaskCategory() != null ? task.getTaskCategory() : task.getType();
                    if (!"daily_recurring".equals(category) && !"daily".equals(category) && !"weekly".equals(category)) {
                        continue;
                    }
                    if ("weekly".equals(category) && !matchesWeeklySchedule(date, task.getWeeklySchedule())) {
                        continue;
                    }
                    String title = nullToEmpty(task.getTitle());
                    if (!title.isBlank() && seenTitles.contains(title)) {
                        continue;
                    }

                    int done = taskCompletionMapper.countCompletedByUserAndTaskAndDate(userId, task.getTaskId(), date);
                    int any = taskCompletionMapper.countAnyByUserAndTaskAndDate(userId, task.getTaskId(), date);

                    DailyTaskItem item = new DailyTaskItem();
                    item.title = title;
                    item.source = "weekly".equals(category) ? "weekly" : "daily_recurring";
                    item.sourceLabel = "weekly".equals(category) ? "周任务" : "每日规划";
                    item.completed = done > 0;
                    item.estimatedMinutes = task.getEstimatedMinutes();
                    item.phaseName = phase.getName();

                    if (any > 0 && done == 0) {
                        snapshot.ignoredItems.add(item);
                        continue;
                    }

                    snapshot.items.add(item);
                    if ("weekly".equals(category)) {
                        snapshot.weekly++;
                    } else {
                        snapshot.dailyRecurring++;
                    }
                    if (item.completed) snapshot.completed++;
                    snapshot.total++;
                    if (!title.isBlank()) seenTitles.add(title);
                }
            }
        }

        return snapshot;
    }

    private boolean matchesWeeklySchedule(LocalDate date, String weeklySchedule) {
        if (weeklySchedule == null || weeklySchedule.isBlank()) {
            return false;
        }
        DayOfWeek dow = date.getDayOfWeek();
        String dayName = dow.name().toLowerCase();
        if ("weekday".equalsIgnoreCase(weeklySchedule)) {
            return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
        }
        if ("weekend".equalsIgnoreCase(weeklySchedule)) {
            return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        }
        return Arrays.stream(weeklySchedule.split("[,，;；\\s]+"))
                .filter(s -> !s.isBlank())
                .anyMatch(s -> dayName.equals(s.trim().toLowerCase()));
    }

    private static class DailyTaskSnapshot {
        private final List<DailyTaskItem> items = new ArrayList<>();
        private final List<DailyTaskItem> ignoredItems = new ArrayList<>();
        private long total;
        private long completed;
        private long manual;
        private long dailyRecurring;
        private long weekly;
    }

    private static class DailyTaskItem {
        private String title;
        private String source;
        private String sourceLabel;
        private boolean completed;
        private Integer estimatedMinutes;
        private String phaseName;
        private String taskId;
        private String repeatType;
        private String repeatConfig;
    }

    private void appendSummaryUpdate(UserProfile profile, String updateText, LocalDateTime now) {
        if (updateText == null || updateText.isBlank()) {
            return;
        }
        String trimmed = updateText.trim();
        String tag = "【" + now.toLocalDate() + " 自笔记】";
        String existing = profile.getSummary() != null ? profile.getSummary().trim() : "";

        if (existing.contains(tag)) {
            int start = existing.indexOf(tag);
            int next = existing.indexOf("\n【", start + tag.length());
            if (next >= 0) {
                existing = existing.substring(0, start) + tag + "\n" + trimmed + "\n" + existing.substring(next);
            } else {
                existing = existing.substring(0, start) + tag + "\n" + trimmed;
            }
            profile.setSummary(existing.trim());
            return;
        }

        if (existing.isBlank()) {
            profile.setSummary(tag + "\n" + trimmed);
        } else {
            profile.setSummary(existing + "\n\n" + tag + "\n" + trimmed);
        }
    }

    /**
     * 导出完整 Agent 信息包（JSON 格式）。
     * <p>用于 Agent 切换或上下文用尽时的续接。包含用户画像、当前规划摘要、关键节点。</p>
     *
     * @param userId 用户 ID
     * @return 信息包 JSON 字符串，无画像时返回 null
     */
    public Map<String, Object> exportAgentInfoPackageAsMap(String userId) {
        UserProfile profile = userProfileMapper.findByUserId(userId);
        if (profile == null) {
            return null;
        }

        Map<String, Object> infoPackage = new LinkedHashMap<>();
        infoPackage.put("info_package_id", UUID.randomUUID().toString());
        infoPackage.put("generated_at", LocalDateTime.now().toString());
        infoPackage.put("user_id", userId);

        // Part 2: 用户画像
        Map<String, Object> part2 = new LinkedHashMap<>();
        part2.put("goal", profile.getGoal());
        part2.put("target_school", profile.getTargetSchool());
        part2.put("target_major", profile.getTargetMajor());
        part2.put("background", profile.getBackground());
        part2.put("strength_tags", profile.getStrengthTags());
        part2.put("weakness_tags", profile.getWeaknessTags());
        infoPackage.put("part2_user_profile", part2);

        // Part 4: 当前规划
        Map<String, Object> part4 = new LinkedHashMap<>();
        part4.put("current_phase", profile.getCurrentPhase());
        part4.put("daily_capacity", profile.getDailyCapacity());
        part4.put("strategy_notes", profile.getStrategyNotes());
        infoPackage.put("part4_approved_plan", part4);

        // Part 5: 风险
        infoPackage.put("part5_risk_factors", profile.getRiskFactors());

        // Part 5b: 里程碑（测试报告发现缺失）
        try {
            List<Plan> activePlans = safeList(planMapper.findByUserIdAndStatus(userId, "active"));
            if (!activePlans.isEmpty()) {
                List<PlanTask> allTasks = safeList(planTaskMapper.findByPlanId(activePlans.get(0).getPlanId()));
                List<Map<String, Object>> milestones = allTasks.stream()
                        .filter(t -> "milestone".equals(t.getTaskCategory()))
                        .map(t -> {
                            Map<String, Object> m = new LinkedHashMap<>();
                            m.put("title", t.getTitle());
                            m.put("date", t.getMilestoneDate() != null ? t.getMilestoneDate().toString() : null);
                            return m;
                        })
                        .toList();
                if (!milestones.isEmpty()) {
                    infoPackage.put("part5_milestones", milestones);
                }
            }
        } catch (Exception e) {
            log.warn("获取里程碑数据失败: {}", e.getMessage());
        }

        // Part 6: 定制 Agent 最新报告（仅关联主目标的）
        try {
            List<com.aethel.entity.Agent> linkedAgents = agentMapper.findLinkedByUserId(userId);
            if (!linkedAgents.isEmpty()) {
                List<Map<String, Object>> agentReportsList = new ArrayList<>();
                for (var agent : linkedAgents) {
                    com.aethel.entity.AgentReport latest = agentReportMapper.findLatestByAgentId(agent.getAgentId());
                    if (latest == null) continue;

                    Map<String, Object> reportEntry = new LinkedHashMap<>();
                    reportEntry.put("agent_name", agent.getName());
                    reportEntry.put("agent_role", agent.getRole());
                    reportEntry.put("report_type", latest.getReportType());
                    reportEntry.put("status", latest.getStatus());
                    reportEntry.put("tactical_suggestion", latest.getTacticalSuggestion());
                    reportEntry.put("weakness_tags", latest.getWeaknessTags());
                    reportEntry.put("created_at", latest.getCreatedAt() != null ? latest.getCreatedAt().toString() : null);
                    agentReportsList.add(reportEntry);
                }
                if (!agentReportsList.isEmpty()) {
                    infoPackage.put("part6_agent_reports", agentReportsList);
                }
            }
        } catch (Exception e) {
            log.warn("获取定制Agent报告失败: {}", e.getMessage());
        }

        return infoPackage;
    }

    /**
     * 导出 Agent 信息包（JSON 字符串格式）。
     */
    public String exportAgentInfoPackage(String userId) {
        Map<String, Object> infoPackage = exportAgentInfoPackageAsMap(userId);
        if (infoPackage == null) return null;
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(infoPackage);
        } catch (Exception e) {
            log.warn("序列化信息包失败: {}", e.getMessage());
            return "{\"error\": \"信息包生成失败\"}";
        }
    }

    /**
     * 导入 Agent 信息包，恢复用户画像。
     * <p>解析 JSON 信息包，更新或创建用户画像。</p>
     *
     * @param userId      当前用户 ID
     * @param jsonContent 信息包 JSON 内容
     * @return 更新后的用户画像
     */
    public UserProfile importAgentInfoPackage(String userId, String jsonContent) {
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var root = mapper.readTree(jsonContent);

            // 获取现有画像或创建新画像
            UserProfile profile = userProfileMapper.findByUserId(userId);
            if (profile == null) {
                profile = new UserProfile();
                profile.setUserId(userId);
                profile.setVersion("v1.0");
                profile.setCreatedAt(LocalDateTime.now());
            }

            // Part 2: 用户画像
            var part2 = root.get("part2_user_profile");
            if (part2 != null) {
                if (part2.has("goal") && !part2.get("goal").isNull())
                    profile.setGoal(part2.get("goal").asText());
                if (part2.has("target_school") && !part2.get("target_school").isNull())
                    profile.setTargetSchool(part2.get("target_school").asText());
                if (part2.has("target_major") && !part2.get("target_major").isNull())
                    profile.setTargetMajor(part2.get("target_major").asText());
                if (part2.has("background") && !part2.get("background").isNull())
                    profile.setBackground(part2.get("background").asText());
                if (part2.has("strength_tags") && !part2.get("strength_tags").isNull())
                    profile.setStrengthTags(part2.get("strength_tags").asText());
                if (part2.has("weakness_tags") && !part2.get("weakness_tags").isNull())
                    profile.setWeaknessTags(part2.get("weakness_tags").asText());
            }

            // Part 4: 当前规划
            var part4 = root.get("part4_approved_plan");
            if (part4 != null) {
                if (part4.has("current_phase") && !part4.get("current_phase").isNull())
                    profile.setCurrentPhase(part4.get("current_phase").asText());
                if (part4.has("daily_capacity") && !part4.get("daily_capacity").isNull())
                    profile.setDailyCapacity(java.math.BigDecimal.valueOf(part4.get("daily_capacity").asDouble()));
                if (part4.has("strategy_notes") && !part4.get("strategy_notes").isNull())
                    profile.setStrategyNotes(part4.get("strategy_notes").asText());
            }

            // Part 5: 风险
            if (root.has("part5_risk_factors") && !root.get("part5_risk_factors").isNull())
                profile.setRiskFactors(root.get("part5_risk_factors").asText());

            profile.setLastUpdated(LocalDateTime.now());
            profile.setVersion(incrementVersion(profile.getVersion() != null ? profile.getVersion() : "v1.0"));

            if (profile.getProfileId() != null) {
                userProfileMapper.updateById(profile);
            } else {
                userProfileMapper.insert(profile);
            }

            log.info("用户 {} 成功导入信息包", userId);
            return profile;

        } catch (Exception e) {
            log.error("导入信息包失败: {}", e.getMessage());
            throw new RuntimeException("信息包导入失败: 格式错误", e);
        }
    }

    // ============================================================
    // 版本 2.0 Phase 2 — 置信度 + 用户校正
    // ============================================================

    /**
     * 用户校正标签（确认/反驳/修改 Agent 对用户的认知）。
     *
     * @param userId  用户 ID
     * @param request 校正请求
     * @return 更新后的用户画像
     */
    public UserProfile correctTag(String userId, com.aethel.dto.request.CorrectTagRequest request) {
        UserProfile profile = userProfileMapper.findByUserId(userId);
        if (profile == null) {
            throw new IllegalArgumentException("用户画像不存在，请先生成规划");
        }

        String tagField = "strength".equals(request.getTagType())
                ? profile.getStrengthTags() : profile.getWeaknessTags();

        if (tagField == null || tagField.isBlank()) {
            throw new IllegalArgumentException("没有可校正的标签");
        }

        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.node.ArrayNode tags;
            if (tagField.trim().startsWith("[")) {
                tags = mapper.readValue(tagField, com.fasterxml.jackson.databind.node.ArrayNode.class);
            } else {
                // 旧格式：纯逗号分隔 → 转为标准 JSON
                tags = mapper.createArrayNode();
                for (String t : tagField.split(",")) {
                    String trimmed = t.trim();
                    if (!trimmed.isEmpty()) {
                        com.fasterxml.jackson.databind.node.ObjectNode obj = mapper.createObjectNode();
                        obj.put("tag", trimmed);
                        obj.put("confidence", "low");
                        tags.add(obj);
                    }
                }
            }

            // 找到目标标签并更新
            boolean found = false;
            for (int i = 0; i < tags.size(); i++) {
                var node = tags.get(i);
                String tagName = node.has("tag") ? node.get("tag").asText() : node.asText();
                if (tagName.equals(request.getTagName())) {
                    found = true;
                    var obj = tags.get(i);
                    if (obj instanceof com.fasterxml.jackson.databind.node.ObjectNode objectNode) {
                        switch (request.getCorrection()) {
                            case "confirm" -> {
                                objectNode.put("confidence", "high");
                                objectNode.put("source", "user_confirmed");
                            }
                            case "reject" -> {
                                objectNode.put("confidence", "corrected");
                                objectNode.put("source", "user_rejected");
                                objectNode.put("user_reason", request.getReason() != null ? request.getReason() : "用户认为不准确");
                            }
                            case "update" -> {
                                if (request.getUpdatedTag() != null && !request.getUpdatedTag().isBlank()) {
                                    objectNode.put("tag", request.getUpdatedTag());
                                }
                                objectNode.put("confidence", "corrected");
                                objectNode.put("source", "user_updated");
                                objectNode.put("user_reason", request.getReason() != null ? request.getReason() : "用户修改");
                            }
                        }
                        objectNode.put("last_verified", LocalDateTime.now().toString());
                    }
                    break;
                }
            }

            if (!found) {
                // 标签不存在 → 新增
                var obj = mapper.createObjectNode();
                obj.put("tag", request.getTagName());
                obj.put("confidence", "corrected");
                obj.put("source", "user_added");
                if (request.getReason() != null) obj.put("user_reason", request.getReason());
                obj.put("last_verified", LocalDateTime.now().toString());
                tags.add(obj);
            }

            String updatedJson = mapper.writeValueAsString(tags);
            if ("strength".equals(request.getTagType())) {
                profile.setStrengthTags(updatedJson);
            } else {
                profile.setWeaknessTags(updatedJson);
            }

            profile.setLastUpdated(LocalDateTime.now());
            profile.setVersion(incrementVersion(profile.getVersion() != null ? profile.getVersion() : "v1.0"));
            userProfileMapper.updateById(profile);

            log.info("用户 {} 校正了标签: type={}, tag={}, correction={}",
                    userId, request.getTagType(), request.getTagName(), request.getCorrection());

        } catch (Exception e) {
            log.error("校正标签失败: {}", e.getMessage());
            throw new RuntimeException("标签校正失败", e);
        }

        return profile;
    }

    // ========== 私有辅助方法 ==========

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private String incrementVersion(String version) {
        try {
            String[] parts = version.split("\\.");
            int major = Integer.parseInt(parts[0].substring(1));
            int minor = Integer.parseInt(parts[1]);
            return String.format("v%d.%d", major, minor + 1);
        } catch (Exception e) {
            return "v1.1";
        }
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
    public void generateProfileFromConversation(String userId, Plan plan) {
        UserProfile profile = new UserProfile();
        profile.setGoal(plan.getGoal());

        // 优先用第一个阶段的 daily_hours，没有则用规划全局值
        java.math.BigDecimal effectiveHours = plan.getDailyHours();
        String phaseName = null;
        try {
            List<PlanPhase> phases = planPhaseMapper.findByPlanId(plan.getPlanId());
            if (!phases.isEmpty()) {
                phaseName = phases.get(0).getName();
                if (phases.get(0).getDailyHours() != null) {
                    effectiveHours = phases.get(0).getDailyHours();
                }
            }
        } catch (Exception ignored) {}
        profile.setDailyCapacity(effectiveHours);
        if (phaseName != null) profile.setCurrentPhase(phaseName);

        if (profile.getCurrentPhase() == null) profile.setCurrentPhase(plan.getGoal());
        String hoursText = effectiveHours != null ? effectiveHours + "h" : "未设定";
        profile.setSummary("用户目标：" + nullToEmpty(plan.getGoal())
                + "。每日可用：" + hoursText
                + "。已制定分阶段学习规划。");
        try {
            List<String> recentConvIds = chatMessageMapper.findRecentConversations(userId, 3);
            StringBuilder sb = new StringBuilder();
            for (String cid : recentConvIds) {
                List<ChatMessage> msgs = chatMessageMapper.findByConversationId(cid, userId);
                for (ChatMessage m : msgs) {
                    sb.append(m.getRole()).append(": ").append(m.getContent()).append("\n");
                }
            }
            if (!sb.isEmpty()) {
                String prompt = "你是一个专业的用户信息包生成助手。"
                        + "根据以下用户与AI的对话内容，生成一份完整的用户信息包。\n\n"
                        + "【要求】\n"
                        + "这份信息包将作为用户的唯一档案，在新对话或切换模型时传递给新的AI。"
                        + "新AI只能通过这份信息包了解用户，因此它必须足够详细和完整。\n\n"
                        + "【必须覆盖以下维度，但不限于这些】\n"
                        + "1. 用户身份背景：用户是谁，起点如何\n"
                        + "2. 终极目标：想达成什么，时间线/截止时间\n"
                        + "3. 当前进度：已完成的部分，当前处于什么阶段\n"
                        + "4. 执行策略：整体安排，时间分配\n"
                        + "5. 优势与进展：哪些方面进展顺利\n"
                        + "6. 风险与挑战：哪些方面薄弱或滞后\n"
                        + "7. 调整历史（如有）：做过什么调整，原因\n\n"
                        + "【格式要求】\n"
                        + "自然段落叙事，用流畅的叙述文写作，让一个完全不了解用户的AI读完就能无缝接手。\n\n"
                        + "对话内容：\n" + sb;
                log.info("正在生成用户信息包，共 {} 条对话", recentConvIds.size());
                String summary = llmService.chatWithSystem(prompt, "请根据以上对话生成用户信息包");
                if (summary != null && !summary.isBlank()) {
                    profile.setSummary(summary);
                    log.info("已从对话生成用户 {} 的信息包", userId);
                }
            } else {
                log.warn("无对话历史，使用默认信息包");
            }
        } catch (Exception e) {
            log.error("生成用户信息包失败，使用默认信息包: {}", e.getMessage());
        }
        saveUserProfile(userId, profile);
    }

    // ============================================================
    // Fix 8: 自笔记机制 — 每 N 条消息触发 AI 总结更新画像
    // ============================================================

    /*
     * ========================================================================
     * maybeTriggerSelfNote() — 自笔记触发入口
     * ========================================================================
     *
     * 【答辩重点——需求层面】
     * 用户和 AI 对话过程中，AI 会逐渐了解用户更多信息（比如用户说
     * "我其实数学基础不太好"）。如果不记录下来，下次对话 AI 就忘了。
     *
     * 自笔记机制的作用：
     *   ① 每次 chat() 末尾自动调用（不阻塞回复）
     *   ② 累计 5 条新消息 + 距上次触发 ≥ 2 小时 → 触发一次
     *   ③ 如果有定制 Agent 的新报告 → 立即触发，不等待
     *   ④ 触发时调 LLM 分析最近对话 + 更新 user_profiles 画像
     *
     * 【技术细节】
     * - 异步执行（CompletableFuture.runAsync），不影响用户看到回复
     * - 消息计数存在内存 ConcurrentHashMap 中（重启后会重置）
     * - 条件C（有 Agent 新报告）是 Session 32 加的修复
     * - 更新失败不清空计数器（下次有机会重试）
     *
     * 【时序图】
     *   用户发送消息
     *     → AgentController.chat() 返回回复（用户看到气泡）
     *     → maybeTriggerSelfNote() 异步触发
     *       → 检查条件（5条+2h 或 有Agent报告）
     *         → 满足 → InfoPackageUpdateService.updateFullInfoPackage()
     *           → 读最近对话 + 调 LLM → 更新 user_profiles
     *           → 将 new Agent 报告改为 in_info_package
     *         → 不满足 → 跳过（等下次）
     * ========================================================================
     */

    /**
     * 尝试触发自笔记。
     * <p>每收到一条新消息时调用。当累计消息数达到阈值(5)且距离上次触发达到冷却时间(2h)时，
     * 自动调 LLM 总结最近对话，更新 user_profiles 画像。</p>
     *
     * @param userId          当前用户 ID
     * @param conversationId  当前会话 ID
     */
    public void maybeTriggerSelfNote(String userId, String conversationId) {
        // 异步执行，不阻塞对话响应——用户不用等自笔记跑完
        CompletableFuture.runAsync(() -> {
            try {
                innerTriggerSelfNote(userId, conversationId);
            } catch (Exception e) {
                log.error("异步自笔记失败: {}", e.getMessage());
            }
        });
    }

    /*
     * 自笔记核心逻辑
     * ─────────────────────────────────────────────────────────────
     * 触发条件（三选一）:
     *   A. 累计 ≥ 5 条新消息  AND 距上次触发 ≥ 2 小时
     *   B. 有 Agent 新报告 → 跳过 A 条件，立即触发
     *
     * 触发后执行:
     *   InfoPackageUpdateService.updateFullInfoPackage()
     *   → 读取最近对话 + 当前画像 + Agent 新报告
     *   → 调 LLM 生成完整信息包
     *   → 审查后保存到 user_profiles
     *   → 将被纳入信息包的 Agent 报告改为 in_info_package
     *
     * 计数器重置条件:
     *   更新成功 → 计数器归零，记录触发时间
     *   更新失败但因为有 Agent 报告才触发 → 不重置（下次再试）
     */
    private void innerTriggerSelfNote(String userId, String conversationId) {
        try {
            int count = userMessageCounter.getOrDefault(userId, 0) + 1;
            userMessageCounter.put(userId, count);

            LocalDateTime lastTrigger = userLastSelfNote.get(userId);
            LocalDateTime now = LocalDateTime.now();
            boolean thresholdMet = count >= SELF_NOTE_MESSAGE_THRESHOLD;
            boolean cooldownElapsed = lastTrigger == null
                    || ChronoUnit.HOURS.between(lastTrigger, now) >= SELF_NOTE_COOLDOWN_HOURS;
            /*
             * 关键逻辑：如果有 Agent 新报告，跳过时间和消息数限制
             * 这是 Session 32 的修复——保证用户讨论了 Agent 报告后，
             * 信息包能立即更新纳入报告内容
             */
            boolean hasNewAgentReports = infoPackageUpdateService.hasNewLinkedAgentReports(userId);
            if (!hasNewAgentReports && (!thresholdMet || !cooldownElapsed)) {
                return; // 不满足条件，跳过
            }

            /*
             * 执行完整信息包更新
             * 注意：这个调用会调 LLM，耗时较长，所以才需要异步执行
             */
            boolean updated = infoPackageUpdateService.updateFullInfoPackage(
                    userId, conversationId, assembleSystemPrompt(userId));
            log.info("用户 {} 自笔记完整信息包更新完成，updated={}, has_new_agent_reports={}",
                    userId, updated, hasNewAgentReports);
            /*
             * 重置策略：
             * - 更新成功（updated=true）→ 归零计数
             * - 因为 Agent 报告触发但更新失败（hasNewAgentReports=true）
             *   → 不归零，下次再来
             * - 普通触发且更新失败 → 归零（避免卡死）
             */
            if (updated || !hasNewAgentReports) {
                userMessageCounter.put(userId, 0);
                userLastSelfNote.put(userId, now);
            }
        } catch (Exception e) {
            log.error("自笔记完整信息包更新失败: {}", e.getMessage());
        }
    }

    /**
     * 构建画像摘要文本（供 LLM 自笔记调用时参考）。
     */
    /**
     * 组装日报总结 Prompt（Skill 模式：按需加载，不影响正常对话的 System Prompt）。
     * <p>开头复用 assembleSystemPrompt() 保持一致，中间插入今日数据，
     * 结尾加日报总结指令。只用于 daily-review 端点，不污染主 System Prompt。</p>
     *
     * @param userId 用户 ID
     * @return 完整的日报总结 prompt
     */
    public String assembleDailyReviewPrompt(String userId) {
        // 1. 基础 System Prompt（保持一致）
        String basePrompt = assembleSystemPrompt(userId);

        // 2. 今日执行数据聚合
        LocalDate today = userDateService.getToday(userId);
        LocalDateTime[] todayRange = userDateService.getTodayRange(userId);
        LocalDateTime rangeStart = todayRange[0], rangeEnd = todayRange[1];
        StringBuilder dataSb = new StringBuilder();
        appendDailyTaskSnapshot(dataSb, userId, today);

        // 2a. 番茄钟今日详情
        try {
            List<PomodoroRecord> todayPomodoros = safeList(
                    pomodoroRecordMapper.findTodayByUserId(userId, rangeStart, rangeEnd));
            if (!todayPomodoros.isEmpty()) {
                long totalSec = todayPomodoros.stream()
                        .filter(r -> "completed".equals(r.getStatus()))
                        .mapToLong(r -> r.getDurationSeconds() != null ? r.getDurationSeconds() : 0)
                        .sum();
                dataSb.append("【今日番茄钟】\n");
                dataSb.append("- 完成次数：").append(todayPomodoros.size()).append("\n");
                dataSb.append("- 专注总时长：").append(totalSec / 60).append(" 分钟\n");
                for (PomodoroRecord r : todayPomodoros) {
                    dataSb.append("  · ").append(nullToEmpty(r.getTaskName()))
                            .append(" (").append(r.getDurationSeconds() != null ? r.getDurationSeconds() / 60 : 0).append("min)");
                    if (r.getTag() != null) dataSb.append(" [").append(r.getTag()).append("]");
                    dataSb.append("\n");
                }
                dataSb.append("\n");
            }
        } catch (Exception e) {
            log.warn("聚合番茄钟数据失败: {}", e.getMessage());
        }

        // 2b. CRUD 变更汇总（今日）
        try {
            List<TaskChangeLog> todayChanges = taskChangeLogService.getRecentChanges(userId);
            if (!todayChanges.isEmpty()) {
                dataSb.append("【今日用户操作】\n");
                for (TaskChangeLog ch : todayChanges) {
                    dataSb.append("- ").append(nullToEmpty(ch.getSummary()))
                            .append(" | 来源：").append(nullToEmpty(ch.getSource()))
                            .append("\n");
                }
                dataSb.append("\n");
            }
        } catch (Exception e) {
            log.warn("聚合CRUD变更失败: {}", e.getMessage());
        }

        // 3. 日报总结指令
        String dailyReviewInstruction =
                "\n\n=== 日报总结指令 ===\n"
                + "请基于以上所有信息（用户画像 + 规划 + 执行数据 + 变更记录），"
                + "执行以下任务：\n\n"
                + "【第一步：输出今日执行详情摘要】\n"
                + "  必须逐任务输出执行情况，每个任务需包含：预计时长、实际番茄钟时长、完成率。\n"
                + "  格式：「任务名：预计Xmin，实际Ymin，完成率Z%」\n"
                + "  然后输出总预计时间、总实际时间、总完成率（时间加权 = 总实际/总预计）。\n"
                + "  已忽略的任务标注「已忽略」即可。最后与昨日/上周做简要对比。\n\n"
                + "【第二步：判断是否需要调整】\n"
                + "  检查以下条件：\n"
                + "  - 今日有手动变更（task_change_log 中有今日记录）→ 需要调整\n"
                + "  - 完成率 < 80% → 需要调整\n"
                + "  - 以上都没有 → 不需要调整\n\n"
                + "【第三步：走对应分支】\n"
                + "  分支 A — 不需要调整：\n"
                + "    → 输出日报总结（自然语言），不需要询问用户\n"
                + "    → adjustment_asked = false\n"
                + "    → 用户可以直接确认日报\n\n"
                + "  分支 B — 需要调整：\n"
                + "    → 输出执行摘要\n"
                + "    → 用自然语言说明建议调整的方向，但不要生成规划 JSON 或机器可读规划标签\n"
                + "    → adjustment_asked = true\n"
                + "    → 用户如果要更新规划，应在对话栏上方点击「确认AI规划」按钮重新提取草案\n\n"
                + "【第四步：最终输出】\n"
                + "先输出一段用户可读的日报总结（自然语言），必须包含以下 4 个小节：\n"
                + "1. 今日执行 —— 每个任务的预计/实际时间 + 完成率，以及总预计/总实际/总完成率\n"
                + "   格式：「任务名：预计Xmin，实际Ymin，完成率Z%」\n"
                + "   末尾一行：「总预计：Xmin | 总实际：Ymin | 时间加权完成率：Z%」\n"
                + "2. 发现的问题 —— 基于数据的具体偏差分析\n"
                + "3. 是否需要调整 —— 明确给出 yes/no\n"
                + "4. 下一步建议\n"
                + "然后用 ===DAILY_REPORT_JSON=== 包裹以下 JSON：\n"
                + "{\n"
                + "  \"date\": \"YYYY-MM-DD\",\n"
                + "  \"summary\": \"3-5句话日报摘要，不能只有一句话\",\n"
                + "  \"pomodoro_count\": 数字,\n"
                + "  \"pomodoro_minutes\": 数字,\n"
                + "  \"completion_rate\": 数字(百分比),\n"
                + "  \"rate_calculation\": \"time_weighted\",\n"
                + "  \"task_details\": [\n"
                + "    {\"title\": \"任务名\", \"estimated_minutes\": 数字, \"actual_minutes\": 数字, \"completion_rate\": 数字}\n"
                + "  ],\n"
                + "  \"total_estimated_minutes\": 数字,\n"
                + "  \"total_actual_minutes\": 数字,\n"
                + "  \"ai_insight\": \"AI 核心洞察\",\n"
                + "  \"adjustment_asked\": true/false,\n"
                + "  \"profile_updates\": {\n"
                + "    \"weakness_tags\": \"根据今日表现更新的弱点标签JSON（如有）\",\n"
                + "    \"strength_tags\": \"根据今日表现更新的优势标签JSON（如有）\",\n"
                + "    \"strategy_notes\": \"根据今日表现更新的策略建议（如有）\",\n"
                + "    \"risk_factors\": \"根据今日表现更新的风险点（如有）\"\n"
                + "  }\n"
                + "}\n\n"
                + "profile_updates 中的字段：只输出【有变化】的字段，没有变化就不要输出。\n"
                + "task_details 中的 completion_rate = min(actual_minutes, estimated_minutes) / estimated_minutes * 100。\n"
                + "规则：\n"
                + "- 先输出日报总结文字，再输出 ===DAILY_REPORT_JSON=== JSON\n"
                + "- JSON 只包在 ===DAILY_REPORT_JSON=== ... ===/DAILY_REPORT_JSON=== 之间\n"
                + "- 不要输出机器可读规划标签或规划 JSON\n"
                + "- 如果需要调整，只给自然语言建议，并把 adjustment_asked 设为 true";

        return basePrompt + "\n" + dataSb + dailyReviewInstruction;
    }

    /**
     * 供外部调用的今日任务快照方法（用于日报提取等场景）。
     * 返回纯文本格式的今日任务执行情况，与 appendDailyTaskSnapshot 逻辑一致但不含 System Prompt。
     */
    public String assembleDailyTaskSnapshotForPrompt(String userId, LocalDate date) {
        StringBuilder sb = new StringBuilder();
        appendDailyTaskSnapshot(sb, userId, date);
        // 追加番茄钟汇总
        try {
            LocalDateTime[] todayRange = userDateService.getTodayRange(userId);
            List<PomodoroRecord> todayPomodoros = safeList(
                    pomodoroRecordMapper.findTodayByUserId(userId, todayRange[0], todayRange[1]));
            if (!todayPomodoros.isEmpty()) {
                long totalSec = todayPomodoros.stream()
                        .filter(r -> "completed".equals(r.getStatus()))
                        .mapToLong(r -> r.getDurationSeconds() != null ? r.getDurationSeconds() : 0)
                        .sum();
                sb.append("【今日番茄钟】\n");
                sb.append("- 完成次数：").append(todayPomodoros.size()).append("\n");
                sb.append("- 专注总时长：").append(totalSec / 60).append(" 分钟\n");
            }
        } catch (Exception e) {
            log.warn("聚合番茄钟数据失败: {}", e.getMessage());
        }
        // 追加今日变更记录
        try {
            List<TaskChangeLog> todayChanges = taskChangeLogService.getRecentChanges(userId);
            if (!todayChanges.isEmpty()) {
                sb.append("【今日用户操作】\n");
                for (TaskChangeLog ch : todayChanges) {
                    sb.append("- ").append(nullToEmpty(ch.getSummary()))
                            .append(" | 来源：").append(nullToEmpty(ch.getSource()))
                            .append("\n");
                }
            }
        } catch (Exception e) {
            log.warn("聚合CRUD变更失败: {}", e.getMessage());
        }
        return sb.toString();
    }

    /**
     * 组装决策树处理 Prompt：用户回复后的完整决策树逻辑。
     */
    public String assembleDailyProcessPrompt(String userId, String userResponse) {
        String basePrompt = assembleSystemPrompt(userId);

        StringBuilder dataSb = new StringBuilder();
        dataSb.append("\n【用户对日报调整询问的回复】\n").append(userResponse).append("\n\n");

        String decisionTreeInstruction =
                "=== 决策树处理指令（根据用户回复走对应分支）===\n\n"
                + "请根据用户对「今天感觉怎么样？需要调整吗？」的回复，走以下对应分支：\n\n"
                + "────────────────────────────────────────────\n"
                + "分支 A：用户没调整（用户表示不需要调整、感觉良好、没有要改的等）\n"
                + "────────────────────────────────────────────\n"
                + "  → 直接告知日报已完成\n"
                + "  → action = finalize\n\n"
                + "────────────────────────────────────────────\n"
                + "分支 B：用户说明了调整原因\n"
                + "────────────────────────────────────────────\n"
                + "  B-1：AI 有更好的方案\n"
                + "    → 输出「AI 更好方案」\n"
                + "    → action = user_adjust，并提醒用户需要时点击「确认AI规划」按钮重新提取草案\n"
                + "  B-2：AI 没有更好的方案\n"
                + "    → 接受用户方案，告知用户可以调整\n"
                + "    → action = user_adjust\n\n"
                + "【输出格式】\n"
                + "先输出一段自然语言（向用户说明判断结果），然后输出：\n"
                + "===PROCESS_RESULT===\n"
                + "{\n"
                + "  \"action\": \"finalize\" | \"user_adjust\",\n"
                + "  \"reasoning\": \"走了哪条分支及原因\"\n"
                + "}\n"
                + "===/PROCESS_RESULT===\n\n"
                + "不要输出机器可读规划标签或规划 JSON。\n"
                + "如果 action = finalize，告诉用户「没有需要调整的，可以确认日报了」。\n"
                + "如果 action = user_adjust，告诉用户「你的调整方向可行；如果要让 AI 生成新版规划草案，请点击对话栏上方的确认AI规划按钮」。";

        return basePrompt + "\n" + dataSb + decisionTreeInstruction;
    }

    /**
     * 保存日报到 daily_reports 表（⑧）。
     * 使用 REPLACE INTO 实现当日日报的覆盖更新。
     */
    public void saveDailyReport(String userId, LocalDate date, String content,
                                 String aiInsight, String adjustmentSummary) {
        try {
            // 使用 REPLACE INTO 实现覆盖更新，利用 uk_user_date 唯一约束
            // 存在则替换，不存在则插入，确保再次生成日报时能覆盖当天记录
            String reportId = java.util.UUID.randomUUID().toString();
            int affectedRows = dailyReportMapper.replaceDailyReport(
                    reportId,
                    userId,
                    date,
                    content,
                    aiInsight,
                    adjustmentSummary,
                    "final",
                    java.time.LocalDateTime.now()
            );
            log.debug("日报保存成功 user={}, date={}, affectedRows={}", userId, date, affectedRows);
        } catch (Exception e) {
            log.error("保存日报失败 user={}: {}", userId, e.getMessage());
            throw e;
        }
    }

    /**
     * 更新信息包（⑨）：合并日报结论到 user_profiles。
     *
     * @param userId         用户 ID
     * @param aiInsight      AI 洞察文本（追加到 summary）
     * @param profileUpdates 结构化画像更新（weakness_tags/strength_tags/strategy_notes/risk_factors，可为 null）
     */
    public void updateProfileFromDailyReport(String userId, String aiInsight,
                                              java.util.Map<String, Object> profileUpdates) {
        try {
            UserProfile profile = userProfileMapper.findByUserId(userId);
            if (profile == null) return;

            // ⑨a: 将日报 AI 洞察追加到 summary 末尾（当天已有时替换当天条目）
            String summary = profile.getSummary();
            if (summary == null) summary = "";
            String todayStr = userDateService.getToday(userId).toString();
            String todayTag = "【" + todayStr + " 日报】";
            String todayEntry = todayTag + "\n" + aiInsight;

            // 如果当天已有日报条目，替换它；否则追加
            if (summary.contains(todayTag)) {
                int tagStart = summary.indexOf(todayTag);
                int nextTagStart = summary.indexOf("【", tagStart + 1);
                String before = summary.substring(0, tagStart).trim();
                String after = nextTagStart != -1 ? "\n\n" + summary.substring(nextTagStart).trim() : "";
                // 保留之前的所有日报，只替换当天的内容
                String newSummary = before + "\n\n" + todayEntry + after;
                if (newSummary.length() > 5000) {
                    newSummary = "…（截断）" + newSummary.substring(newSummary.length() - 4500);
                }
                profile.setSummary(newSummary.trim());
            } else {
                // 首次生成当天日报，直接追加
                String newSummary = summary + "\n\n" + todayEntry;
                if (newSummary.length() > 5000) {
                    newSummary = "…（截断）" + newSummary.substring(newSummary.length() - 4500);
                }
                profile.setSummary(newSummary.trim());
            }

            // ⑨b: 全字段 null-safe 更新（只更新 AI 输出的字段）
            if (profileUpdates != null) {
                if (profileUpdates.containsKey("weakness_tags") && profileUpdates.get("weakness_tags") != null) {
                    profile.setWeaknessTags(String.valueOf(profileUpdates.get("weakness_tags")));
                }
                if (profileUpdates.containsKey("strength_tags") && profileUpdates.get("strength_tags") != null) {
                    profile.setStrengthTags(String.valueOf(profileUpdates.get("strength_tags")));
                }
                if (profileUpdates.containsKey("strategy_notes") && profileUpdates.get("strategy_notes") != null) {
                    profile.setStrategyNotes(String.valueOf(profileUpdates.get("strategy_notes")));
                }
                if (profileUpdates.containsKey("risk_factors") && profileUpdates.get("risk_factors") != null) {
                    profile.setRiskFactors(String.valueOf(profileUpdates.get("risk_factors")));
                }
            }

            profile.setLastUpdated(LocalDateTime.now());
            profile.setVersion(incrementVersion(profile.getVersion() != null ? profile.getVersion() : "v1.0"));
            userProfileMapper.updateById(profile);
        } catch (Exception e) {
            log.error("更新画像失败 user={}: {}", userId, e.getMessage());
        }
    }

    /**
     * 清除已同步的 Agent 报告（⑩）：将 pending 报告标记为 synced。
     */
    public void clearSyncedAgentReports(String userId) {
        try {
            var reports = safeList(agentReportMapper.findRecentByUserId(userId, 20));
            for (var r : reports) {
                if ("pending".equals(r.getStatus())) {
                    r.setStatus("synced");
                    r.setSyncedAt(LocalDateTime.now());
                    agentReportMapper.updateById(r);
                }
            }
            log.info("已清除用户 {} 的待处理 Agent 报告", userId);
        } catch (Exception e) {
            log.warn("清除Agent报告失败: {}", e.getMessage());
        }
    }

    /**
     * 降级方案：LLM 调用失败时聚合原始数据返回。
     */
    public Map<String, Object> buildFallbackDailyReport(String userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        LocalDate today = userDateService.getToday(userId);
        LocalDateTime[] todayRange = userDateService.getTodayRange(userId);
        LocalDateTime rangeStart = todayRange[0], rangeEnd = todayRange[1];
        result.put("date", today.toString());
        result.put("fallback", true);
        result.put("message", "AI 洞察暂时不可用，以下为今日原始数据概览");

        try {
            List<PomodoroRecord> pomodoros = safeList(pomodoroRecordMapper.findTodayByUserId(userId, rangeStart, rangeEnd));
            long totalSec = pomodoros.stream()
                    .filter(r -> "completed".equals(r.getStatus()))
                    .mapToLong(r -> r.getDurationSeconds() != null ? r.getDurationSeconds() : 0)
                    .sum();
            result.put("pomodoro_count", pomodoros.size());
            result.put("pomodoro_minutes", totalSec / 60);
        } catch (Exception ignored) {}

        try {
            DailyTaskSnapshot snapshot = buildDailyTaskSnapshot(userId, today);
            result.put("todo_total", snapshot.total);
            result.put("todo_completed", snapshot.completed);
        } catch (Exception ignored) {}

        return result;
    }

    public boolean hasDailyReportToday(String userId) {
        try {
            return dailyReportMapper.findByUserIdAndDate(userId, userDateService.getToday(userId)) != null;
        } catch (Exception e) {
            return false;
        }
    }private String buildProfileSummary(UserProfile profile) {
        StringBuilder sb = new StringBuilder();
        sb.append("目标：").append(nullToEmpty(profile.getGoal())).append("\n");
        sb.append("当前阶段：").append(nullToEmpty(profile.getCurrentPhase())).append("\n");
        sb.append("每日可用：").append(profile.getDailyCapacity() != null ? profile.getDailyCapacity() + "h" : "未设定").append("\n");
        if (profile.getStrengthTags() != null && !profile.getStrengthTags().isBlank()) {
            sb.append("优势：").append(formatTagJson(profile.getStrengthTags())).append("\n");
        }
        if (profile.getWeaknessTags() != null && !profile.getWeaknessTags().isBlank()) {
            sb.append("待加强：").append(formatTagJson(profile.getWeaknessTags())).append("\n");
        }
        if (profile.getStrategyNotes() != null && !profile.getStrategyNotes().isBlank()) {
            sb.append("策略：").append(profile.getStrategyNotes()).append("\n");
        }
        if (profile.getRiskFactors() != null && !profile.getRiskFactors().isBlank()) {
            sb.append("风险：").append(profile.getRiskFactors()).append("\n");
        }
        if (profile.getSummary() != null && !profile.getSummary().isBlank()) {
            sb.append("摘要：").append(profile.getSummary()).append("\n");
        }
        return sb.toString();
    }

    /**
     * 将 JSON 标签数组格式化为自然语言文本。
     * 输入: [{"tag":"执行力强","confidence":"high","reason":"基于12次交互验证"}]
     * 输出: 执行力强（置信度：高，依据：基于12次交互验证）
     */
    private String formatTagJson(String jsonTags) {
        if (jsonTags == null || jsonTags.isBlank()) return "";
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            JsonNode arr = mapper.readTree(jsonTags);
            if (!arr.isArray() || arr.isEmpty()) return jsonTags;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.size(); i++) {
                JsonNode tag = arr.get(i);
                if (i > 0) sb.append("；");
                sb.append(nullToEmpty(tag.has("tag") ? tag.get("tag").asText() : ""));
                String confidence = tag.has("confidence") ? tag.get("confidence").asText("") : "";
                if (!confidence.isBlank()) {
                    String label = switch (confidence) {
                        case "high" -> "高";
                        case "medium" -> "中";
                        case "low" -> "低";
                        default -> confidence;
                    };
                    sb.append("（置信度：").append(label);
                    if (tag.has("reason") && !tag.get("reason").asText("").isBlank()) {
                        sb.append("，依据：").append(tag.get("reason").asText());
                    }
                    sb.append("）");
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("格式化标签JSON失败，使用原始文本: {}", e.getMessage());
            return jsonTags;
        }
    }

    // ========================================================================
    // 对话摘要系统 — 滑动窗口 + 两级摘要
    // ========================================================================
    // 参数（统一，主 Agent 和定制 Agent 共用）：
    //   WINDOW_ROUNDS     = 10    — 轮次触发阈值
    //   CHAR_THRESHOLD    = 40000 — 字符触发阈值（content.length()）
    //   ARCHIVE_THRESHOLD = 3     — 细粒度摘要超过 3 条时触发归档
    //   RAW_WINDOW_NORMAL = 10    — 正常时保留最近 10 轮原始消息
    //   RAW_WINDOW_TIGHT  = 5     — 字符超限时保留最近 5 轮原始消息
    // ========================================================================
    private static final int WINDOW_ROUNDS = 10;
    private static final int CHAR_THRESHOLD = 40000;
    private static final int ARCHIVE_THRESHOLD = 3;
    private static final int RAW_WINDOW_NORMAL = 10;
    private static final int RAW_WINDOW_TIGHT = 5;

    /**
     * 估算一组消息的总字符数（直接使用 content.length()）。
     */
    private int estimateTotalChars(List<ChatMessage> messages) {
        int total = 0;
        for (ChatMessage m : messages) {
            total += m.getContent().length();
        }
        return total;
    }

    /**
     * 获取某个会话的当前轮次（一轮 = 1 条 user + 1 条 assistant）。
     */
    public int getCurrentRound(String conversationId, String userId) {
        List<ChatMessage> messages = getConversationMessages(conversationId, userId);
        return messages.size() / 2;
    }

    /**
     * 构造发送给 LLM 的消息列表（含摘要 + 原始消息 + 字符阈值控制）。
     * <p>主 Agent 和定制 Agent 共用同一套逻辑。</p>
     */
    public List<Map<String, String>> buildContextMessages(
            String userId, String conversationId, String userMessage) {

        List<ChatMessage> allMessages = getConversationMessages(conversationId, userId);
        int totalRounds = allMessages.size() / 2;
        int totalChars = estimateTotalChars(allMessages);

        List<Map<String, String>> result = new ArrayList<>();

        // 1. System Prompt
        String systemPrompt = assembleSystemPrompt(userId);

        // 2. 判断是否需要插入摘要（轮次超限 或 字符超限）
        boolean needsSummary = totalRounds > WINDOW_ROUNDS || totalChars > CHAR_THRESHOLD;

        if (needsSummary) {
            ConversationSummary archive = conversationSummaryMapper.findLatestArchive(conversationId);
            List<ConversationSummary> recentFine = conversationSummaryMapper
                    .findRecentFineGrained(conversationId, 3);

            // 应急摘要：字符超限但没有任何摘要时，同步生成一份
            if (archive == null && recentFine.isEmpty() && totalChars > CHAR_THRESHOLD) {
                log.warn("字符阈值触发但无摘要，同步生成应急摘要 (conv={}, chars={})",
                        conversationId, totalChars);
                try {
                    String emergencyText = generateEmergencySummary(userId, conversationId, allMessages);
                    ConversationSummary emergency = new ConversationSummary();
                    emergency.setSummaryId(java.util.UUID.randomUUID().toString());
                    emergency.setConversationId(conversationId);
                    emergency.setUserId(userId);
                    emergency.setSummaryText(emergencyText);
                    emergency.setStartRound(1);
                    emergency.setEndRound(totalRounds);
                    emergency.setSummaryLevel(1);
                    emergency.setMessageCount(allMessages.size());
                    emergency.setTokenEstimate(totalChars);
                    emergency.setCreatedAt(LocalDateTime.now());
                    conversationSummaryMapper.insert(emergency);
                    recentFine = List.of(emergency);
                    log.info("应急摘要已生成并保存 (conv={})", conversationId);
                } catch (Exception e) {
                    log.error("生成应急摘要失败: {}", e.getMessage());
                }
            }

            StringBuilder summaryBlock = new StringBuilder();
            summaryBlock.append("【以下为早期对话的摘要，保留关键信息】\n\n");

            if (archive != null) {
                summaryBlock.append("【归档摘要（早期对话）】\n")
                        .append(archive.getSummaryText()).append("\n\n");
            }
            for (ConversationSummary s : recentFine) {
                summaryBlock.append("【第").append(s.getStartRound())
                        .append("-").append(s.getEndRound())
                        .append("轮摘要】\n")
                        .append(s.getSummaryText()).append("\n\n");
            }

            result.add(Map.of("role", "system", "content",
                    systemPrompt + "\n\n" + summaryBlock.toString()));
        } else {
            result.add(Map.of("role", "system", "content", systemPrompt));
        }

        // 3. 原始消息窗口：正常 10 轮，字符超限时缩为 5 轮
        int recentRawRounds = Math.min(totalRounds, RAW_WINDOW_NORMAL);
        if (needsSummary && totalRounds > RAW_WINDOW_NORMAL) {
            recentRawRounds = Math.min(totalRounds, RAW_WINDOW_TIGHT);
        }

        List<ChatMessage> rawMessages = allMessages.size() > recentRawRounds * 2
                ? allMessages.subList(allMessages.size() - recentRawRounds * 2, allMessages.size())
                : allMessages;

        for (ChatMessage msg : rawMessages) {
            result.add(Map.of("role", msg.getRole(), "content", msg.getContent()));
        }

        // 4. 当前用户消息
        result.add(Map.of("role", "user", "content", userMessage));

        // 5. 超过 200 轮时记录日志
        if (totalRounds > 200) {
            log.info("对话 {} 已超过 200 轮（{}轮），建议用户新开窗口",
                    conversationId, totalRounds);
        }

        return result;
    }

    /**
     * 异步触发摘要检查。
     * <p>在 chat() 返回回复后调用，不阻塞用户交互。</p>
     */
    public void triggerSummarize(String userId, String conversationId) {
        CompletableFuture.runAsync(() -> {
            try {
                innerSummarize(userId, conversationId);
            } catch (Exception e) {
                log.error("异步生成摘要失败: {}", e.getMessage());
            }
        });
    }

    /**
     * 摘要生成核心逻辑。
     * <p>条件 A：每 10 轮生成细粒度摘要（或字符超限时补生成）</p>
     * <p>条件 B：细粒度摘要超过 3 条时，归档压缩最旧的 2 条</p>
     */
    private void innerSummarize(String userId, String conversationId) {
        List<ChatMessage> allMessages = getConversationMessages(conversationId, userId);
        int totalRounds = allMessages.size() / 2;
        int totalChars = estimateTotalChars(allMessages);

        // 条件 A：每 10 轮生成细粒度摘要，或字符超限时补生成
        boolean roundTrigger = totalRounds % WINDOW_ROUNDS == 0 && totalRounds >= WINDOW_ROUNDS;
        boolean charTrigger = totalChars > CHAR_THRESHOLD;

        if (roundTrigger || charTrigger) {
            // 计算窗口区间
            int windowSize = roundTrigger ? WINDOW_ROUNDS : Math.min(totalRounds, WINDOW_ROUNDS);
            int startRound = totalRounds - windowSize + 1;
            int endRound = totalRounds;

            // 幂等性检查：该区间是否已有摘要
            List<ConversationSummary> existing = conversationSummaryMapper
                    .findByConversationId(conversationId);
            boolean alreadyExists = existing.stream()
                    .anyMatch(s -> s.getStartRound().equals(startRound)
                            && s.getEndRound().equals(endRound)
                            && s.getSummaryLevel() == 1);
            if (alreadyExists) {
                log.debug("区间 {}-{} 已有摘要，跳过", startRound, endRound);
                return;
            }

            // 获取前置摘要（紧邻的前一段摘要，如果存在）
            String previousSummary = null;
            ConversationSummary prev = existing.stream()
                    .filter(s -> s.getEndRound().equals(startRound - 1)
                            && s.getSummaryLevel() == 1)
                    .findFirst().orElse(null);
            if (prev != null) {
                previousSummary = prev.getSummaryText();
            }

            List<ChatMessage> windowMessages = allMessages.subList(
                    (startRound - 1) * 2, allMessages.size());

            String summaryText; try { summaryText = llmService.chatWithSystem(buildSummarizePrompt(previousSummary, windowMessages), "请生成对话摘要"); } catch (IOException e) { log.warn("细粒度摘要生成失败: {}", e.getMessage()); return; }

            ConversationSummary summary = new ConversationSummary();
            summary.setSummaryId(java.util.UUID.randomUUID().toString());
            summary.setConversationId(conversationId);
            summary.setUserId(userId);
            summary.setSummaryText(summaryText);
            summary.setStartRound(startRound);
            summary.setEndRound(endRound);
            summary.setSummaryLevel(1);
            summary.setMessageCount(windowMessages.size());
            summary.setTokenEstimate(totalChars);
            summary.setCreatedAt(LocalDateTime.now());
            conversationSummaryMapper.insert(summary);

            log.info("已生成 {} 对话 {} 第 {}-{} 轮摘要（触发条件：{}）",
                    conversationId.startsWith("agent_") ? "定制Agent" : "主Agent",
                    conversationId, startRound, endRound,
                    roundTrigger ? "轮次" : "字符");
        }

        // 条件 B：细粒度摘要超过 ARCHIVE_THRESHOLD 条，触发归档压缩
        List<ConversationSummary> fineGrained = conversationSummaryMapper
                .findRecentFineGrained(conversationId, 10);
        if (fineGrained.size() > ARCHIVE_THRESHOLD) {
            // 取最旧的 2 条（按 start_round 正序，findRecentFineGrained 返回的是倒序）
            ConversationSummary oldest1 = fineGrained.get(fineGrained.size() - 1);
            ConversationSummary oldest2 = fineGrained.get(fineGrained.size() - 2);

            String archiveText; try { archiveText = llmService.chatWithSystem(buildArchivePrompt(List.of(oldest1, oldest2)), "请合并摘要"); } catch (IOException e) { log.warn("归档摘要合并失败: {}", e.getMessage()); return; }

            ConversationSummary archive = new ConversationSummary();
            archive.setSummaryId(java.util.UUID.randomUUID().toString());
            archive.setConversationId(conversationId);
            archive.setUserId(userId);
            archive.setSummaryText(archiveText);
            archive.setStartRound(Math.min(oldest1.getStartRound(), oldest2.getStartRound()));
            archive.setEndRound(Math.max(oldest1.getEndRound(), oldest2.getEndRound()));
            archive.setSummaryLevel(2);
            archive.setMessageCount(oldest1.getMessageCount() + oldest2.getMessageCount());
            archive.setTokenEstimate(oldest1.getTokenEstimate() + oldest2.getTokenEstimate());
            archive.setCreatedAt(LocalDateTime.now());
            conversationSummaryMapper.insert(archive);

            // 删除被合并的 2 条细粒度摘要
            conversationSummaryMapper.deleteById(oldest1.getSummaryId());
            conversationSummaryMapper.deleteById(oldest2.getSummaryId());

            log.info("已归档 {} 对话 {} 第 {}-{} 轮",
                    conversationId.startsWith("agent_") ? "定制Agent" : "主Agent",
                    conversationId,
                    oldest1.getStartRound(), oldest2.getEndRound());
        }
    }

    /**
     * 同步生成应急摘要（字符超限且无摘要时调用，防止 429）。
     */
    private String generateEmergencySummary(String userId, String conversationId,
                                             List<ChatMessage> allMessages) throws IOException {
        String prompt = "你是一个对话摘要助手。请注意：当前对话的消息量较大，"
                + "为了确保后续对话的流畅进行，需要立即生成一份完整的首次摘要。\n\n"
                + "请根据以下全部对话内容，生成一份摘要。\n\n"
                + "【要求】\n"
                + "1. 以自然段落形式输出，不要分条列举\n"
                + "2. 保留以下类型的信息（按优先级排序）：\n"
                + "   - 用户的核心需求、目标、背景信息\n"
                + "   - 已经确认的关键决策和计划安排\n"
                + "   - 用户的个人情况、学习状态、遇到的困难\n"
                + "   - AI 给出的重要建议和分析结论\n"
                + "   - 用户对 AI 建议的接受或拒绝态度\n"
                + "3. 忽略寒暄、重复确认、格式修正等无关内容\n"
                + "4. 不要添加摘要中没有的信息，不要评价对话质量\n"
                + "5. 不要出现「用户说」、「AI说」这类引用式表述，直接用叙述体\n\n"
                + "【全部对话内容】\n" + formatMessagesForSummary(allMessages)
                + "\n\n请输出摘要：";
        return llmService.chatWithSystem(userId, prompt, "请生成对话摘要");
    }

    /**
     * 构建细粒度摘要的 System Prompt。
     */
    private String buildSummarizePrompt(String previousSummary, List<ChatMessage> recentMessages) {
        return "你是一个对话摘要助手。你的任务是将一段对话内容压缩为一份精炼但完整的摘要。\n\n"
                + "【输入】\n"
                + "以下是一段用户与 AI 助手的对话记录。"
                + (previousSummary != null
                ? "\n\n前置摘要（更早的对话总结，供参考和融合）：\n" + previousSummary
                : "")
                + "\n\n【输出要求】\n"
                + "1. 以自然段落形式输出，不要分条列举\n"
                + "2. 保留以下类型的信息（按优先级排序）：\n"
                + "   - 用户明确表达的需求、目标、偏好、约束\n"
                + "   - 确认的关键决策（如学习计划调整、策略变更、目标修改）\n"
                + "   - 用户提到的个人情况（背景、时间安排、学习状态、困难）\n"
                + "   - AI 给出的重要建议或分析结论\n"
                + "   - 用户对 AI 建议的接受或拒绝态度\n"
                + "3. 忽略以下内容：\n"
                + "   - 寒暄、打招呼、道别\n"
                + "   - 重复确认、格式修正（如「好的」「明白了」）\n"
                + "   - 与当前主题无关的闲聊\n"
                + "4. 不要添加摘要中没有的信息，不要评价对话质量\n"
                + "5. 如果前置摘要不为空，将新信息与前置摘要融合输出，避免重复\n"
                + "6. 不要出现「用户说」、「AI说」这类引用式表述，直接用叙述体\n\n"
                + (previousSummary != null
                ? "【前置摘要】\n" + previousSummary + "\n\n"
                : "")
                + "【本次对话内容】\n" + formatMessagesForSummary(recentMessages)
                + "\n\n请输出摘要：";
    }

    /**
     * 构建归档摘要的 System Prompt。
     */
    private String buildArchivePrompt(List<ConversationSummary> summaries) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个对话摘要合并助手。你的任务是将多条对话摘要合并为一条更紧凑的归档摘要。\n\n");
        sb.append("【输入】\n");
        sb.append("以下是同一段对话在不同阶段的摘要，它们覆盖了不同的时间范围，但内容可能有重叠。\n\n");
        sb.append("【输出要求】\n");
        sb.append("1. 以自然段落形式输出，不要分条列举\n");
        sb.append("2. 只保留最关键的信息，去掉临时性、已过时或不再相关的内容：\n");
        sb.append("   - 核心决策和不可逆的变更（如目标调整、策略切换）\n");
        sb.append("   - 用户长期有效的特质和偏好（如「数学基础薄弱」）\n");
        sb.append("   - 当前仍在执行中的计划或安排\n");
        sb.append("3. 去除以下内容：\n");
        sb.append("   - 已经解决或不再存在的问题\n");
        sb.append("   - 临时性的状态描述（如「今天状态不好」）\n");
        sb.append("   - 多条摘要中重复的信息（只保留一次）\n");
        sb.append("4. 不要出现「用户说」、「AI说」这类引用式表述，直接用叙述体\n\n");
        sb.append("【待合并的摘要】\n");
        for (int i = 0; i < summaries.size(); i++) {
            ConversationSummary s = summaries.get(i);
            sb.append("--- 摘要 ").append(i + 1).append("（第 ")
                    .append(s.getStartRound()).append("-").append(s.getEndRound())
                    .append(" 轮）---\n");
            sb.append(s.getSummaryText()).append("\n\n");
        }
        sb.append("请输出合并后的归档摘要：");
        return sb.toString();
    }

    /**
     * 将消息列表格式化为摘要可读的文本。
     * 截断过长的单条消息，避免摘要 Prompt 本身超长。
     */
    private String formatMessagesForSummary(List<ChatMessage> messages) {
        StringBuilder sb = new StringBuilder();
        for (ChatMessage msg : messages) {
            String role = "user".equals(msg.getRole()) ? "用户" : "AI";
            String content = msg.getContent();
            if (content.length() > 500) {
                content = content.substring(0, 500)
                        + "…（此处省略" + (content.length() - 500) + "字）";
            }
            sb.append(role).append("：").append(content).append("\n\n");
        }
        return sb.toString();
    }
}
