/*
 * ============================================================================
 * PlanningService.java — 规划生成与管理（核心业务服务）
 * ============================================================================
 *
 * 【功能定位】
 * 负责一切与"规划"相关的业务逻辑：
 *   ① 规划生成草案（generatePlanDraft — 快速启动流程）
 *   ② 从对话确认保存规划（savePlanFromConversation — 核心）
 *   ③ 三段式结构解析（goals/daily_tasks/milestones）
 *   ④ 阶段/任务 CRUD（createPhase/updatePhase/deletePhase/createTask 等）
 *   ⑤ 规划版本管理（原地更新 vs 新建）
 *   ⑥ 用户画像同步（syncProfileWithPlan）
 *   ⑦ AI 自检分类补齐（classifyAndFillPlan）
 *
 * 【答辩要点——需求层面】
 * 规划是整个项目的数据骨架。用户和 AI 聊出来的规划，最终都通过这个
 * Service 保存到数据库。保存时做以下事情：
 *   ① 解析三段式结构（goals → phase_goal, daily_tasks → daily_recurring,
 *      milestones → milestone）
 *   ② 逐阶段写入 plan_phases 表，逐任务写入 plan_tasks 表
 *   ③ 同步用户画像（goal/daily_capacity/current_phase 等）
 *   ④ 自动修正 duration_weeks（取所有阶段的 max week_end）
 *
 * 【技术要点——三段式存储】
 * plan_tasks 表用 task_category 字段区分任务类型：
 *   'phase_goal'       → 阶段目标（我的规划页展示）
 *   'daily_recurring'  → 每日重复任务（日历/Todo 中查询时合成）
 *   'milestone'        → 里程碑（日历高亮）
 *   'weekly'           → 周任务（按周几出现 + 进度追踪）
 *
 * 关键设计：规划任务不预创建 Todo，而是"查询时合成"。
 * 详见 TaskAggregationService。
 *
 * 【技术要点——原地更新策略】
 * savePlanFromConversation() 检测到已有活跃规划时：
 *   → 按阶段名合并（同名更新、新名插入、旧名删除）
 *   → 清空旧任务、写入新任务
 *   → 版本号递增（v1.0 → v1.1 → ...）
 *   这样不会产生多个"active"规划导致混乱。
 *
 * 【数据结构——涉及的表】
 * plans             → 规划主表（goal/weeks/hours/version）
 * plan_phases       → 阶段表（name/dates/status/daily_hours/plan_version）
 * plan_tasks        → 任务表（category/title/minutes/milestone_date/plan_version）
 * task_change_log   → 变更日志（记录每次增删改）
 * task_completions  → 完成记录（按天记录，清理旧任务时删除）
 * user_profiles     → 用户画像（保存规划后同步）
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.dto.request.*;
import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.Todo;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.UserProfileMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TodoMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlanningService {

    private final LLMService llmService;
    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TaskChangeLogService taskChangeLogService;
    private final ObjectMapper objectMapper;
    private final TodoMapper todoMapper;
    private final MemoryService memoryService;
    private final UserProfileMapper userProfileMapper;
    private final UserDateService userDateService;
    private final com.aethel.mapper.TaskCompletionMapper taskCompletionMapper;

    /**
     * 生成规划草稿（不保存到数据库，仅做预览）。
     * 供前端"快速启动"流程中使用：用户看到草案后确认/再调整。
     */
    public Map<String, Object> generatePlanDraft(GeneratePlanRequest request, String userId) {
        String systemPrompt = "你是一个专业的学习规划助手。请根据用户的目标和时间安排，生成一份详细的长期规划。"
                + "规划中的每个阶段包含四类内容：goals（阶段目标）、daily_tasks（每日重复任务）、weekly_tasks（每周特定日期执行的任务）、milestones（重要节点）。"
                + "只输出 JSON，不要包含其他文字说明。JSON 格式：\n"
                + "{\n"
                + "  \"phases\": [\n"
                + "    {\n"
                + "      \"name\": \"阶段名称\",\n"
                + "      \"description\": \"阶段描述\",\n"
                + "      \"week_start\": 1,\n"
                + "      \"week_end\": 4,\n"
                + "      \"daily_hours\": 8,\n"
                + "      \"goals\": [\n"
                + "        {\"title\": \"科目名\", \"target\": \"该阶段结束要达成的程度\"}\n"
                + "      ],\n"
                + "      \"daily_tasks\": [\n"
                + "        {\"title\": \"具体可执行的动作\", \"estimated_minutes\": 30}\n"
                + "      ],\n"
                + "      \"weekly_tasks\": [\n"
                + "        {\"title\": \"具体可执行的动作\", \"estimated_minutes\": 30, \"schedule\": \"monday, wednesday, friday\"}\n"
                + "      ],\n"
                + "      \"milestones\": [\n"
                + "        {\"date\": \"YYYY-MM-DD\", \"title\": \"事件名\", \"description\": \"\"}\n"
                + "      ]\n"
                + "    }\n"
                + "  ]\n"
                + "}\n"
                + "每个阶段可以有不同的 daily_hours（每日可用小时数），如果某个阶段不填则默认与顶层的 daily_hours 一致。\n"
                + "goals 描述程度（如'掌握2000词'），不是动作。\n"
                + "daily_tasks 是每天都能执行的具体动作。\n"
                + "weekly_tasks 是每周特定日期才执行的任务，schedule 字段指定执行的星期几（如 monday / wednesday,friday / weekday 工作日 / weekend 周末）。\n"
                + "milestones 必须含具体日期。\n"
                + "四个数组都不能为空，如果某个维度没有内容就按常识补充合理内容。";

        String userMessage = String.format(
                "目标：%s\n周期：%d周\n每天可用：%s小时\n当前水平：%s",
                request.getGoal(), request.getDurationWeeks(), request.getDailyHours(),
                request.getCurrentLevel() != null ? request.getCurrentLevel() : "无");

        try {
            String llmResponse = llmService.chatWithSystem(systemPrompt, userMessage);
            String jsonStr = llmResponse.contains("```")
                    ? llmResponse.replaceAll("(?s)```(?:json)?\\s*", "").trim()
                    : llmResponse;
            JsonNode root = objectMapper.readTree(jsonStr);
            JsonNode phasesNode = root.get("phases");
            if (phasesNode == null || !phasesNode.isArray()) {
                throw new RuntimeException("LLM 返回格式异常：缺少 phases 数组");
            }

            List<Map<String, Object>> phaseList = new ArrayList<>();
            for (JsonNode phaseNode : phasesNode) {
                Map<String, Object> phaseMap = new LinkedHashMap<>();
                phaseMap.put("name", phaseNode.get("name").asText());
                phaseMap.put("description", phaseNode.has("description") ? phaseNode.get("description").asText() : "");
                phaseMap.put("week_start", phaseNode.get("week_start").asInt());
                phaseMap.put("week_end", phaseNode.get("week_end").asInt());
                if (phaseNode.has("daily_hours") && !phaseNode.get("daily_hours").isNull()) {
                    phaseMap.put("daily_hours", phaseNode.get("daily_hours").asDouble());
                }

                // v2.2: 解析三段结构
                List<Map<String, Object>> goalList = new ArrayList<>();
                JsonNode goalsNode = phaseNode.get("goals");
                if (goalsNode != null && goalsNode.isArray()) {
                    for (JsonNode gn : goalsNode) {
                        Map<String, Object> gm = new LinkedHashMap<>();
                        gm.put("title", gn.get("title").asText());
                        gm.put("target", gn.has("target") ? gn.get("target").asText() : "");
                        gm.put("type", "goal");
                        goalList.add(gm);
                    }
                }
                phaseMap.put("goals", goalList);

                List<Map<String, Object>> dailyList = new ArrayList<>();
                JsonNode dailyNode = phaseNode.get("daily_tasks");
                if (dailyNode != null && dailyNode.isArray()) {
                    for (JsonNode dn : dailyNode) {
                        Map<String, Object> dm = new LinkedHashMap<>();
                        dm.put("title", dn.get("title").asText());
                        dm.put("type", "daily");
                        dm.put("estimated_minutes", dn.has("estimated_minutes") ? dn.get("estimated_minutes").asInt() : null);
                        dailyList.add(dm);
                    }
                }
                phaseMap.put("daily_tasks", dailyList);

                List<Map<String, Object>> msList = new ArrayList<>();
                JsonNode msNode = phaseNode.get("milestones");
                if (msNode != null && msNode.isArray()) {
                    for (JsonNode mn : msNode) {
                        Map<String, Object> mm = new LinkedHashMap<>();
                        mm.put("title", mn.get("title").asText());
                        mm.put("type", "milestone");
                        mm.put("date", mn.has("date") ? mn.get("date").asText() : "");
                        msList.add(mm);
                    }
                }
                phaseMap.put("milestones", msList);

                // v2.3: 解析 weekly_tasks（周任务）
                List<Map<String, Object>> weeklyList = new ArrayList<>();
                JsonNode weeklyNode = phaseNode.get("weekly_tasks");
                if (weeklyNode != null && weeklyNode.isArray()) {
                    for (JsonNode wn : weeklyNode) {
                        Map<String, Object> wm = new LinkedHashMap<>();
                        wm.put("title", wn.get("title").asText());
                        wm.put("type", "weekly");
                        wm.put("estimated_minutes", wn.has("estimated_minutes") ? wn.get("estimated_minutes").asInt() : null);
                        wm.put("schedule", wn.has("schedule") ? wn.get("schedule").asText() : "");
                        weeklyList.add(wm);
                    }
                }
                phaseMap.put("weekly_tasks", weeklyList);

                // 兼容旧格式：tasks 数组
                List<Map<String, Object>> taskList = new ArrayList<>();
                JsonNode tasksNode = phaseNode.get("tasks");
                boolean hasNewFormat = goalList.size() + dailyList.size() + msList.size() > 0;
                if (tasksNode != null && tasksNode.isArray() && !hasNewFormat) {
                    for (JsonNode taskNode : tasksNode) {
                        Map<String, Object> taskMap = new LinkedHashMap<>();
                        taskMap.put("title", taskNode.get("title").asText());
                        taskMap.put("type", taskNode.has("type") ? taskNode.get("type").asText() : "daily");
                        taskMap.put("priority", taskNode.has("priority") ? taskNode.get("priority").asText() : "P1");
                        taskMap.put("estimated_minutes", taskNode.has("estimated_minutes") ? taskNode.get("estimated_minutes").asInt() : null);
                        taskList.add(taskMap);
                    }
                }
                phaseMap.put("tasks", taskList);
                phaseList.add(phaseMap);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("goal", request.getGoal());
            result.put("duration_weeks", request.getDurationWeeks());
            result.put("daily_hours", request.getDailyHours());
            result.put("phases", phaseList);
            return result;

        } catch (IOException e) {
            log.error("调用 DeepSeek 生成规划草稿失败", e);
            throw new RuntimeException("AI 服务暂时不可用，请稍后再试", e);
        }
    }

    /**
     * 生成规划：调用 DeepSeek 生成结构化规划内容并持久化。
     *
     * @param request 用户输入的规划参数
     * @param userId  当前用户 ID
     * @return 包含 planId、phases 等信息的 Map
     */
    @Transactional
    public Map<String, Object> generatePlan(GeneratePlanRequest request, String userId) {
        // v2.2: 如果前端传了 phases（来自对话确认），直接使用，不调 LLM
        // savePlanFromConversation 内部会处理"原地更新"或"新建"
        if (request.getPhases() != null && !request.getPhases().isEmpty()) {
            return savePlanFromConversation(request, userId);
        }

        // 暂停其他活跃规划（仅新生成规划时暂停旧的）
        List<Plan> activePlans = planMapper.findByUserIdAndStatus(userId, "active");
        for (Plan p : activePlans) {
            p.setStatus("paused");
            p.setUpdatedAt(LocalDateTime.now());
            planMapper.updateById(p);
        }

        // 构建系统提示词（v2.3: 四层结构 — goals / daily_tasks / weekly_tasks / milestones）
        String systemPrompt = "你是一个专业的学习规划助手。请根据用户的目标和时间安排，生成一份详细的长期规划。"
                + "规划中的每个阶段包含四类内容，分别输出到四个数组中。\n\n"
                + "四类内容的定义：\n"
                + "  1. goals（阶段目标）：该阶段结束时要达到的**程度/结果**，如'掌握2000词'、'学完高数上册'\n"
                + "  2. daily_tasks（每日重复任务）：每天可**具体执行的动作**，如'背单词60分钟'、'看武忠祥基础篇1节+做对应660题20道'\n"
                + "  3. weekly_tasks（周任务）：每周特定日期执行的任务，如'做一套真题'只在周六做，不是每天做\n"
                + "  4. milestones（重要节点）：有**具体日期**的关键事件，如考研报名(2026-10-10)\n\n"
                + "核心规范：\n"
                + "- daily_tasks 必须是你认为用户**每天都能执行的具体动作**，不要写阶段描述\n"
                + "- weekly_tasks 是**不是每天做**的任务，用 schedule 字段指定周几执行（monday / tuesday / wednesday / thursday / friday / saturday / sunday / weekday / weekend），多个日期用逗号分隔\n"
                + "- 错误的例子：把'做真题'放到 daily_tasks 里 → 真题不是每天做，应放在 weekly_tasks\n"
                + "- 正确的例子：'做一套数学真题' → weekly_tasks 且 schedule='saturday'\n"
                + "- goals 描述要达成的程度，不是动作本身\n"
                + "- milestones 必须含具体日期\n"
                + "- 每个阶段可以有不同的 daily_hours（每日可用小时数），如果某个阶段不填则默认与顶层的 daily_hours 一致。\n\n"
                + "只输出 JSON，不要包含其他文字说明。JSON 格式：\n"
                + "{\n"
                + "  \"phases\": [\n"
                + "    {\n"
                + "      \"name\": \"阶段名称\",\n"
                + "      \"description\": \"阶段描述\",\n"
                + "      \"week_start\": 1,\n"
                + "      \"week_end\": 4,\n"
                + "      \"daily_hours\": 8,\n"
                + "      \"start_date\": \"YYYY-MM-DD\",\n"
                + "      \"end_date\": \"YYYY-MM-DD\",\n"
                + "      \"goals\": [\n"
                + "        {\"title\": \"科目名\", \"target\": \"该阶段结束要达到的程度\"}\n"
                + "      ],\n"
                + "      \"daily_tasks\": [\n"
                + "        {\"title\": \"具体可执行的动作\", \"estimated_minutes\": 数字}\n"
                + "      ],\n"
                + "      \"weekly_tasks\": [\n"
                + "        {\"title\": \"具体可执行的动作\", \"estimated_minutes\": 数字, \"schedule\": \"saturday\"}\n"
                + "      ],\n"
                + "      \"milestones\": [\n"
                + "        {\"date\": \"YYYY-MM-DD\", \"title\": \"事件名\", \"description\": \"\"}\n"
                + "      ]\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        String userMessage = String.format(
                "目标：%s\n周期：%d周\n每天可用：%s小时\n当前水平：%s",
                request.getGoal(),
                request.getDurationWeeks(),
                request.getDailyHours(),
                request.getCurrentLevel() != null ? request.getCurrentLevel() : "无"

        );

        try {
            String llmResponse = llmService.chatWithSystem(systemPrompt, userMessage);
            log.debug("LLM 原始响应: {}", llmResponse);

            // 解析 JSON（兼容 LLM 可能用 ```json 包裹的情况）
            String jsonStr = llmResponse;
            if (jsonStr.contains("```")) {
                jsonStr = jsonStr.replaceAll("(?s)```(?:json)?\\s*", "").trim();
            }

            JsonNode root = objectMapper.readTree(jsonStr);
            JsonNode phasesNode = root.get("phases");
            if (phasesNode == null || !phasesNode.isArray()) {
                throw new RuntimeException("LLM 返回格式异常：缺少 phases 数组");
            }

            // 创建规划
            Plan plan = new Plan();
            plan.setUserId(userId);
            plan.setGoal(request.getGoal());
            plan.setDurationWeeks(request.getDurationWeeks());
            plan.setDailyHours(request.getDailyHours() != null
                    ? BigDecimal.valueOf(request.getDailyHours()) : null);
            plan.setCurrentLevel(request.getCurrentLevel());
            plan.setStatus("active");
            plan.setVersion("v1.0");
            plan.setCreatedAt(LocalDateTime.now());
            plan.setUpdatedAt(LocalDateTime.now());
            planMapper.insert(plan);

            String planId = plan.getPlanId();

            // 计算阶段日期
            LocalDate planStartDate = LocalDate.now();
            List<Map<String, Object>> phaseList = new ArrayList<>();

            for (JsonNode phaseNode : phasesNode) {
                PlanPhase phase = new PlanPhase();
                phase.setPlanId(planId);
                phase.setName(phaseNode.get("name").asText());
                phase.setDescription(phaseNode.has("description")
                        ? phaseNode.get("description").asText() : null);
                phase.setWeekStart(phaseNode.get("week_start").asInt());
                phase.setWeekEnd(phaseNode.get("week_end").asInt());
                if (phaseNode.has("daily_hours") && !phaseNode.get("daily_hours").isNull()) {
                    phase.setDailyHours(java.math.BigDecimal.valueOf(phaseNode.get("daily_hours").asDouble()));
                }

                // 计算阶段起止日期
                LocalDate phaseStart = planStartDate.plusWeeks(phase.getWeekStart() - 1);
                LocalDate phaseEnd = planStartDate.plusWeeks(phase.getWeekEnd()).minusDays(1);
                phase.setStartDate(phaseStart);
                phase.setEndDate(phaseEnd);
                phase.setProgress(BigDecimal.ZERO);

                planPhaseMapper.insert(phase);
                String phaseId = phase.getPhaseId();

                // v2.2: 解析三层结构 — goals / daily_tasks / milestones
                List<Map<String, Object>> taskList = new ArrayList<>();
                List<Map<String, Object>> goalList = new ArrayList<>();
                List<Map<String, Object>> milestoneList = new ArrayList<>();

                // 1. 解析 goals（阶段目标）
                JsonNode goalsNode = phaseNode.get("goals");
                if (goalsNode != null && goalsNode.isArray()) {
                    for (JsonNode g : goalsNode) {
                        String title = g.get("title").asText();
                        String target = g.has("target") ? g.get("target").asText() : "";
                        PlanTask goal = new PlanTask();
                        goal.setPhaseId(phaseId);
                        goal.setPlanId(planId);
                        goal.setTitle(title + " → " + target);
                        goal.setTaskCategory("phase_goal");
                        goal.setPriority("P0");
                        goal.setCompleted(false);
                        planTaskMapper.insert(goal);
                        Map<String, Object> gm = new LinkedHashMap<>();
                        gm.put("task_id", goal.getTaskId());
                        gm.put("title", goal.getTitle());
                        goalList.add(gm);
                    }
                }

                // 2. 解析 daily_tasks（每日重复任务）
                JsonNode dailyTasksNode = phaseNode.get("daily_tasks");
                if (dailyTasksNode != null && dailyTasksNode.isArray()) {
                    for (JsonNode dt : dailyTasksNode) {
                        PlanTask daily = new PlanTask();
                        daily.setPhaseId(phaseId);
                        daily.setPlanId(planId);
                        daily.setTitle(dt.get("title").asText());
                        daily.setTaskCategory("daily_recurring");
                        daily.setPriority("P1");
                        daily.setEstimatedMinutes(dt.has("estimated_minutes")
                                ? dt.get("estimated_minutes").asInt() : null);
                        daily.setCompleted(false);
                        planTaskMapper.insert(daily);
                        Map<String, Object> dm = new LinkedHashMap<>();
                        dm.put("task_id", daily.getTaskId());
                        dm.put("title", daily.getTitle());
                        taskList.add(dm);
                    }
                }

                // 3. 解析 milestones（重要节点）
                JsonNode milestonesNode = phaseNode.get("milestones");
                if (milestonesNode != null && milestonesNode.isArray()) {
                    for (JsonNode ms : milestonesNode) {
                        PlanTask milestone = new PlanTask();
                        milestone.setPhaseId(phaseId);
                        milestone.setPlanId(planId);
                        milestone.setTitle(ms.get("title").asText());
                        milestone.setTaskCategory("milestone");
                        milestone.setPriority("P0");
                        if (ms.has("date")) {
                            milestone.setMilestoneDate(LocalDate.parse(ms.get("date").asText()));
                        }
                        milestone.setCompleted(false);
                        planTaskMapper.insert(milestone);
                        Map<String, Object> mm = new LinkedHashMap<>();
                        mm.put("task_id", milestone.getTaskId());
                        mm.put("title", milestone.getTitle());
                        milestoneList.add(mm);
                    }
                }

                // v2.3: 解析 weekly_tasks（周任务）
                JsonNode weeklyTasksNode = phaseNode.get("weekly_tasks");
                if (weeklyTasksNode != null && weeklyTasksNode.isArray()) {
                    for (JsonNode wt : weeklyTasksNode) {
                        PlanTask weekly = new PlanTask();
                        weekly.setPhaseId(phaseId);
                        weekly.setPlanId(planId);
                        weekly.setTitle(wt.get("title").asText());
                        weekly.setTaskCategory("weekly");
                        weekly.setPriority("P1");
                        weekly.setEstimatedMinutes(wt.has("estimated_minutes")
                                ? wt.get("estimated_minutes").asInt() : null);
                        if (wt.has("schedule") && !wt.get("schedule").isNull()) {
                            weekly.setWeeklySchedule(wt.get("schedule").asText());
                        }
                        weekly.setCompleted(false);
                        planTaskMapper.insert(weekly);
                        Map<String, Object> wm = new LinkedHashMap<>();
                        wm.put("task_id", weekly.getTaskId());
                        wm.put("title", weekly.getTitle());
                        taskList.add(wm);
                    }
                }

                // 4. 兼容旧格式：备用的 tasks 数组（仅新格式全部缺失时使用）
                JsonNode tasksNode = phaseNode.get("tasks");
                boolean hasNewFormat = (goalsNode != null && goalsNode.isArray() && goalsNode.size() > 0)
                        || (dailyTasksNode != null && dailyTasksNode.isArray() && dailyTasksNode.size() > 0)
                        || (milestonesNode != null && milestonesNode.isArray() && milestonesNode.size() > 0);
                if (tasksNode != null && tasksNode.isArray() && !tasksNode.isEmpty() && !hasNewFormat) {
                    // 只有旧格式有 tasks 且新格式全部缺失时才解析
                    for (JsonNode taskNode : tasksNode) {
                        PlanTask task = new PlanTask();
                        task.setPhaseId(phaseId);
                        task.setPlanId(planId);
                        task.setTitle(taskNode.get("title").asText());
                        task.setTaskCategory(taskNode.has("type") ? convertLegacyType(taskNode.get("type").asText()) : "daily_recurring");
                        task.setPriority(taskNode.has("priority") ? taskNode.get("priority").asText() : "P1");
                        task.setEstimatedMinutes(taskNode.has("estimated_minutes")
                                ? taskNode.get("estimated_minutes").asInt() : null);
                        task.setCompleted(false);
                        planTaskMapper.insert(task);
                        Map<String, Object> taskMap = new LinkedHashMap<>();
                        taskMap.put("task_id", task.getTaskId());
                        taskMap.put("title", task.getTitle());
                        taskList.add(taskMap);
                    }
                }

                Map<String, Object> phaseMap = new LinkedHashMap<>();
                phaseMap.put("phase_id", phaseId);
                phaseMap.put("name", phase.getName());
                phaseMap.put("week_start", phase.getWeekStart());
                phaseMap.put("week_end", phase.getWeekEnd());
                phaseMap.put("description", phase.getDescription());
                phaseMap.put("tasks", taskList);
                phaseList.add(phaseMap);
            }

            // 自动修正 duration_weeks：取所有阶段的 max(week_end)，而非用户传入的值
            int maxWeekEnd = phaseList.stream()
                    .mapToInt(pm -> ((Number) pm.get("week_end")).intValue())
                    .max().orElse(plan.getDurationWeeks() != null ? plan.getDurationWeeks() : 1);
            if (!Objects.equals(plan.getDurationWeeks(), maxWeekEnd)) {
                log.info("自动修正 duration_weeks: {} → {}（来自阶段周数）", plan.getDurationWeeks(), maxWeekEnd);
                plan.setDurationWeeks(maxWeekEnd);
                plan.setUpdatedAt(LocalDateTime.now());
                planMapper.updateById(plan);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("plan_id", planId);
            result.put("goal", plan.getGoal());
            result.put("status", plan.getStatus());
            result.put("phases", phaseList);
            result.put("created_at", plan.getCreatedAt().toString());

            // v2.2: AI 自检分类 + 补齐缺失维度
            try {
                Map<String, Object> classifyResult = classifyAndFillPlan(planId, userId);
                result.put("classification", classifyResult);
                log.info("规划 {} 分类完成: {}", planId, classifyResult.get("summary"));
            } catch (Exception e) {
                log.warn("规划 {} 分类失败（不影响已保存的规划）: {}", planId, e.getMessage());
            }

            // v2.1: 从对话历史生成/同步用户画像
            syncProfileWithPlan(userId, plan);

            return result;

        } catch (IOException e) {
            log.error("调用 DeepSeek 生成规划失败", e);
            throw new RuntimeException("AI 服务暂时不可用，请稍后再试", e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> savePlanFromConversation(GeneratePlanRequest request, String userId) {
        // 如果已有活跃规划，原地更新而非新建（保持连续性）
        List<Plan> existingActive = planMapper.findByUserIdAndStatus(userId, "active");
        Plan plan;
        String planId;
        String planVersion;
        LocalDate psd = LocalDate.now();

        Map<String, PlanPhase> existingPhaseMap = new LinkedHashMap<>();
        if (!existingActive.isEmpty()) {
            // 复用已有规划
            plan = existingActive.get(0);
            planId = plan.getPlanId();
            plan.setGoal(request.getGoal());
            plan.setDurationWeeks(request.getDurationWeeks());
            plan.setDailyHours(request.getDailyHours() != null ? BigDecimal.valueOf(request.getDailyHours()) : null);
            plan.setCurrentLevel(request.getCurrentLevel());
            planVersion = incrementPlanVersion(plan.getVersion());
            plan.setVersion(planVersion);
            plan.setUpdatedAt(LocalDateTime.now());

            // 按名称索引现有阶段
            List<PlanPhase> oldPhases = planPhaseMapper.findByPlanId(planId);
            for (PlanPhase op : oldPhases) {
                existingPhaseMap.put(op.getName(), op);
            }
            // 收集新请求中所有阶段名
            Set<String> newPhaseNames = new HashSet<>();
            for (Map<String, Object> pd : request.getPhases()) {
                String name = mapString(pd, "", "name");
                if (!name.isEmpty()) newPhaseNames.add(name);
            }
            // 不在新请求中的旧阶段 → 标记截止日期为今天（保留历史完成记录）
            for (PlanPhase op : oldPhases) {
                if (!newPhaseNames.contains(op.getName())) {
                    List<PlanTask> oldTasks = planTaskMapper.findByPhaseId(op.getPhaseId());
                    LocalDate effectiveEnd = LocalDate.now();
                    for (PlanTask ot : oldTasks) {
                        ot.setEffectiveEndDate(effectiveEnd);
                        planTaskMapper.updateById(ot);
                    }
                    op.setStatus("completed");
                    planPhaseMapper.updateById(op);
                }
            }

            planMapper.updateById(plan);
            log.info("原地更新规划 {}（版本 {})，合并阶段", planId, plan.getVersion());
        } else {
            // 新建规划
            plan = new Plan();
            plan.setUserId(userId); plan.setGoal(request.getGoal());
            plan.setDurationWeeks(request.getDurationWeeks());
            plan.setDailyHours(request.getDailyHours() != null ? BigDecimal.valueOf(request.getDailyHours()) : null);
            plan.setCurrentLevel(request.getCurrentLevel());
            planVersion = "v1.0";
            plan.setStatus("active"); plan.setVersion(planVersion);
            plan.setCreatedAt(LocalDateTime.now()); plan.setUpdatedAt(LocalDateTime.now());
            planMapper.insert(plan);
            planId = plan.getPlanId();
        }

        List<Map<String, Object>> phaseList = new ArrayList<>();
        for (Map<String, Object> pd : request.getPhases()) {
            String phaseName = mapString(pd, "阶段", "name");
            int ws = mapInt(pd, 1, "week_start", "weekStart");
            int we = mapInt(pd, 4, "week_end", "weekEnd");

            // 合并模式：检查同名阶段是否已存在
            PlanPhase phase = existingPhaseMap != null ? existingPhaseMap.get(phaseName) : null;
            boolean isNew = (phase == null);
            if (isNew) {
                phase = new PlanPhase();
                phase.setPlanId(planId);
                phase.setName(phaseName);
            }
            phase.setPlanVersion(planVersion);
            phase.setDescription(mapString(pd, "", "description"));
            phase.setWeekStart(ws); phase.setWeekEnd(we);
            Double phaseDailyHours = mapDouble(pd, "daily_hours", "dailyHours");
            if (phaseDailyHours != null) {
                phase.setDailyHours(java.math.BigDecimal.valueOf(phaseDailyHours));
            }
            phase.setStartDate(psd.plusWeeks(ws - 1));
            phase.setEndDate(psd.plusWeeks(we).minusDays(1));
            if (isNew) {
                phase.setProgress(BigDecimal.ZERO);
                planPhaseMapper.insert(phase);
            } else {
                planPhaseMapper.updateById(phase);
                // 旧任务标记截止日期为今天（次日生效：当天仍按旧规划算，明天用新任务）
                // 保留 task_id + task_completions，供仪表盘/报表按日期聚合历史完成记录
                List<PlanTask> oldTasks = planTaskMapper.findByPhaseId(phase.getPhaseId());
                LocalDate effectiveEnd = LocalDate.now();
                for (PlanTask ot : oldTasks) {
                    ot.setEffectiveEndDate(effectiveEnd);
                    planTaskMapper.updateById(ot);
                }
            }
            String pid = phase.getPhaseId();

            // v2.2: 解析三段结构 — goals / daily_tasks / milestones
            // 1) goals（阶段目标）
            List<Map<String, Object>> goalsData = mapList(pd, "goals");
            for (Map<String, Object> gd : goalsData) {
                String title = mapString(gd, "", "title");
                String target = mapString(gd, "", "target");
                String fullTitle = title + (target.isEmpty() ? "" : " → " + target);
                PlanTask t = new PlanTask();
                t.setPhaseId(pid); t.setPlanId(planId);
                t.setPlanVersion(planVersion);
                t.setTitle(fullTitle);
                t.setTaskCategory("phase_goal");
                t.setPriority("P0");
                t.setCompleted(false);
                planTaskMapper.insert(t);
            }

            // 2) daily_tasks（每日重复任务）
            List<Map<String, Object>> dailyData = mapList(pd, "daily_tasks", "dailyTasks");
            for (Map<String, Object> dd : dailyData) {
                PlanTask t = new PlanTask();
                t.setPhaseId(pid); t.setPlanId(planId);
                t.setPlanVersion(planVersion);
                t.setTitle(mapString(dd, "任务", "title"));
                t.setTaskCategory("daily_recurring");
                t.setPriority(mapString(dd, "P1", "priority"));
                t.setEstimatedMinutes(mapInteger(dd, "estimated_minutes", "estimatedMinutes"));
                t.setCompleted(false);
                planTaskMapper.insert(t);
            }

            // 3) milestones（重要节点）
            List<Map<String, Object>> msData = mapList(pd, "milestones");
            for (Map<String, Object> md : msData) {
                PlanTask t = new PlanTask();
                t.setPhaseId(pid); t.setPlanId(planId);
                t.setPlanVersion(planVersion);
                t.setTitle(mapString(md, "事件", "title"));
                t.setTaskCategory("milestone");
                t.setPriority("P0");
                String milestoneDate = mapString(md, null, "date");
                if (milestoneDate != null) {
                    try { t.setMilestoneDate(java.time.LocalDate.parse(milestoneDate)); }
                    catch (Exception e) { /* 忽略日期解析失败 */ }
                }
                t.setCompleted(false);
                planTaskMapper.insert(t);
            }

            // v2.3: 4) weekly_tasks（周任务）
            List<Map<String, Object>> weeklyData = mapList(pd, "weekly_tasks", "weeklyTasks");
            for (Map<String, Object> wd : weeklyData) {
                PlanTask t = new PlanTask();
                t.setPhaseId(pid); t.setPlanId(planId);
                t.setPlanVersion(planVersion);
                t.setTitle(mapString(wd, "任务", "title"));
                t.setTaskCategory("weekly");
                t.setPriority(mapString(wd, "P1", "priority"));
                t.setEstimatedMinutes(mapInteger(wd, "estimated_minutes", "estimatedMinutes"));
                String schedule = mapString(wd, null, "schedule");
                if (schedule != null) {
                    t.setWeeklySchedule(schedule);
                }
                t.setCompleted(false);
                planTaskMapper.insert(t);
            }

            // 5) 兼容旧格式：tasks 数组（仅当前四类全部为空时使用）
            List<Map<String, Object>> tasksData = mapList(pd, "tasks");
            boolean hasNewFormat = !goalsData.isEmpty() || !dailyData.isEmpty() || !msData.isEmpty() || !weeklyData.isEmpty();
            if (!hasNewFormat && !tasksData.isEmpty()) {
                for (Map<String, Object> td : tasksData) {
                    PlanTask t = new PlanTask();
                    t.setPhaseId(pid); t.setPlanId(planId);
                    t.setPlanVersion(planVersion);
                    t.setTitle(mapString(td, "任务", "title"));
                    t.setTaskCategory(convertLegacyType(mapString(td, "daily", "type")));
                    t.setPriority(mapString(td, "P1", "priority"));
                    t.setEstimatedMinutes(mapInteger(td, "estimated_minutes", "estimatedMinutes"));
                    t.setCompleted(false);
                    planTaskMapper.insert(t);
                }
            }

            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("phase_id", pid); pm.put("name", phase.getName());
            pm.put("week_start", phase.getWeekStart()); pm.put("week_end", phase.getWeekEnd());
            phaseList.add(pm);
        }

        // 生成/同步用户画像（首次生成，后续更新goal/phase保持同步）
        syncProfileWithPlan(userId, plan);

        // v2.2: AI 自检分类 + 补齐缺失维度（仅当四段数据全为空时触发）
        Map<String, Object> classifyResult = null;
        boolean needClassify = request.getPhases().stream().allMatch(pd -> {
            List<?> g = mapList(pd, "goals");
            List<?> d = mapList(pd, "daily_tasks", "dailyTasks");
            List<?> w = mapList(pd, "weekly_tasks", "weeklyTasks");
            List<?> m = mapList(pd, "milestones");
            return g.isEmpty() && d.isEmpty() && w.isEmpty() && m.isEmpty();
        });
        if (needClassify) {
            try {
                classifyResult = classifyAndFillPlan(planId, userId);
                log.info("对话规划 {} 分类完成: {}", planId, classifyResult.get("summary"));
            } catch (Exception e) {
                log.warn("对话规划 {} 分类失败: {}", planId, e.getMessage());
            }
        }

        // 自动修正 duration_weeks：取所有阶段的 max(week_end)
        int maxWeekEnd = phaseList.stream()
                .mapToInt(pm -> ((Number) pm.get("week_end")).intValue())
                .max().orElse(plan.getDurationWeeks() != null ? plan.getDurationWeeks() : 1);
        if (!Objects.equals(plan.getDurationWeeks(), maxWeekEnd)) {
            log.info("自动修正 duration_weeks: {} → {}（来自阶段周数）", plan.getDurationWeeks(), maxWeekEnd);
            plan.setDurationWeeks(maxWeekEnd);
            plan.setUpdatedAt(LocalDateTime.now());
            planMapper.updateById(plan);
        }

        // 记录规划确认/更新审计日志
        if (planId != null) {
            String action = existingActive.isEmpty() ? "创建规划" : "更新规划";
            String detail = action + ": " + plan.getGoal()
                    + "（" + phaseList.size() + "阶段, " + maxWeekEnd + "周, " + plan.getDailyHours() + "h/天）";
            taskChangeLogService.record("plan", planId, existingActive.isEmpty() ? "create" : "update",
                    null, detail, "plan_confirm");
            log.info("规划审计: {}", detail);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("plan_id", planId); result.put("goal", plan.getGoal());
        result.put("status", plan.getStatus()); result.put("phases", phaseList);
        result.put("created_at", plan.getCreatedAt().toString());
        result.put("updated", !existingActive.isEmpty()); // 告知前端是原地更新
        if (classifyResult != null) {
            result.put("classification", classifyResult);
        }
        return result;
    }

    /**
     * 获取当前活跃规划（含阶段和任务）。
     *
     * <p>v2.0 改进：
     * <ul>
     *   <li>阶段进度从 Todo 完成率实时计算（替代静态字段）</li>
     *   <li>自动判定阶段状态（已完成/进行中/待开始）</li>
     * </ul>
     *
     * @param userId 当前用户 ID
     * @return 规划完整信息，无规划时返回 null
     */
    public Map<String, Object> getCurrentPlan(String userId) {
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return null;
        }

        Plan plan = plans.get(0);
        String currentVersion = plan.getVersion();
        LocalDate today = userDateService.getToday(userId);
        List<PlanPhase> allPhases = planPhaseMapper.findByPlanId(plan.getPlanId());

        // 只展示当前版本阶段 + 旧版本中已自然结束的阶段（end_date 已过）
        List<PlanPhase> phases = new ArrayList<>();
        for (PlanPhase ph : allPhases) {
            if (currentVersion != null && currentVersion.equals(ph.getPlanVersion())) {
                phases.add(ph);
            } else if (ph.getEndDate() != null && ph.getEndDate().isBefore(today)) {
                phases.add(ph);
            }
        }
        if (phases.isEmpty()) {
            // 兜底：如果一条都没匹配到，回退到全部
            phases = allPhases;
        }
        List<Map<String, Object>> phaseList = new ArrayList<>();

        for (PlanPhase phase : phases) {
            // v2.0: 从 phase_goal + milestone 的完成率计算阶段进度
            // Bug 4: 进度关联阶段目标和重要节点（非 todo 勾选数）
            BigDecimal realProgress = BigDecimal.ZERO;
            List<PlanTask> tasks = planTaskMapper.findByPhaseId(phase.getPhaseId());
            long goalTotal = 0, goalDone = 0;
            long msTotal = 0, msDone = 0;
            for (PlanTask t : tasks) {
                String cat = t.getTaskCategory();
                if ("phase_goal".equals(cat)) {
                    goalTotal++;
                    if (Boolean.TRUE.equals(t.getCompleted())) goalDone++;
                } else if ("milestone".equals(cat)) {
                    msTotal++;
                    if (Boolean.TRUE.equals(t.getCompleted())) msDone++;
                }
            }
            long total = goalTotal + msTotal;
            long completed = goalDone + msDone;
            if (total > 0) {
                realProgress = BigDecimal.valueOf((double) completed / total)
                        .setScale(3, java.math.RoundingMode.HALF_UP);
            }

            // v2.0: 自动判定阶段状态（有手动状态时优先使用）
            String phaseStatus;
            if (phase.getStatus() != null) {
                phaseStatus = phase.getStatus();
            } else if (phase.getEndDate() != null && today.isAfter(phase.getEndDate())) {
                phaseStatus = "completed";
            } else if (phase.getStartDate() != null && !today.isBefore(phase.getStartDate())) {
                phaseStatus = "active";
            } else {
                phaseStatus = "pending";
            }

            // v2.3: 按 task_category 分组（含 weekly）
            List<Map<String, Object>> goalList = new ArrayList<>();
            List<Map<String, Object>> dailyList = new ArrayList<>();
            List<Map<String, Object>> weeklyList = new ArrayList<>();
            List<Map<String, Object>> milestoneList = new ArrayList<>();
            List<Map<String, Object>> otherList = new ArrayList<>();

            for (PlanTask task : tasks) {
                Map<String, Object> taskMap = new LinkedHashMap<>();
                taskMap.put("task_id", task.getTaskId());
                taskMap.put("title", task.getTitle());
                taskMap.put("task_category", task.getTaskCategory());
                taskMap.put("priority", task.getPriority());
                taskMap.put("estimated_minutes", task.getEstimatedMinutes());
                taskMap.put("completed", task.getCompleted());
                // v2.4: 重复周期
                taskMap.put("repeat_type", task.getRepeatType());
                taskMap.put("repeat_config", task.getRepeatConfig());
                taskMap.put("effective_start_date", task.getEffectiveStartDate() != null ? task.getEffectiveStartDate().toString() : null);
                taskMap.put("effective_end_date", task.getEffectiveEndDate() != null ? task.getEffectiveEndDate().toString() : null);

                String cat = task.getTaskCategory();
                if ("phase_goal".equals(cat)) {
                    goalList.add(taskMap);
                } else if ("milestone".equals(cat)) {
                    taskMap.put("milestone_date", task.getMilestoneDate() != null
                            ? task.getMilestoneDate().toString() : null);
                    milestoneList.add(taskMap);
                } else if ("daily_recurring".equals(cat)) {
                    dailyList.add(taskMap);
                } else if ("weekly".equals(cat)) {
                    taskMap.put("weekly_schedule", task.getWeeklySchedule());
                    taskMap.put("weekly_target", task.getWeeklyTarget());
                    taskMap.put("weekly_completed", task.getWeeklyCompleted());
                    weeklyList.add(taskMap);
                } else {
                    otherList.add(taskMap);
                }
            }

            Map<String, Object> phaseMap = new LinkedHashMap<>();
            phaseMap.put("phase_id", phase.getPhaseId());
            phaseMap.put("name", phase.getName());
            phaseMap.put("week_start", phase.getWeekStart());
            phaseMap.put("week_end", phase.getWeekEnd());
            phaseMap.put("start_date", phase.getStartDate() != null ? phase.getStartDate().toString() : null);
            phaseMap.put("end_date", phase.getEndDate() != null ? phase.getEndDate().toString() : null);
            phaseMap.put("daily_hours", phase.getDailyHours());
            phaseMap.put("description", phase.getDescription());
            phaseMap.put("progress", realProgress);
            phaseMap.put("status", phaseStatus);
            phaseMap.put("goals", goalList);
            phaseMap.put("daily_tasks", dailyList);
            phaseMap.put("weekly_tasks", weeklyList);
            phaseMap.put("milestones", milestoneList);
            phaseMap.put("tasks", otherList);
            phaseList.add(phaseMap);
        }

        // 查找当前活跃阶段
        Map<String, Object> currentPhaseMap = null;
        for (PlanPhase phase : phases) {
            if (phase.getStartDate() != null && phase.getEndDate() != null
                    && !today.isBefore(phase.getStartDate()) && !today.isAfter(phase.getEndDate())) {
                currentPhaseMap = new LinkedHashMap<>();
                currentPhaseMap.put("phase_id", phase.getPhaseId());
                currentPhaseMap.put("name", phase.getName());
                currentPhaseMap.put("week_start", phase.getWeekStart());
                currentPhaseMap.put("week_end", phase.getWeekEnd());
                break;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("plan_id", plan.getPlanId());
        result.put("goal", plan.getGoal());
        result.put("duration_weeks", plan.getDurationWeeks());
        result.put("daily_hours", plan.getDailyHours());
        result.put("status", plan.getStatus());
        result.put("phases", phaseList);
        result.put("current_phase", currentPhaseMap);
        result.put("version", plan.getVersion());
        result.put("created_at", plan.getCreatedAt() != null ? plan.getCreatedAt().toString() : null);
        result.put("updated_at", plan.getUpdatedAt() != null ? plan.getUpdatedAt().toString() : null);

        return result;
    }

    // ============================================================
    // 版本 2.0 — 手动编辑 CRUD（直接修改，不生成 AI 建议）
    // ============================================================

    /**
     * 手动新增阶段。
     * 
     */
    @Transactional
    public Map<String, Object> createPhase(String userId, com.aethel.dto.request.CreatePhaseRequest request) {
        Plan plan = planMapper.selectById(request.getPlanId());
        if (plan == null) throw new IllegalArgumentException("规划不存在");
        if (!plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作此规划");

        PlanPhase phase = new PlanPhase();
        phase.setPlanId(request.getPlanId());
        phase.setPlanVersion(plan.getVersion() != null ? plan.getVersion() : "v1.0");
        phase.setName(request.getName());
        phase.setDescription(request.getDescription());
        phase.setWeekStart(request.getWeekStart());
        phase.setWeekEnd(request.getWeekEnd());
        phase.setStartDate(request.getStartDate());
        phase.setEndDate(request.getEndDate());
        phase.setDailyHours(request.getDailyHours());
        phase.setProgress(BigDecimal.ZERO);
        planPhaseMapper.insert(phase);

        recordManualChange(plan.getPlanId(), userId, "phase", phase.getPhaseId(), "create",
                "新增阶段: " + request.getName(), null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("phase_id", phase.getPhaseId());
        result.put("name", phase.getName());
        return result;
    }

    /**
     * 手动更新阶段。
     */
    @Transactional
    public Map<String, Object> updatePhase(String userId, com.aethel.dto.request.UpdatePhaseRequest request) {
        PlanPhase phase = planPhaseMapper.selectById(request.getPhaseId());
        if (phase == null) throw new IllegalArgumentException("阶段不存在");

        Plan plan = planMapper.selectById(phase.getPlanId());
        if (plan == null || !plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        List<Map<String, String>> changes = new ArrayList<>();
        if (request.getName() != null) { changes.add(Map.of("field", "name", "old", phase.getName(), "new", request.getName())); phase.setName(request.getName()); }
        if (request.getDescription() != null) { changes.add(Map.of("field", "description", "old", phase.getDescription() != null ? phase.getDescription() : "", "new", request.getDescription())); phase.setDescription(request.getDescription()); }
        if (request.getWeekStart() != null) { changes.add(Map.of("field", "week_start", "old", String.valueOf(phase.getWeekStart()), "new", String.valueOf(request.getWeekStart()))); phase.setWeekStart(request.getWeekStart()); }
        if (request.getWeekEnd() != null) { changes.add(Map.of("field", "week_end", "old", String.valueOf(phase.getWeekEnd()), "new", String.valueOf(request.getWeekEnd()))); phase.setWeekEnd(request.getWeekEnd()); }
        if (request.getStartDate() != null) { changes.add(Map.of("field", "start_date", "old", phase.getStartDate() != null ? phase.getStartDate().toString() : "", "new", request.getStartDate().toString())); phase.setStartDate(request.getStartDate()); }
        if (request.getEndDate() != null) { changes.add(Map.of("field", "end_date", "old", phase.getEndDate() != null ? phase.getEndDate().toString() : "", "new", request.getEndDate().toString())); phase.setEndDate(request.getEndDate()); }
        if (request.getStatus() != null) { changes.add(Map.of("field", "status", "old", phase.getStatus() != null ? phase.getStatus() : "", "new", request.getStatus())); phase.setStatus(request.getStatus()); }
        if (request.getDailyHours() != null) { changes.add(Map.of("field", "daily_hours", "old", phase.getDailyHours() != null ? phase.getDailyHours().toString() : "null", "new", request.getDailyHours().toString())); phase.setDailyHours(request.getDailyHours()); }
		if (request.getProgress() != null) { phase.setProgress(request.getProgress()); }
        planPhaseMapper.updateById(phase);

        String desc = changes.isEmpty() ? "更新阶段: " + phase.getName()
                : "更新阶段: " + phase.getName() + " (" + changes.stream().map(c -> c.get("field") + ":" + c.get("old") + "→" + c.get("new")).reduce((a, b) -> a + ", " + b).orElse("") + ")";
        recordManualChange(phase.getPlanId(), userId, "phase", phase.getPhaseId(), "update", desc, changes);

        return Map.of("phase_id", phase.getPhaseId(), "updated", true);
    }

    /**
     * 手动删除阶段（级联删除阶段内任务）。
     */
    @Transactional
    public Map<String, Object> deletePhase(String userId, String phaseId) {
        PlanPhase phase = planPhaseMapper.selectById(phaseId);
        if (phase == null) throw new IllegalArgumentException("阶段不存在");

        Plan plan = planMapper.selectById(phase.getPlanId());
        if (plan == null || !plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        List<PlanTask> tasks = planTaskMapper.findByPhaseId(phaseId);
        for (PlanTask task : tasks) {
            planTaskMapper.deleteById(task.getTaskId());
        }
        planPhaseMapper.deleteById(phaseId);

        recordManualChange(phase.getPlanId(), userId, "phase", phaseId, "delete",
                "删除阶段: " + phase.getName(), null);

        return Map.of("deleted", true, "phase_id", phaseId);
    }

    /**
     * 手动新增任务。
     */
    @Transactional
    public Map<String, Object> createTask(String userId, com.aethel.dto.request.CreateTaskRequest request) {
        PlanPhase phase = planPhaseMapper.selectById(request.getPhaseId());
        if (phase == null) throw new IllegalArgumentException("阶段不存在");

        Plan plan = planMapper.selectById(request.getPlanId());
        if (plan == null || !plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        PlanTask task = new PlanTask();
        task.setPhaseId(request.getPhaseId());
        task.setPlanId(request.getPlanId());
        task.setPlanVersion(plan.getVersion() != null ? plan.getVersion() : "v1.0");
        task.setTitle(request.getTitle());
        task.setPriority(request.getPriority() != null ? request.getPriority() : "P1");
        task.setEstimatedMinutes(request.getEstimatedMinutes());
        task.setCompleted(false);
        // 优先使用 taskCategory，fallback 到 type（旧数据兼容）
        String cat = request.getTaskCategory() != null ? request.getTaskCategory()
                : (request.getType() != null ? convertLegacyType(request.getType()) : "daily_recurring");
        task.setTaskCategory(cat);
        if (request.getMilestoneDate() != null && !request.getMilestoneDate().isBlank()) {
            try {
                task.setMilestoneDate(LocalDate.parse(request.getMilestoneDate()));
            } catch (Exception e) {
                throw new IllegalArgumentException("里程碑日期格式错误，应为 YYYY-MM-DD");
            }
        }
        // v2.4: 重复周期
        if (request.getRepeatType() != null && !request.getRepeatType().isBlank()) {
            task.setRepeatType(request.getRepeatType());
            task.setRepeatConfig(request.getRepeatConfig());
        }
        // v2.4: 有效起始日期
        if (request.getEffectiveStartDate() != null && !request.getEffectiveStartDate().isBlank()) {
            try {
                task.setEffectiveStartDate(LocalDate.parse(request.getEffectiveStartDate()));
            } catch (Exception e) {
                throw new IllegalArgumentException("有效起始日期格式错误，应为 YYYY-MM-DD");
            }
        }
        planTaskMapper.insert(task);

        recordManualChange(request.getPlanId(), userId, "task", task.getTaskId(), "create",
                "新增任务: " + request.getTitle(), null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("task_id", task.getTaskId());
        result.put("title", task.getTitle());
        return result;
    }

    /**
     * 手动更新任务（含字段级变更记录）。
     */
    @Transactional
    public Map<String, Object> updateTask(String userId, com.aethel.dto.request.UpdateTaskRequest request) {
        PlanTask task = planTaskMapper.selectById(request.getTaskId());
        if (task == null) throw new IllegalArgumentException("任务不存在");

        Plan plan = planMapper.selectById(task.getPlanId());
        if (plan == null || !plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        List<Map<String, String>> changes = new ArrayList<>();
        if (request.getTitle() != null) {
            changes.add(Map.of("field", "title", "old", task.getTitle(), "new", request.getTitle()));
            task.setTitle(request.getTitle());
        }
        if (request.getTaskCategory() != null) {
            changes.add(Map.of("field", "task_category", "old", task.getTaskCategory(), "new", request.getTaskCategory()));
            task.setTaskCategory(request.getTaskCategory());
        } else if (request.getType() != null) {
            String newCat = convertLegacyType(request.getType());
            changes.add(Map.of("field", "task_category", "old", task.getTaskCategory(), "new", newCat));
            task.setTaskCategory(newCat);
        }
        if (request.getPriority() != null) {
            changes.add(Map.of("field", "priority", "old", task.getPriority(), "new", request.getPriority()));
            task.setPriority(request.getPriority());
        }
        if (request.getEstimatedMinutes() != null) {
            changes.add(Map.of("field", "estimated_minutes", "old", task.getEstimatedMinutes() != null ? String.valueOf(task.getEstimatedMinutes()) : "", "new", String.valueOf(request.getEstimatedMinutes())));
            task.setEstimatedMinutes(request.getEstimatedMinutes());
        }
        if (request.getCompleted() != null) {
            changes.add(Map.of("field", "completed", "old", String.valueOf(task.getCompleted()), "new", String.valueOf(request.getCompleted())));
            task.setCompleted(request.getCompleted());
        }
        // v2.4: 重复周期更新
        if (request.getRepeatType() != null) {
            changes.add(Map.of("field", "repeat_type", "old", task.getRepeatType() != null ? task.getRepeatType() : "", "new", request.getRepeatType()));
            task.setRepeatType(request.getRepeatType());
            if (request.getRepeatConfig() != null) {
                task.setRepeatConfig(request.getRepeatConfig());
            }
        }
        planTaskMapper.updateById(task);

        String desc = changes.isEmpty() ? "更新任务: " + task.getTitle()
                : "更新任务: " + task.getTitle() + " (" + changes.stream().map(c -> c.get("field") + ":" + c.get("old") + "→" + c.get("new")).reduce((a, b) -> a + ", " + b).orElse("") + ")";
        recordManualChange(task.getPlanId(), userId, "task", task.getTaskId(), "update", desc, changes);

        return Map.of("task_id", task.getTaskId(), "updated", true);
    }

    /**
     * 手动删除任务。
     */
    @Transactional
    public Map<String, Object> deleteTask(String userId, String taskId) {
        PlanTask task = planTaskMapper.selectById(taskId);
        if (task == null) throw new IllegalArgumentException("任务不存在");

        Plan plan = planMapper.selectById(task.getPlanId());
        if (plan == null || !plan.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        planTaskMapper.deleteById(taskId);

        recordManualChange(task.getPlanId(), userId, "task", taskId, "delete",
                "删除任务: " + task.getTitle(), null);

        return Map.of("deleted", true, "task_id", taskId);
    }

    /**
     * 记录手动变更到 task_change_log。
     */
    private void recordManualChange(String planId, String userId, String targetType, String targetId,
                                     String action, String description, List<Map<String, String>> changes) {
                // 写入 task_change_log（结构化字段级变更）
        taskChangeLogService.record(targetType, targetId, action, changes, description, "planning_page");
    }

    /** recordManualChange 简化重载（无 changes 明细时用） */
    private void recordManualChange(String planId, String userId, String description) {
        recordManualChange(planId, userId, "task", null, "update", description, null);
    }

    // ============================================================
    // v2.2 — AI 自检分类：将规划任务分为三类，缺失维度自动补齐
    // ============================================================

    /**
     * AI 自检分类 + 补齐缺失维度。
     * <p>
     * 读取 plan_tasks 中已有任务，调用 LLM 将其分类为 phase_goal/daily_recurring/milestone，
     * 并检查三个维度是否都有内容，缺失则自动补齐。
     * </p>
     *
     * @param planId 规划 ID
     * @param userId 用户 ID
     * @return 分类结果摘要（各维度的任务列表）
     */
    @Transactional
    public Map<String, Object> classifyAndFillPlan(String planId, String userId) {
        Plan plan = planMapper.selectById(planId);
        if (plan == null) throw new IllegalArgumentException("规划不存在");
        String planVersion = plan.getVersion() != null ? plan.getVersion() : "v1.0";

        List<PlanPhase> phases = planPhaseMapper.findByPlanId(planId);
        List<Map<String, Object>> phaseData = new ArrayList<>();

        // 按阶段组装任务数据
        for (PlanPhase phase : phases) {
            Map<String, Object> pd = new LinkedHashMap<>();
            pd.put("name", phase.getName());
            pd.put("start_date", phase.getStartDate() != null ? phase.getStartDate().toString() : "");
            pd.put("end_date", phase.getEndDate() != null ? phase.getEndDate().toString() : "");

            List<PlanTask> tasks = planTaskMapper.findByPhaseId(phase.getPhaseId());
            List<Map<String, String>> taskList = new ArrayList<>();
            for (PlanTask t : tasks) {
                Map<String, String> tm = new LinkedHashMap<>();
                tm.put("title", t.getTitle());
                tm.put("task_category", t.getTaskCategory() != null ? t.getTaskCategory() : "daily_recurring");
                taskList.add(tm);
            }
            pd.put("tasks", taskList);
            phaseData.add(pd);
        }

        // 构建分类 prompt
        String systemPrompt = "你是一个学习规划分类助手。请将以下规划内容归类到四个维度，并检查是否有缺失维度需要补充。\n\n"
                + "维度说明：\n"
                + "  - phase_goal：阶段目标（该阶段结束时要达到的程度）\n"
                + "  - daily_recurring：每日重复执行的具体任务\n"
                + "  - weekly：每周特定日期执行的任务（不是每天做，由 schedule 字段指定周几）\n"
                + "  - milestone：有具体日期的重要事件（如报名、考试等）\n\n"
                + "检查规则：\n"
                + "  1. 四个维度各自都应有内容（不能为空数组）\n"
                + "  2. 如果某个维度没有内容，根据常识补充合理内容\n"
                + "  3. daily_tasks 不要写'每天'前缀，直接写任务名称\n"
                + "  4. weekly_tasks 用 schedule 字段指定星期几（如 monday / wednesday,friday / weekday / weekend）\n"
                + "  5. milestones 必须包含具体日期\n\n"
                + "只输出 JSON，不要包含其他文字说明。JSON 格式：\n"
                + "{\n"
                + "  \"phases\": [\n"
                + "    {\n"
                + "      \"name\": \"阶段名称\",\n"
                + "      \"goals\": [\n"
                + "        {\"title\": \"科目名\", \"target\": \"该阶段结束要达成的程度\"}\n"
                + "      ],\n"
                + "      \"daily_tasks\": [\n"
                + "        {\"title\": \"任务名\", \"estimated_minutes\": 数字}\n"
                + "      ],\n"
                + "      \"weekly_tasks\": [\n"
                + "        {\"title\": \"任务名\", \"estimated_minutes\": 数字, \"schedule\": \"saturday\"}\n"
                + "      ],\n"
                + "      \"milestones\": [\n"
                + "        {\"date\": \"YYYY-MM-DD\", \"title\": \"事件名\", \"description\": \"\"}\n"
                + "      ]\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        try {
            String jsonStr;
            try {
                jsonStr = objectMapper.writeValueAsString(phaseData);
            } catch (Exception e) {
                log.warn("序列化阶段数据失败", e);
                return Map.of("classified", false, "message", "数据序列化失败");
            }

            String userMessage = "规划目标：" + plan.getGoal() + "\n\n各阶段任务：\n" + jsonStr;
            String llmResponse = llmService.chatWithSystem(systemPrompt, userMessage);
            log.debug("分类 LLM 响应: {}", llmResponse);

            // 解析 JSON
            String cleanJson = llmResponse.contains("```")
                    ? llmResponse.replaceAll("(?s)```(?:json)?\\s*", "").trim()
                    : llmResponse;
            JsonNode root = objectMapper.readTree(cleanJson);
            JsonNode phasesNode = root.get("phases");
            if (phasesNode == null || !phasesNode.isArray()) {
                throw new RuntimeException("分类 LLM 返回格式异常：缺少 phases 数组");
            }

            // 记录每个维度的数量用于返回
            int goalCount = 0, dailyCount = 0, weeklyCount = 0, milestoneCount = 0;
            boolean hasFilled = false;

            // 遍历每个阶段的任务，清空重建 task_category
            for (int i = 0; i < phasesNode.size() && i < phases.size(); i++) {
                JsonNode classifiedPhase = phasesNode.get(i);
                PlanPhase phase = phases.get(i);
                String phaseId = phase.getPhaseId();

                // 先清除该阶段所有任务旧的 task_category（重新分类）
                List<PlanTask> existingTasks = planTaskMapper.findByPhaseId(phaseId);
                for (PlanTask t : existingTasks) {
                    t.setTaskCategory(null);
                    planTaskMapper.updateById(t);
                }

                // 1. 处理 goals → 标记或新增
                JsonNode goalsNode = classifiedPhase.get("goals");
                if (goalsNode != null && goalsNode.isArray()) {
                    for (JsonNode g : goalsNode) {
                        String title = g.get("title").asText();
                        String target = g.has("target") ? g.get("target").asText() : "";
                        String fullTitle = title + " → " + target;

                        // 查找是否已存在匹配的任务
                        PlanTask existing = existingTasks.stream()
                                .filter(t -> t.getTitle().contains(title) || title.contains(t.getTitle()))
                                .findFirst().orElse(null);

                        if (existing != null) {
                            existing.setTaskCategory("phase_goal");
                            existing.setPlanVersion(existing.getPlanVersion() != null ? existing.getPlanVersion() : planVersion);
                            planTaskMapper.updateById(existing);
                        } else {
                            // 新增阶段目标
                            PlanTask newTask = new PlanTask();
                            newTask.setPhaseId(phaseId);
                            newTask.setPlanId(planId);
                            newTask.setPlanVersion(planVersion);
                            newTask.setTitle(fullTitle);
                            newTask.setTaskCategory("phase_goal");
                            newTask.setPriority("P0");
                            newTask.setCompleted(false);
                            planTaskMapper.insert(newTask);
                            hasFilled = true;
                        }
                        goalCount++;
                    }
                }

                // 2. 处理 daily_tasks → 标记或新增
                JsonNode dailyTasksNode = classifiedPhase.get("daily_tasks");
                if (dailyTasksNode != null && dailyTasksNode.isArray()) {
                    for (JsonNode dt : dailyTasksNode) {
                        String title = dt.get("title").asText();

                        PlanTask existing = existingTasks.stream()
                                .filter(t -> t.getTitle().equals(title) || t.getTitle().contains(title))
                                .findFirst().orElse(null);

                        if (existing != null) {
                            existing.setTaskCategory("daily_recurring");
                            existing.setPlanVersion(existing.getPlanVersion() != null ? existing.getPlanVersion() : planVersion);
                            if (dt.has("estimated_minutes")) {
                                existing.setEstimatedMinutes(dt.get("estimated_minutes").asInt());
                            }
                            planTaskMapper.updateById(existing);
                        } else {
                            PlanTask newTask = new PlanTask();
                            newTask.setPhaseId(phaseId);
                            newTask.setPlanId(planId);
                            newTask.setPlanVersion(planVersion);
                            newTask.setTitle(title);
                            newTask.setTaskCategory("daily_recurring");
                            newTask.setPriority("P1");
                            newTask.setEstimatedMinutes(dt.has("estimated_minutes") ? dt.get("estimated_minutes").asInt() : null);
                            newTask.setCompleted(false);
                            planTaskMapper.insert(newTask);
                            hasFilled = true;
                        }
                        dailyCount++;
                    }
                }

                // 3. 处理 milestones → 标记或新增
                JsonNode milestonesNode = classifiedPhase.get("milestones");
                if (milestonesNode != null && milestonesNode.isArray()) {
                    for (JsonNode ms : milestonesNode) {
                        String title = ms.get("title").asText();

                        PlanTask existing = existingTasks.stream()
                                .filter(t -> t.getTitle().contains(title) || title.contains(t.getTitle()))
                                .findFirst().orElse(null);

                        if (existing != null) {
                            existing.setTaskCategory("milestone");
                            existing.setPlanVersion(existing.getPlanVersion() != null ? existing.getPlanVersion() : planVersion);
                            if (ms.has("date")) {
                                existing.setMilestoneDate(LocalDate.parse(ms.get("date").asText()));
                            }
                            planTaskMapper.updateById(existing);
                        } else {
                            PlanTask newTask = new PlanTask();
                            newTask.setPhaseId(phaseId);
                            newTask.setPlanId(planId);
                            newTask.setPlanVersion(planVersion);
                            newTask.setTitle(title);
                            newTask.setTaskCategory("milestone");
                            if (ms.has("date")) {
                                newTask.setMilestoneDate(LocalDate.parse(ms.get("date").asText()));
                            }
                            newTask.setPriority("P0");
                            newTask.setCompleted(false);
                            planTaskMapper.insert(newTask);
                            hasFilled = true;
                        }
                        milestoneCount++;
                    }
                }

                // v2.3: 处理 weekly_tasks → 标记或新增
                JsonNode weeklyTasksNode = classifiedPhase.get("weekly_tasks");
                if (weeklyTasksNode != null && weeklyTasksNode.isArray()) {
                    for (JsonNode wt : weeklyTasksNode) {
                        String title = wt.get("title").asText();

                        PlanTask existing = existingTasks.stream()
                                .filter(t -> t.getTitle().equals(title) || t.getTitle().contains(title))
                                .findFirst().orElse(null);

                        if (existing != null) {
                            existing.setTaskCategory("weekly");
                            existing.setPlanVersion(existing.getPlanVersion() != null ? existing.getPlanVersion() : planVersion);
                            if (wt.has("schedule") && !wt.get("schedule").isNull()) {
                                existing.setWeeklySchedule(wt.get("schedule").asText());
                            }
                            if (wt.has("estimated_minutes")) {
                                existing.setEstimatedMinutes(wt.get("estimated_minutes").asInt());
                            }
                            planTaskMapper.updateById(existing);
                        } else {
                            PlanTask newTask = new PlanTask();
                            newTask.setPhaseId(phaseId);
                            newTask.setPlanId(planId);
                            newTask.setPlanVersion(planVersion);
                            newTask.setTitle(title);
                            newTask.setTaskCategory("weekly");
                            newTask.setPriority("P1");
                            if (wt.has("schedule") && !wt.get("schedule").isNull()) {
                                newTask.setWeeklySchedule(wt.get("schedule").asText());
                            }
                            newTask.setEstimatedMinutes(wt.has("estimated_minutes") ? wt.get("estimated_minutes").asInt() : null);
                            newTask.setCompleted(false);
                            planTaskMapper.insert(newTask);
                            hasFilled = true;
                        }
                        weeklyCount++;
                    }
                }
            }

            // 对于未被分类的现有任务（如 AI 生成的 tasks 中未被匹配到的），统一标 daily_recurring
            List<PlanTask> allTasks = planTaskMapper.findByPlanId(planId);
            for (PlanTask t : allTasks) {
                if (t.getTaskCategory() == null) {
                    t.setTaskCategory("daily_recurring");
                    t.setPlanVersion(t.getPlanVersion() != null ? t.getPlanVersion() : planVersion);
                    planTaskMapper.updateById(t);
                    dailyCount++;
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("classified", true);
            result.put("has_filled", hasFilled);
            result.put("summary", Map.of(
                    "phase_goals", goalCount,
                    "daily_recurring", dailyCount,
                    "weekly", weeklyCount,
                    "milestones", milestoneCount
            ));
            return result;

        } catch (Exception e) {
            log.error("AI 分类/补齐规划失败 planId={}", planId, e);
            // 分类失败不阻断，现有的任务保留原样
            return Map.of("classified", false, "message", "分类失败: " + e.getMessage());
        }
    }

    // ============================================================
    // 用户画像同步：确保 profile 与最新 plan 一致
    // ============================================================

    /**
     * 同步用户画像与规划：首次创建 profile，已有则更新 goal/currentPhase。
     * <p>防止自笔记先创建 profile 后，plan 确认时 profile 目标未更新导致不一致。</p>
     */
    private void syncProfileWithPlan(String userId, Plan plan) {
        UserProfile existing = userProfileMapper.findByUserId(userId);
        if (existing == null) {
            // 首次：从对话历史生成完整画像
            memoryService.generateProfileFromConversation(userId, plan);
        } else {
            // 已有画像：同步 goal 和 currentPhase，保持与规划一致
            existing.setGoal(plan.getGoal());

            // 取当前活跃阶段的 daily_hours 同步到画像；若无活跃阶段则用规划的全局默认值
            java.math.BigDecimal phaseDailyHours = null;
            String phaseName = null;
            try {
                List<PlanPhase> phases = planPhaseMapper.findByPlanId(plan.getPlanId());
                if (!phases.isEmpty()) {
                    // 找当前活跃阶段
                    LocalDate today = userDateService.getToday(userId);
                    for (PlanPhase p : phases) {
                        if (p.getStartDate() != null && p.getEndDate() != null
                                && !today.isBefore(p.getStartDate()) && !today.isAfter(p.getEndDate())) {
                            if (p.getDailyHours() != null) {
                                phaseDailyHours = p.getDailyHours();
                            }
                            phaseName = p.getName();
                            break;
                        }
                    }
                    // 没找到活跃阶段则取第一个阶段
                    if (phaseName == null) {
                        phaseName = phases.get(0).getName();
                        if (phases.get(0).getDailyHours() != null) {
                            phaseDailyHours = phases.get(0).getDailyHours();
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("同步画像阶段信息失败: {}", e.getMessage());
            }

            java.math.BigDecimal effectiveHours = phaseDailyHours != null ? phaseDailyHours : plan.getDailyHours();
            if (effectiveHours != null) {
                if (existing.getDailyCapacity() != null
                        && existing.getDailyCapacity().compareTo(effectiveHours) != 0) {
                    String note = "\n\n【系统记录】每日学习时长已更新: "
                            + existing.getDailyCapacity() + "h → " + effectiveHours
                            + "h（" + userDateService.getToday(userId) + "）";
                    String oldSummary = existing.getSummary();
                    existing.setSummary(oldSummary != null ? oldSummary + note : note);
                }
                existing.setDailyCapacity(effectiveHours);
            }

            if (phaseName != null) {
                existing.setCurrentPhase(phaseName);
            }

            // 从 plan 数据推导 strategy_notes 和 risk_factors
            try {
                List<PlanPhase> phases = planPhaseMapper.findByPlanId(plan.getPlanId());
                if (!phases.isEmpty()) {
                    StringBuilder strategySb = new StringBuilder();
                    StringBuilder riskSb = new StringBuilder();
                    for (PlanPhase p : phases) {
                        if (p.getDescription() != null && !p.getDescription().isBlank()) {
                            strategySb.append("【").append(p.getName()).append("】").append(p.getDescription()).append("\n");
                        }
                        // 检查 milestones 的日期密集度推断风险
                        List<PlanTask> tasks = planTaskMapper.findByPhaseId(p.getPhaseId());
                        long milestoneCount = tasks.stream().filter(t -> "milestone".equals(t.getTaskCategory())).count();
                        int weeks = p.getWeekEnd() - p.getWeekStart() + 1;
                        if (milestoneCount > 0 && weeks > 0 && (double) milestoneCount / weeks > 1.5) {
                            riskSb.append("【").append(p.getName()).append("】关键节点密集（")
                                  .append(milestoneCount).append("个节点/").append(weeks).append("周），需注意时间管理。\n");
                        }
                    }
                    if (!strategySb.isEmpty()) {
                        existing.setStrategyNotes(strategySb.toString().trim());
                    }
                    if (!riskSb.isEmpty()) {
                        existing.setRiskFactors(riskSb.toString().trim());
                    }
                }
            } catch (Exception e) {
                log.warn("推导规划策略/风险失败: {}", e.getMessage());
            }

            existing.setLastUpdated(LocalDateTime.now());
            userProfileMapper.updateById(existing);
            log.info("用户 {} 画像已同步规划: goal={}, phase={}, daily_hours={}",
                    userId, plan.getGoal(), existing.getCurrentPhase(), effectiveHours);
        }
    }

    // ============================================================
    // v2.2+ 字段统一：旧 type → 新 task_category 转换
    // ============================================================

    /**
     * 将旧版 type 值转换为新版 task_category 值。
     * <p>旧版 type 取值: daily / weekly / milestone / goal
     * <br>新版 task_category 取值: daily_recurring / weekly / milestone / phase_goal</p>
     *
     * @param legacyType 旧版 type 值
     * @return 对应的新版 task_category 值，未知值返回 "daily_recurring"
     */
    private String incrementPlanVersion(String version) {
        String current = version == null || version.isBlank() ? "v1.0" : version.trim();
        try {
            String normalized = current.startsWith("v") ? current.substring(1) : current;
            String[] parts = normalized.split("\\.");
            int major = parts.length > 0 ? Integer.parseInt(parts[0]) : 1;
            int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            return "v" + major + "." + (minor + 1);
        } catch (Exception e) {
            return "v1.1";
        }
    }

    private Object mapValue(Map<String, Object> map, String... keys) {
        if (map == null) {
            return null;
        }
        for (String key : keys) {
            if (map.containsKey(key)) {
                return map.get(key);
            }
        }
        return null;
    }

    private String mapString(Map<String, Object> map, String defaultValue, String... keys) {
        Object value = mapValue(map, keys);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? defaultValue : text;
    }

    private Integer mapInteger(Map<String, Object> map, String... keys) {
        Object value = mapValue(map, keys);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (Exception e) {
            return null;
        }
    }

    private int mapInt(Map<String, Object> map, int defaultValue, String... keys) {
        Integer value = mapInteger(map, keys);
        return value != null ? value : defaultValue;
    }

    private Double mapDouble(Map<String, Object> map, String... keys) {
        Object value = mapValue(map, keys);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(value).trim());
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> mapList(Map<String, Object> map, String... keys) {
        Object value = mapValue(map, keys);
        if (!(value instanceof List<?> rawList)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : rawList) {
            if (item instanceof Map<?, ?> rawMap) {
                result.add((Map<String, Object>) rawMap);
            }
        }
        return result;
    }

    private String convertLegacyType(String legacyType) {
        if (legacyType == null) return "daily_recurring";
        return switch (legacyType) {
            case "daily" -> "daily_recurring";
            case "goal" -> "phase_goal";
            case "milestone" -> "milestone";
            case "weekly" -> "weekly";
            default -> legacyType; // 已经是新版值或未知值，原样返回
        };
    }
}
