/*
 * ============================================================================
 * AgentController.java — AI 规划助手控制器
 * ============================================================================
 *
 * 【功能定位】
 * 这是项目的"大脑"入口，负责所有 AI 相关的交互。用户在前端 Chat 页面做的所有
 * 操作（聊天、确认规划、总结日报）都先经过这里。
 *
 * 【答辩要点——需求层面】
 * 这个控制器实现了"对话即规划"的核心业务流程：
 *   用户聊天 → AI 回复（自然语言）→ 用户觉得差不多了 → 点"确认AI规划"
 *   → 后端从对话历史提取结构化规划 → 保存到数据库 → 同步到执行工具
 *
 * 【答辩要点——技术链路】
 * 控制器本身只做"路由转发"，不包含业务逻辑：
 *   ① 接收 HTTP 请求 → ② 从 JWT 获取 userId → ③ 调 Service 层处理
 *   → ④ 返回统一格式的 ApiResponse
 *
 * 【接口列表】
 * POST /api/agent/chat              — AI 对话（核心）
 * POST /api/agent/extract-plan      — 从对话提取规划草案
 * POST /api/agent/check-draft       — 检查规划三类是否齐全
 * POST /api/agent/daily-review      — 生成日报
 * POST /api/agent/daily-review/process — 处理日报调整询问
 * POST /api/agent/daily-review/finalize — 确认保存日报
 * ============================================================================
 */
package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.dto.response.ChatResponse;
import com.aethel.entity.ChatMessage;
import com.aethel.service.LLMService;
import com.aethel.service.MemoryService;
import com.aethel.service.PlanningService;
import com.aethel.service.InfoPackageUpdateService;
import com.aethel.service.TaskAggregationService;
import com.aethel.service.UserDateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.UUID;

@Slf4j
@Tag(name = "规划Agent", description = "AI 规划助手相关接口")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentController {

    /*
     * 依赖注入（通过 Lombok @RequiredArgsConstructor 自动构造器注入）
     * ──────────────────────────────────────────────────────────────
     * llmService         — 调 DeepSeek 等大模型 API
     * memoryService      — 管理对话历史、用户画像、System Prompt 组装
     * planningService    — 规划生成、保存、版本管理
     * infoPackageUpdateService — 用户信息包完整更新（LLM 审查后保存）
     * objectMapper       — Jackson JSON 解析工具
     */
    private final LLMService llmService;
    private final MemoryService memoryService;
    private final PlanningService planningService;
    private final InfoPackageUpdateService infoPackageUpdateService;
    private final TaskAggregationService taskAggregationService;
    private final ObjectMapper objectMapper;
    private final UserDateService userDateService;

    /*
     * ========================================================================
     * POST /api/agent/chat — AI 对话（核心接口）
     * ========================================================================
     *
     * 【需求层面】
     * 这是用户使用"AI 规划助手"的主要入口。用户在前端对话输入框打字发送，
     * 后端做了以下事情：
     *   ① 从 JWT 获取当前用户 ID
     *   ② 组装 System Prompt——把用户画像、当前规划、执行数据全部注入
     *   ③ 加载对话历史，保持上下文连续性
     *   ④ 调 DeepSeek API，返回 AI 回复
     *   ⑤ 保存双方消息到数据库
     *   ⑥ 检查是否需要触发"自笔记"（AI 自动总结更新画像）
     *
     * 【技术链路——数据流】
     * 前端 Chat.vue                    后端 AgentController           LLMService
     * ┌────────────┐         ┌──────────────────┐         ┌───────────┐
     * │ 用户打字    │──POST──→│ chat()            │──调用──→│ DeepSeek  │
     * │ 点发送      │         │                   │         │   API     │
     * │            │←─JSON───│ 返回 AI 回复       │←─回复──│           │
     * └────────────┘         └────────┬─────────┘         └───────────┘
     *                                  │
     *                  ┌───────────────┼───────────────┐
     *                  ▼               ▼               ▼
     *           assembleSystemPrompt  saveMessage    maybeTriggerSelfNote
     *           (读user_profiles等)   (写chat_messages) (更新画像)
     *
     * 【数据结构——请求/响应】
     * 请求体 ChatRequest:
     *   { message: string, conversationId?: string }
     * 响应体 ChatResponse:
     *   { reply: string, hasProfile: boolean, coldStartType?: string,
     *     conversationId: string }
     *
     * 【冷启动判断】
     * 如果 hasProfile=false，前端会显示"COLD_START_NEEDED"标记，
     * 触发冷启动对话框（双选项：快速启动/一步步聊聊）。
     * ========================================================================
     */
    @Operation(summary = "AI 对话（v2.1 — 带历史上下文 + 用户画像）")
    @PostMapping("/chat")
    public ApiResponse<ChatResponse> chat(@RequestBody ChatRequest request) {
        try {
            /* ① 从 Spring Security 的上下文获取当前登录用户 ID */
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();

            /*
             * ② 会话管理：前端传入 conversationId 保持上下文
             *    第一次对话时前端不传，后端自动生成 UUID
             */
            String conversationId = request.getConversationId();
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = UUID.randomUUID().toString();
            }

            /* ③ 构建消息列表（含摘要 + 原始消息 + 字符阈值控制） */
            List<Map<String, String>> messages = memoryService.buildContextMessages(
                    userId, conversationId, request.getMessage());

            /* ⑦ 保存用户消息到数据库 chat_messages 表 */
            memoryService.saveMessage(userId, conversationId, "user", request.getMessage());

            /*
             * ⑧ 调用大模型 API
             *    chatWithHistory() 内部会读 userId 对应的 user_api_keys，
             *    优先用用户自定义的 API Key，没有则回退到环境变量
             */
            String reply = llmService.chatWithHistory(userId, messages);

            /* ⑨ 保存 AI 回复到数据库 */
            memoryService.saveMessage(userId, conversationId, "assistant", reply);

            /*
             * ⑩ 自笔记触发检查
             *    每5条消息 + 距上次触发≥2小时 → 自动调 LLM 总结更新用户画像
             *    如果有 Agent 新报告 → 跳过时间和消息数限制，立即更新
             */
            memoryService.maybeTriggerSelfNote(userId, conversationId);

            /* ⑪ 异步触发摘要检查 */
            memoryService.triggerSummarize(userId, conversationId);

            /* ⑫ 返回是否有画像，供前端判断是否显示冷启动 */
            boolean hasProfile = memoryService.getUserProfile(userId) != null;
            ChatResponse data = new ChatResponse(reply, hasProfile,
                    hasProfile ? null : "COLD_START_NEEDED", conversationId);
            return ApiResponse.success(data);

        } catch (IOException e) {
            /* 网络 IO 异常（如 DeepSeek API 超时/无法连接） */
            log.error("AI 对话失败(IO异常): {}", e.getMessage());
            return ApiResponse.error(400, e.getMessage());
        } catch (Exception e) {
            /* 兜底：任何未预料的异常都返回友好提示，不暴露堆栈 */
            log.error("AI 对话失败(未知异常): {}", e.getMessage(), e);
            return ApiResponse.error(500, "AI 服务暂时不可用，请稍后再试");
        }
    }

    /*
     * ========================================================================
     * POST /api/agent/extract-plan — 从对话历史提取规划草案（核心）
     * ========================================================================
     *
     * 【需求层面】
     * 用户在 Chat 页面和 AI 聊了一段时间后，觉得规划基本确定了，
     * 点击对话栏上方的「确认AI规划」按钮，触发这个接口。
     * 后端读取整个对话历史，用独立的 LLM 调用（不是之前的聊天）来提取
     * 结构化的规划 JSON，返回给前端展示。
     *
     * 【为什么不用 SAVE_PLAN 标签了？】
     * 早期版本是 AI 在回复中输出 [SAVE_PLAN] 标签来触发规划保存，
     * 但这种方式不稳定——AI 有时不输出标签、有时格式错误。
     * 现在改为：
     *   ① AI 正常用自然语言聊天
     *   ② 用户觉得可以了，主动点按钮
     *   ③ 后端用新的 LLM 调用专门提取 JSON（用"JSON 生成器"角色）
     *   ④ 前端展示卡片，用户确认后再保存
     *
     * 【技术链路】
     * 前端 Chat.vue                 后端 AgentController           LLM
     * ┌─────────────┐  POST        ┌────────────────┐  JSON prompt  ┌─────┐
     * │ 用户点       │─────────────→│ extractPlan()   │──────────────→│ AI  │
     * │ "确认AI规划" │              │ 读对话历史       │←──JSON 草案──│     │
     * │             │←──草案 JSON──│ 解析/重试        │              └─────┘
     * │ 展示卡片     │              └────────────────┘
     * │ "确认规划"   │
     * └──────┬──────┘
     *        │→ POST /api/plans/generate（实际保存）
     *
     * 【数据结构——三段式规划草案】
     * {
     *   "goal": "考研408",                          ← 终极目标
     *   "duration_weeks": 27,                       ← 总周数
     *   "daily_hours": 8,                           ← 每日可用小时
     *   "phases": [                                  ← 阶段列表
     *     {
     *       "name": "基础攻坚期",
     *       "week_start": 1, "week_end": 12,
     *       "goals": [{"title":"高数","target":"一轮结束"}],      ← 阶段目标
     *       "daily_tasks": [{"title":"背单词","estimated_minutes":30}], ← 每日任务
     *       "milestones": [{"date":"2026-09-01","title":"考研报名"}]  ← 里程碑
     *     }
     *   ]
     * }
     *
     * 【设计要点】
     * - 用独立 LLM 调用 + "JSON 生成器"角色，避免规划 Agent 角色干扰
     * - 解析失败自动重试一次（改用完整的用户信息辅助）
     * - 清理 markdown 代码块（AI 有时会输出 ```json ... ```）
     * - 同时支持 snake_case 和 camelCase 键名
     * ========================================================================
     */
    @Operation(summary = "从对话中提取规划草案", description = "基于当前对话历史和用户画像，让AI提取/生成一份规划草案（纯JSON，无标签）。用于前端「确认AI规划」按钮。")
    @PostMapping("/extract-plan")
    public ApiResponse<?> extractPlan(@RequestBody Map<String, Object> request) {
        try {
            /* 从 JWT 获取当前用户 ID */
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();

            /*
             * 获取会话 ID——前端传入 conversation_id（snake_case）
             * 兼容旧版前端可能传 conversationId（camelCase）
             */
            String conversationId = (String) request.get("conversation_id");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = (String) request.get("conversationId");
            }
            if (conversationId == null || conversationId.isBlank()) {
                return ApiResponse.error("conversation_id 不能为空");
            }

            /* ① 加载用户画像（供重试时使用） */
            String systemPrompt = memoryService.assembleSystemPrompt(userId);

            /* ② 读取该会话的完整对话历史 */
            List<ChatMessage> history = memoryService.getConversationMessages(conversationId, userId);
            StringBuilder conversationText = new StringBuilder();
            for (ChatMessage msg : history) {
                conversationText.append(msg.getRole()).append(": ").append(msg.getContent()).append("\n");
            }
            if (conversationText.isEmpty()) {
                return ApiResponse.error("对话历史为空，无法提取规划");
            }

            /*
             * ③ 构造提取 prompt——用"JSON 生成器"角色
             *    关键设计：不混入私人 Agent 的 System Prompt，
             *    避免 AI 以"规划助手"身份输出对话，只让它输出 JSON
             */
            String extractPrompt = "你是一个 JSON 生成器。根据以下对话历史，输出一个完整的规划草案 JSON。"
                    + "只输出 JSON，不要有任何其他文字。\n\n对话历史：\n" + conversationText
                    + "\n\nJSON 格式：{\"goal\":\"...\",\"duration_weeks\":数字,\"daily_hours\":数字,\"phases\":[{\"name\":\"...\",\"description\":\"...\",\"week_start\":1,\"week_end\":4,\"daily_hours\":数字,\"goals\":[{\"title\":\"...\",\"target\":\"...\"}],\"daily_tasks\":[{\"title\":\"...\",\"estimated_minutes\":30}],\"weekly_tasks\":[{\"title\":\"...\",\"estimated_minutes\":30,\"schedule\":\"saturday\"}],\"milestones\":[{\"date\":\"YYYY-MM-DD\",\"title\":\"...\"}]}]}"
                    + "（当前日期 " + userDateService.getToday(userId) + "，所有里程碑日期必须使用当前日期之后的日期）\n"
                    + "注意：\n"
                    + "- daily_tasks 是每天都能执行的具体动作\n"
                    + "- weekly_tasks 是每周特定日期才执行的任务（如真题只在周六做），schedule 指定星期几（monday/tuesday/.../weekday/weekend）\n"
                    + "- 四个数组都不能为空，缺少的维度按常识补充合理内容";

            /* ④ 第一次调用：纯 JSON 角色，不传 userId（不走用户自定义配置） */
            String llmReply = llmService.chatWithSystem(extractPrompt, "生成 JSON");

            /* ⑤ 清理——AI 有时会输出 ```json ... ```，需要去掉 */
            String cleanJson = llmReply;
            if (cleanJson.contains("```")) {
                cleanJson = cleanJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
            }
            /* 只取第一个 { 到最后一个 }，去除 AI 多余的文字 */
            int braceStart = cleanJson.indexOf("{");
            int braceEnd = cleanJson.lastIndexOf("}");
            if (braceStart != -1 && braceEnd > braceStart) {
                cleanJson = cleanJson.substring(braceStart, braceEnd + 1);
            }

            /* ⑥ 解析 JSON，失败则重试——带用户画像辅助 */
            Map<String, Object> planDraft = null;
            try {
                planDraft = objectMapper.readValue(cleanJson, LinkedHashMap.class);
            } catch (Exception e1) {
                log.warn("extract-plan 首次解析失败，重试一次: {}", e1.getMessage());
                /*
                 * 重试策略：第一次失败后，改用带用户完整信息的 prompt
                 * 让 AI 不仅能从对话提取，还能根据用户画像（目标/背景等）
                 * 补充合理的规划内容
                 */
                String retryPrompt = systemPrompt + "\n\n"
                        + "【提取规划指令】\n"
                        + "请根据以上用户信息（画像+规划+执行数据）以及下面的对话历史，提取或生成一份完整的学习规划草案。\n\n"
                        + "规则：\n"
                        + "1. 如果对话中已明确规划内容，直接提取；如果还不明确，根据用户目标合理规划\n"
                        + "2. 每个阶段必须包含四类内容：goals（阶段目标）、daily_tasks（每日任务）、weekly_tasks（周任务）、milestones（里程碑事件）\n"
                        + "3. weekly_tasks 用 schedule 字段指定周几执行（如 monday / wednesday,friday / weekday / weekend）\n"
                        + "4. 四个数组都不能为空\n\n"
                        + "【输出要求——严格遵循】\n"
                        + "只输出纯 JSON，不要加任何其他文字、不要加 markdown 代码块、不要加 [SAVE_PLAN] 或 [/SAVE_PLAN] 标签。\n"
                        + "JSON 格式同前。\n\n"
                        + "对话历史：\n" + conversationText;
                String retryReply = llmService.chatWithSystem(userId, retryPrompt, "请根据以上信息生成规划草案");
                String retryClean = retryReply;
                if (retryClean.contains("```")) {
                    retryClean = retryClean.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                }
                int rs = retryClean.indexOf("{");
                int re = retryClean.lastIndexOf("}");
                if (rs != -1 && re > rs) {
                    retryClean = retryClean.substring(rs, re + 1);
                }
                try {
                    planDraft = objectMapper.readValue(retryClean, LinkedHashMap.class);
                } catch (Exception e2) {
                    log.error("extract-plan 重试解析也失败: {}", e2.getMessage());
                    return ApiResponse.error("AI 生成的规划格式有误，请稍后再试或重新描述目标");
                }
            }

            /* ⑦ 确保 phases 不为空 */
            if (planDraft != null) {
                List<?> phases = (List<?>) planDraft.getOrDefault("phases", List.of());
                if (phases.isEmpty()) {
                    return ApiResponse.error("AI 未能生成有效的规划内容，请重新描述目标");
                }
            }

            /* ⑧ 返回 JSON 草案给前端，前端渲染 PlanSummaryCard */
            return ApiResponse.success(planDraft);

        } catch (Exception e) {
            log.error("extract-plan 失败: {}", e.getMessage(), e);
            return ApiResponse.error("提取规划失败: " + e.getMessage());
        }
    }

    @Operation(summary = "检查规划草案分类（不保存）", description = "检查AI输出的规划是否覆盖三类，补齐缺失维度，返回给用户确认后再保存。")
    @PostMapping("/check-draft")
    public ApiResponse<?> checkDraft(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> phases = (List<Map<String, Object>>) request.get("phases");
            if (phases == null || phases.isEmpty()) {
                return ApiResponse.error("phases 不能为空");
            }

            // 检查每个阶段是否有四段结构
            boolean allComplete = true;
            List<Map<String, Object>> phaseChecks = new ArrayList<>();
            for (Map<String, Object> phase : phases) {
                Map<String, Object> check = new LinkedHashMap<>();
                check.put("name", phase.get("name"));
                List<?> goals = (List<?>) phase.getOrDefault("goals", List.of());
                List<?> daily = (List<?>) phase.getOrDefault("daily_tasks", List.of());
                List<?> weekly = (List<?>) phase.getOrDefault("weekly_tasks", List.of());
                List<?> ms = (List<?>) phase.getOrDefault("milestones", List.of());
                check.put("has_goals", !goals.isEmpty());
                check.put("has_daily_tasks", !daily.isEmpty());
                check.put("has_weekly_tasks", !weekly.isEmpty());
                check.put("has_milestones", !ms.isEmpty());
                if (goals.isEmpty() || daily.isEmpty() || ms.isEmpty()) {
                    allComplete = false;
                }
                phaseChecks.add(check);
            }

            if (allComplete) {
                // 三类齐全 → 直接返回，前端可立即保存
                return ApiResponse.success(Map.of(
                        "complete", true,
                        "message", "三类齐全，可直接保存",
                        "phases", phases,
                        "phase_checks", phaseChecks
                ));
            }

            // 有缺失维度 → 调用 AI 补齐
            String prompt = "你是一个学习规划分类助手。以下规划内容缺少部分维度，请补充完整。\n\n"
                    + "维度说明：\n"
                    + "  - phase_goal：阶段目标（该阶段结束时要达到的程度）\n"
                    + "  - daily_recurring：每日重复执行的具体任务\n"
                    + "  - weekly：每周特定日期执行的任务（不是每天做）\n"
                    + "  - milestone：有具体日期的重要事件\n\n"
                    + "规则：\n"
                    + "1. 保留每个阶段原有的 description、week_start、week_end 字段不变\n"
                    + "2. 只补充缺失的 goals、daily_tasks、weekly_tasks、milestones 内容\n"
                    + "3. 如果某个维度已有内容，不要重复添加\n"
                    + "4. weekly_tasks 用 schedule 字段指定星期几（如 saturday / monday,wednesday,friday / weekday / weekend）\n\n"
                    + "输出格式（严格 JSON，不要包含 markdown 代码块标记）：\n"
                    + "{\n"
                    + "  \"phases\": [\n"
                    + "    {\n"
                    + "      \"name\": \"阶段名称\",\n"
                    + "      \"description\": \"阶段描述\",\n"
                    + "      \"week_start\": 1,\n"
                    + "      \"week_end\": 4,\n"
                    + "      \"goals\": [{\"title\": \"科目\", \"target\": \"达成的程度\"}],\n"
                    + "      \"daily_tasks\": [{\"title\": \"任务\", \"estimated_minutes\": 数字}],\n"
                    + "      \"weekly_tasks\": [{\"title\": \"任务\", \"estimated_minutes\": 数字, \"schedule\": \"saturday\"}],\n"
                    + "      \"milestones\": [{\"date\": \"YYYY-MM-DD\", \"title\": \"事件\"}]\n"
                    + "    }\n"
                    + "  ]\n"
                    + "}";

            String jsonStr = objectMapper.writeValueAsString(phases);
            String userMsg = "请检查并补齐以下规划内容，确保每个阶段都有 goals、daily_tasks、milestones 三个维度：\n" + jsonStr;

            String llmResponse = llmService.chatWithSystem(userId, prompt, userMsg);
            String cleanJson = llmResponse.contains("```")
                    ? llmResponse.replaceAll("(?s)```(?:json)?\\s*", "").trim()
                    : llmResponse;

            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(cleanJson);
            com.fasterxml.jackson.databind.JsonNode filledPhases = root.get("phases");

            // 合并：只将 AI 补齐的分类内容写回原始 phases，保留原有字段
            List<Map<String, Object>> mergedPhases = new ArrayList<>();
            if (filledPhases != null && filledPhases.isArray()) {
                for (int i = 0; i < filledPhases.size() && i < phases.size(); i++) {
                    Map<String, Object> original = phases.get(i);
                    com.fasterxml.jackson.databind.JsonNode filled = filledPhases.get(i);
                    Map<String, Object> merged = new LinkedHashMap<>(original);
                    // 仅替换原本缺失的分类，已有内容保持不动
                    Map<String, Object> check = i < phaseChecks.size() ? phaseChecks.get(i) : Map.of();
                    if (Boolean.FALSE.equals(check.get("has_goals")) && filled.has("goals"))
                        merged.put("goals", objectMapper.treeToValue(filled.get("goals"), List.class));
                    if (Boolean.FALSE.equals(check.get("has_daily_tasks")) && filled.has("daily_tasks"))
                        merged.put("daily_tasks", objectMapper.treeToValue(filled.get("daily_tasks"), List.class));
                    if (Boolean.FALSE.equals(check.get("has_weekly_tasks")) && filled.has("weekly_tasks"))
                        merged.put("weekly_tasks", objectMapper.treeToValue(filled.get("weekly_tasks"), List.class));
                    if (Boolean.FALSE.equals(check.get("has_milestones")) && filled.has("milestones"))
                        merged.put("milestones", objectMapper.treeToValue(filled.get("milestones"), List.class));
                    mergedPhases.add(merged);
                }
            }

            return ApiResponse.success(Map.of(
                    "complete", false,
                    "message", "已补齐缺失维度，请确认",
                    "phases", mergedPhases.isEmpty() ? objectMapper.treeToValue(filledPhases, List.class) : mergedPhases,
                    "phase_checks", phaseChecks
            ));

        } catch (Exception e) {
            log.error("检查规划草案失败", e);
            return ApiResponse.error("分类检查失败: " + e.getMessage());
        }
    }

    @Operation(summary = "总结日报", description = "AI 聚合今日数据生成日报 + 调整询问。首批实现的核心闭环端点。")
    @PostMapping("/daily-review")
    public ApiResponse<?> dailyReview() {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String userKey = "dr_" + userId;

            // 防止重复点击（多次点击只触发一次 LLM）
            if (dailyReviewLocks.containsKey(userKey) && dailyReviewLocks.get(userKey)) {
                return ApiResponse.error("正在生成日报，请稍候");
            }
            dailyReviewLocks.put(userKey, true);

            try {
                // 1. 组装完整 prompt（System Prompt + 今日数据 + 日报指令）
                String reviewPrompt = memoryService.assembleDailyReviewPrompt(userId);

                // 2. 调 LLM（200s 超时，跟 chat 端点一致）
                String llmReply = llmService.chatWithSystem(userId, reviewPrompt,
                        "请生成今日日报总结");

                // 3. 解析 LLM 响应
                String cleanReply = llmReply;
                // 提取 ===DAILY_REPORT_JSON=== 包裹的 JSON
                String reportJson = null;
                int jsonStart = llmReply.indexOf("===DAILY_REPORT_JSON===");
                if (jsonStart != -1) {
                    int contentStart = jsonStart + "===DAILY_REPORT_JSON===".length();
                    int jsonEnd = llmReply.indexOf("===/DAILY_REPORT_JSON===", contentStart);
                    if (jsonEnd == -1) jsonEnd = llmReply.length();
                    reportJson = llmReply.substring(contentStart, jsonEnd).trim();
                    // 去掉日报 JSON 部分，只保留自然语言日报文本
                    cleanReply = llmReply.substring(0, jsonStart).trim();
                }

                // 兼容清理：旧 prompt 可能残留 SAVE_PLAN，日报流程不再返回规划草案。
                int spStart = llmReply.indexOf("[SAVE_PLAN]");
                if (spStart != -1) {
                    cleanReply = llmReply.substring(0, spStart).trim();
                }

                // 4. 解析 JSON
                Map<String, Object> jsonData = new LinkedHashMap<>();
                if (reportJson != null) {
                    // 清理可能的 markdown 代码块
                    if (reportJson.contains("```")) {
                        reportJson = reportJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                    }
                    // 只取第一个 { 到最后一个 }
                    int bs = reportJson.indexOf("{");
                    int be = reportJson.lastIndexOf("}");
                    if (bs != -1 && be > bs) {
                        reportJson = reportJson.substring(bs, be + 1);
                    }
                    try {
                        jsonData = objectMapper.readValue(reportJson, LinkedHashMap.class);
                    } catch (Exception e) {
                        log.warn("解析日报JSON失败: {}", e.getMessage());
                        jsonData = new LinkedHashMap<>();
                        jsonData.put("date", userDateService.getToday(userId).toString());
                    }
                }

                // 5. 检测是否需要询问调整
                boolean adjustmentAsked = false;
                if (jsonData.containsKey("adjustment_asked")) {
                    Object adj = jsonData.get("adjustment_asked");
                    adjustmentAsked = adj instanceof Boolean ? (Boolean) adj : "true".equals(String.valueOf(adj));
                }

                // 6. 存储日报上下文（供 process 端点使用）
                Map<String, Object> context = new LinkedHashMap<>();
                context.put("daily_reply", cleanReply);
                context.put("daily_json", jsonData);
                context.put("adjustment_asked", adjustmentAsked);
                dailyReviewContexts.put(userId, context);

                // 7. 返回给前端
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("reply", cleanReply);
                result.put("json_data", jsonData);
                result.put("has_report", true);

                // 不需要调整时，告诉前端跳过询问面板
                if (!adjustmentAsked) {
                    result.put("auto_finalize", true);
                }

                return ApiResponse.success(result);

            } finally {
                dailyReviewLocks.put(userKey, false);
            }

        } catch (IOException e) {
            log.error("daily-review LLM调用失败: {}", e.getMessage());
            // 降级：返回原始聚合数据
            Map<String, Object> fallback = memoryService.buildFallbackDailyReport(
                    SecurityContextHolder.getContext().getAuthentication().getName());
            return ApiResponse.success(Map.of(
                    "reply", "AI 洞察暂时不可用，以下为今日数据概览：",
                    "json_data", fallback,
                    "has_report", true,
                    "fallback", true
            ));
        } catch (Exception e) {
            log.error("daily-review 失败: {}", e.getMessage(), e);
            return ApiResponse.error("生成日报失败: " + e.getMessage());
        }
    }

    @Operation(summary = "处理用户对日报调整询问的回复", description = "完整决策树：用户回复后走对应分支（A-1/A-2/B-1-a/B-1-b/B-2-a/B-2-b），返回 action 和可选的调整方案。")
    @PostMapping("/daily-review/process")
    public ApiResponse<?> processDailyReview(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            // 同时支持 snake_case 和 camelCase
            String userResponse = (String) request.getOrDefault("user_response", "");
            if (userResponse.isBlank()) {
                userResponse = (String) request.getOrDefault("userResponse", "");
            }
            if (userResponse.isBlank()) {
                return ApiResponse.error("user_response 不能为空");
            }

            // 1. 组装决策树 prompt
            String processPrompt = memoryService.assembleDailyProcessPrompt(
                    userId, userResponse);

            // 2. 调 LLM（200s 超时）
            String llmReply = llmService.chatWithSystem(userId, processPrompt,
                    "请根据用户回复走对应决策树分支");

            // 3. 解析结果
            String cleanReply = llmReply;

            // 兼容清理：旧 prompt 可能残留 SAVE_PLAN，日报处理流程不再返回规划草案。
            int spStart = llmReply.indexOf("[SAVE_PLAN]");
            if (spStart != -1) {
                cleanReply = llmReply.substring(0, spStart).trim();
            }

            // 提取 ===PROCESS_RESULT===
            String action = "finalize";
            String reasoning = "";
            int prStart = llmReply.indexOf("===PROCESS_RESULT===");
            if (prStart != -1) {
                int contentStart = prStart + "===PROCESS_RESULT===".length();
                int prEnd = llmReply.indexOf("===/PROCESS_RESULT===", contentStart);
                if (prEnd == -1) prEnd = llmReply.length();
                String prJson = llmReply.substring(contentStart, prEnd).trim();
                if (prJson.contains("```")) {
                    prJson = prJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                }
                int bs = prJson.indexOf("{");
                int be = prJson.lastIndexOf("}");
                if (bs != -1 && be > bs) {
                    prJson = prJson.substring(bs, be + 1);
                }
                try {
                    Map<String, Object> prData = objectMapper.readValue(prJson, LinkedHashMap.class);
                    action = (String) prData.getOrDefault("action", "finalize");
                    reasoning = (String) prData.getOrDefault("reasoning", "");
                } catch (Exception e) {
                    log.warn("解析 PROCESS_RESULT 失败: {}", e.getMessage());
                }
                // 从回复中移除 PROCESS_RESULT 标签
                cleanReply = cleanReply.replaceAll("===PROCESS_RESULT===[\\s\\S]*?===/PROCESS_RESULT===", "").trim();
            }

            // 4. 构建返回
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reply", cleanReply);
            if ("show_plan".equals(action)) {
                action = "user_adjust";
            }
            result.put("action", action); // finalize / user_adjust
            result.put("reasoning", reasoning);

            return ApiResponse.success(result);

        } catch (IOException e) {
            log.error("daily-review/process LLM调用失败: {}", e.getMessage());
            return ApiResponse.error("AI 处理失败，请重试或直接确认日报: " + e.getMessage());
        } catch (Exception e) {
            log.error("daily-review/process 失败: {}", e.getMessage(), e);
            return ApiResponse.error("处理回复失败: " + e.getMessage());
        }
    }

    @Operation(summary = "日报完成确认", description = "用户确认日报后，执行 ⑧⑨⑩：保存日报 + 更新信息包 + 清除Agent报告")
    @PostMapping("/daily-review/finalize")
    public ApiResponse<?> finalizeDailyReview(@RequestBody(required = false) Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            LocalDate today = userDateService.getToday(userId);

            // 从请求中获取日报数据
            String reply = (String) request.getOrDefault("reply", "");
            @SuppressWarnings("unchecked")
            Map<String, Object> jsonData = (Map<String, Object>) request.getOrDefault("json_data", Map.of());

            String aiInsight = (String) jsonData.getOrDefault("ai_insight", reply);
            if (aiInsight == null || aiInsight.isBlank()) aiInsight = reply;

            String adjustmentSummary = (String) request.getOrDefault("adjustment_summary", "");
            String conversationId = (String) request.getOrDefault("conversation_id", "");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = (String) request.getOrDefault("conversationId", "");
            }

            // ⑧ 计算当日完成率，写入 json_data 供效率日历使用
            // 使用 TaskAggregationService 的实时时间加权完成率，和日报口径一致
            try {
                TaskAggregationService.DailyTaskSnapshot snapshot = taskAggregationService.getDailySnapshot(userId, today);
                double completionRate = Math.round(snapshot.getCompletionRate() * 100.0) / 100.0;
                // 转成百分比（如 0.654 → 65.4），与历史 json_data 中 completion_rate 的格式一致
                jsonData.put("completion_rate", (int) Math.round(completionRate * 100));
            } catch (Exception e) {
                log.warn("计算日报完成率失败，不影响保存: {}", e.getMessage());
            }

            // ⑨ 保存日报到 daily_reports 表（如已有当日记录则覆盖更新）
            String contentJson = objectMapper.writeValueAsString(Map.of(
                    "reply", reply,
                    "json_data", jsonData
            ));
            memoryService.saveDailyReport(userId, today, contentJson, aiInsight, adjustmentSummary);

            // ⑨ 更新信息包（user_profiles）：取日报 JSON 中的 profile_updates
            boolean infoPackageUpdated = infoPackageUpdateService.updateFullInfoPackage(
                    userId,
                    conversationId,
                    memoryService.assembleSystemPrompt(userId)
                            + "\n\n[Confirmed daily report]\n"
                            + reply
                            + "\n\n[Daily report structured data]\n"
                            + objectMapper.writeValueAsString(jsonData)
                            + "\n\nTreat this confirmed daily report as a recent key change in the updated full info package."
            );

            // ⑩ Agent 报告由 Private Agent 对话时读取并同步，日报不负责清除
            log.info("用户 {} 日报 finalize 完成（⑧⑨）", userId);

            return ApiResponse.success(Map.of(
                    "saved", true,
                    "info_package_updated", infoPackageUpdated,
                    "report_date", today.toString(),
                    "message", "日报已保存"
            ));

        } catch (Exception e) {
            log.error("finalize 日报失败: {}", e.getMessage(), e);
            return ApiResponse.error("保存日报失败: " + e.getMessage());
        }
    }

    @Operation(summary = "提取日报最终版", description = "根据当前对话（初始日报+用户反馈+AI修正），生成最终版日报并返回。")
    @PostMapping("/daily-review/extract")
    public ApiResponse<?> extractDailyReview(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String conversationId = (String) request.getOrDefault("conversation_id", "");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = (String) request.getOrDefault("conversationId", "");
            }
            if (conversationId.isBlank()) {
                return ApiResponse.error("conversation_id 不能为空");
            }

            // 1. 读取对话历史
            List<ChatMessage> messages = memoryService.getConversationMessages(conversationId, userId);
            if (messages.isEmpty()) {
                return ApiResponse.error("对话历史为空，请先生成初始日报");
            }

            // 2. 只取今天的对话消息（避免 LLM 混淆日期）
            LocalDate today = userDateService.getToday(userId);
            List<ChatMessage> todayMessages = messages.stream()
                    .filter(m -> m.getCreatedAt() != null
                            && m.getCreatedAt().toLocalDate().equals(today))
                    .toList();
            // 如果今天没有消息，回退到最近 24h 的消息
            if (todayMessages.isEmpty()) {
                LocalDateTime cutoff = today.atStartOfDay();
                todayMessages = messages.stream()
                        .filter(m -> m.getCreatedAt() != null
                                && m.getCreatedAt().isAfter(cutoff))
                        .toList();
            }
            // 如果仍然为空，取最后 20 条消息
            if (todayMessages.isEmpty()) {
                todayMessages = messages.size() > 20
                        ? messages.subList(messages.size() - 20, messages.size())
                        : messages;
            }

            // 3. 构建提取 prompt（明确指定日期）
            StringBuilder conversationText = new StringBuilder();
            for (ChatMessage msg : todayMessages) {
                String role = "assistant".equals(msg.getRole()) ? "AI" : "用户";
                conversationText.append(role).append("：").append(msg.getContent()).append("\n\n");
            }

            // 获取今日任务快照，注入 prompt 让 LLM 参考最新数据
            String todayTaskSnapshot = memoryService.assembleDailyTaskSnapshotForPrompt(userId, today);

            String extractPrompt = "你是一个日报整理助手。请根据用户和 AI 关于今日（" + today + "）日报的对话，"
                    + "以及今日实际任务执行数据，输出**今日（" + today + "）的最终版日报**。\n\n"
                    + "【今日任务执行数据】\n" + todayTaskSnapshot + "\n\n"
                    + "【对话记录（仅今日）】\n" + conversationText + "\n\n"
                    + "要求：\n"
                    + "1. 日报日期必须是 " + today + "，不要写其他日期\n"
                    + "2. 包含三部分：今日执行、发现的问题、下一步建议\n"
                    + "3. 必须体现用户反馈后采纳的修正内容\n"
                    + "4. 用合理的 markdown 格式输出\n"
                    + "5. 不要包含「根据对话」这类引用式表述，直接输出日报正文\n"
                    + "6. 今日任务执行数据是权威来源，以此为准，对话中的估算数据仅供参考";

            // 4. 调 LLM 合成最终版
            String llmReply = llmService.chatWithSystem(userId, extractPrompt,
                    "请根据对话记录和今日数据生成今日（" + today + "）的最终版日报");

            // 5. 清理可能的 SAVE_PLAN 残留
            int spStart = llmReply.indexOf("[SAVE_PLAN]");
            if (spStart != -1) {
                llmReply = llmReply.substring(0, spStart).trim();
            }

            String reportTitle = "📅 " + today + " 日报（最终版）\n\n";
            String finalReply = reportTitle + llmReply;

            // 6. 保存到 chat_messages（作为 assistant 消息）
            memoryService.saveMessage(userId, conversationId, "assistant", finalReply);

            // 7. 提取今日聚合数据作为 json_data（供前端确认时保存，确保基于最新任务数据）
            Map<String, Object> jsonData = new LinkedHashMap<>();
            try {
                jsonData = memoryService.buildFallbackDailyReport(userId);
                jsonData.put("date", today.toString());
            } catch (Exception e) {
                log.warn("提取日报json_data失败: {}", e.getMessage());
            }

            // 8. 返回给前端（含 json_data 供确认保存使用）
            return ApiResponse.success(Map.of(
                    "reply", finalReply,
                    "json_data", jsonData,
                    "conversation_id", conversationId
            ));

        } catch (Exception e) {
            log.error("extract-daily-review 失败: {}", e.getMessage(), e);
            return ApiResponse.error("提取日报失败: " + e.getMessage());
        }
    }

    /*
     * 防重复点击锁（ConcurrentHashMap 保证线程安全）
     * 日报生成需要调 LLM，耗时可能 10s+，防止用户连续点击多次
     */
    private final java.util.concurrent.ConcurrentMap<String, Boolean> dailyReviewLocks =
            new java.util.concurrent.ConcurrentHashMap<>();

    /*
     * 日报上下文缓存
     * daily-review 端点生成的日报内容存放在这里，
     * process 端点从中读取上次的日报内容 + JSON 数据 + 是否询问调整
     */
    private final java.util.concurrent.ConcurrentMap<String, Map<String, Object>> dailyReviewContexts =
            new java.util.concurrent.ConcurrentHashMap<>();
}
