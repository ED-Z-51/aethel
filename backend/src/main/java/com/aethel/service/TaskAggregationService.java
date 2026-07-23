/*
 * ============================================================================
 * TaskAggregationService.java — 任务聚合服务（工具联动的核心）
 * ============================================================================
 *
 * 【功能定位】
 * 这是"规划→工具联动"的技术核心。它负责把来自不同来源的任务合并成
 * 一份统一的每日任务列表，供日历/Todo/仪表盘/报告/System Prompt 共同使用。
 *
 * 【答辩重点——需求层面】
 * 一个核心设计问题：规划确认后，要不要提前创建 Todo 记录？
 * 答案：不提前创建，查询时合成。
 *
 * 原因：
 *   - 如果提前创建，用户调整规划后旧的 Todo 会变成"孤儿"
 *   - 规划可能有 27 周 × 每天 5 个任务 = 945 条 Todo 记录，太冗余
 *   - 每次查询时实时聚合，数据永远最新
 *
 * 【任务来源（三类）】
 *   ① 手动 Todo（todos 表）
 *     - 用户自己创建的，有 due_date
 *     - 来源标记：manual
 *
 *   ② 规划每日任务（plan_tasks + task_category='daily_recurring'）
 *     - AI 生成规划时产生的
 *     - 不在 todos 表里，查询时从 plan_tasks 读取再按日期合成
 *     - 来源标记：daily_recurring
 *
 *   ③ 周任务（plan_tasks + task_category='weekly'）
 *     - 按 weekly_schedule（monday/tuesday/weekday/weekend）匹配当天
 *     - 来源标记：weekly
 *
 * 【完成状态判定】
 *   - 手动 Todo：查 todos 表的 status 字段
 *   - 规划任务：查 task_completions 表（按日期 + 任务 ID）
 *     → completed=true 已完成
 *     → completed=false 已忽略（不显示）
 *     → 无记录 未完成
 *
 * 【谁调用这个 Service】
 *   CalendarService.getCalendarPhases()     → 日历展示
 *   TodoService.listTodos()                  → Todo 列表（含进度条）
 *   DashboardService.getDailyCompletions()   → 效率日历
 *   ReportsService.getDailyReport()          → 日报统计
 *   MemoryService.buildFullPrompt()          → System Prompt 快照
 *
 * 【数据结构——核心方法返回】
 * getDailySnapshot() 返回 DailyTaskSnapshot:
 *   {
 *     date,                          ← 日期
 *     items: [TaskItem],             ← 当天所有任务
 *     total, completed,              ← 总数/已完成
 *     manual, dailyRecurring, weekly ← 各来源计数
 *     completionRate                 ← 完成率
 *     weightedTotal, weightedDone    ← 时间加权（按预计分钟数）
 *   }
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.entity.Todo;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;

@Slf4j
@Service
@RequiredArgsConstructor
public class TaskAggregationService {

    private final TodoMapper todoMapper;
    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;

    public DailyTaskSnapshot getDailySnapshot(String userId, LocalDate date) {
        DailyTaskSnapshot snapshot = new DailyTaskSnapshot();
        snapshot.setDate(date);
        Set<String> seenTitles = new HashSet<>();

        List<Todo> todos = safeList(todoMapper.findByFilters(userId, null, null, date));
        for (Todo todo : todos) {
            TaskItem item = fromTodo(todo, date);
            snapshot.getItems().add(item);
            snapshot.setManual(snapshot.getManual() + 1);
            if (item.isCompleted()) {
                snapshot.setCompleted(snapshot.getCompleted() + 1);
            }
            snapshot.setTotal(snapshot.getTotal() + 1);
            addWeight(snapshot, item, userId, date);
            if (item.getTitle() != null && !item.getTitle().isBlank()) {
                seenTitles.add(item.getTitle());
            }
        }

        Map<String, TaskCompletion> completionsByTask = new HashMap<>();
        for (TaskCompletion completion : safeList(taskCompletionMapper.findByUserIdAndDate(userId, date))) {
            completionsByTask.put(completion.getPlanTaskId(), completion);
        }

        List<Plan> activePlans = safeList(planMapper.findByUserIdAndStatus(userId, "active"));
        for (Plan plan : activePlans) {
            List<PlanPhase> phases = safeList(planPhaseMapper.findActivePhasesByDate(plan.getPlanId(), date));
            for (PlanPhase phase : phases) {
                List<PlanTask> tasks = safeList(planTaskMapper.findByPhaseId(phase.getPhaseId()));
                // 次日生效： effective_end_date（NULL 或 >= 查询日期）+ effective_start_date（NULL 或 <= 查询日期）
                tasks = tasks.stream()
                        .filter(t -> t.getEffectiveEndDate() == null || !t.getEffectiveEndDate().isBefore(date))
                        .filter(t -> t.getEffectiveStartDate() == null || !t.getEffectiveStartDate().isAfter(date))
                        .toList();
                for (PlanTask task : tasks) {
                    String category = normalizeCategory(task);
                    if (!"daily_recurring".equals(category) && !"weekly".equals(category)) {
                        continue;
                    }
                    // v2.4: 使用新的重复周期匹配逻辑（支持 daily/weekly/interval/odd_day/even_day/weekday/weekend/monthly/custom）
                    if (!matchesRepeatSchedule(date, task)) {
                        continue;
                    }
                    String title = task.getTitle() != null ? task.getTitle() : "";
                    if (!title.isBlank() && seenTitles.contains(title)) {
                        continue;
                    }

                    TaskCompletion completion = completionsByTask.get(task.getTaskId());
                    TaskItem item = fromPlanTask(plan, phase, task, category, completion, date);
                    if (item.isIgnored()) {
                        snapshot.getIgnoredItems().add(item);
                        continue;
                    }

                    snapshot.getItems().add(item);
                    if ("weekly".equals(category)) {
                        snapshot.setWeekly(snapshot.getWeekly() + 1);
                    } else {
                        snapshot.setDailyRecurring(snapshot.getDailyRecurring() + 1);
                    }
                    if (item.isCompleted()) {
                        snapshot.setCompleted(snapshot.getCompleted() + 1);
                    }
                    snapshot.setTotal(snapshot.getTotal() + 1);
                    addWeight(snapshot, item, userId, date);
                    if (!title.isBlank()) {
                        seenTitles.add(title);
                    }
                }
            }
        }

        snapshot.recalculateRate();
        return snapshot;
    }

    public List<DailyTaskSnapshot> getDailySnapshots(String userId, LocalDate start, LocalDate end) {
        List<DailyTaskSnapshot> result = new ArrayList<>();
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            result.add(getDailySnapshot(userId, date));
        }
        return result;
    }

    public Map<String, Object> summarizeItems(String userId, LocalDate date, List<TaskItem> items) {
        DailyTaskSnapshot snapshot = new DailyTaskSnapshot();
        snapshot.setDate(date);
        for (TaskItem item : safeList(items)) {
            snapshot.getItems().add(item);
            snapshot.setTotal(snapshot.getTotal() + 1);
            if (item.isCompleted()) {
                snapshot.setCompleted(snapshot.getCompleted() + 1);
            }
            if ("manual".equals(item.getSource())) {
                snapshot.setManual(snapshot.getManual() + 1);
            } else if ("weekly".equals(item.getSource())) {
                snapshot.setWeekly(snapshot.getWeekly() + 1);
            } else if ("daily_recurring".equals(item.getSource())) {
                snapshot.setDailyRecurring(snapshot.getDailyRecurring() + 1);
            }
            addWeight(snapshot, item, userId, date);
        }
        snapshot.recalculateRate();
        return snapshot.toSummaryMap();
    }

    private TaskItem fromTodo(Todo todo, LocalDate date) {
        TaskItem item = new TaskItem();
        item.setId(todo.getTodoId());
        item.setTodoId(todo.getTodoId());
        item.setPlanTaskId(todo.getPlanTaskId());
        item.setTaskId(todo.getTodoId() != null ? todo.getTodoId() : todo.getPlanTaskId());
        item.setTitle(todo.getTitle());
        item.setPriority(todo.getPriority());
        item.setSource(todo.getSource() != null ? todo.getSource() : "manual");
        item.setSourceLabel("manual".equals(item.getSource()) ? "手动Todo" : item.getSource());
        item.setCompleted("completed".equals(todo.getStatus()));
        item.setDueDate(todo.getDueDate() != null ? todo.getDueDate() : date);
        item.setCompletedAt(todo.getCompletedAt());
        item.setEstimatedMinutes(todo.getEstimatedMinutes() != null ? todo.getEstimatedMinutes() : 0);
        item.setPhaseName(todo.getStage());
        return item;
    }

    private TaskItem fromPlanTask(Plan plan, PlanPhase phase, PlanTask task, String category,
                                  TaskCompletion completion, LocalDate date) {
        TaskItem item = new TaskItem();
        item.setId("daily_" + task.getTaskId());
        item.setPlanTaskId(task.getTaskId());
        item.setTaskId(task.getTaskId());
        item.setPlanId(plan.getPlanId());
        item.setPlanVersion(task.getPlanVersion() != null ? task.getPlanVersion() : plan.getVersion());
        item.setTitle(task.getTitle());
        item.setPriority(task.getPriority() != null ? task.getPriority() : "P1");
        item.setSource(category);
        item.setSourceLabel("weekly".equals(category) ? "周任务" : "每日规划");
        item.setTaskCategory(category);
        item.setCompleted(completion != null && Boolean.TRUE.equals(completion.getCompleted()));
        item.setIgnored(completion != null && Boolean.FALSE.equals(completion.getCompleted()));
        item.setDueDate(date);
        item.setCompletedAt(completion != null ? completion.getCompletedAt() : null);
        item.setEstimatedMinutes(task.getEstimatedMinutes() != null ? task.getEstimatedMinutes() : 0);
        item.setPhaseName(phase.getName());
        // v2.4: 重复周期
        item.setRepeatType(task.getRepeatType());
        item.setRepeatConfig(task.getRepeatConfig());
        return item;
    }

    private void addWeight(DailyTaskSnapshot snapshot, TaskItem item, String userId, LocalDate date) {
        long estimated = item.getEstimatedMinutes() != null ? item.getEstimatedMinutes() : 0;
        snapshot.setTotalEstimated(snapshot.getTotalEstimated() + estimated);
        if (!item.isCompleted()) {
            return;
        }
        long completedWeight = estimated;
        if (item.getTaskId() != null && item.getCompletedAt() != null) {
            LocalDateTime firstPomodoro = pomodoroRecordMapper.findFirstPomodoroByTaskAndDate(
                    userId, item.getTaskId(), date);
            if (firstPomodoro != null && firstPomodoro.isBefore(item.getCompletedAt())) {
                long actualMinutes = pomodoroRecordMapper.sumDurationByTaskAndDate(
                        userId, item.getTaskId(), date) / 60;
                completedWeight = Math.min(actualMinutes, estimated);
            }
        }
        snapshot.setCompletedEstimated(snapshot.getCompletedEstimated() + completedWeight);
    }

    private String normalizeCategory(PlanTask task) {
        String category = task.getTaskCategory() != null ? task.getTaskCategory() : task.getType();
        if ("daily".equals(category)) {
            return "daily_recurring";
        }
        return category;
    }

    /**
     * 判断指定日期是否匹配任务的重复周期（v2.4 扩展）。
     * <p>
     * 支持以下重复周期类型：
     * <ul>
     *   <li>{@code daily} — 每天执行</li>
     *   <li>{@code weekly} — 每周特定日期（由 weeklySchedule 或 repeatConfig 指定）</li>
     *   <li>{@code interval} — 每 N 天执行一次（由 repeatConfig 指定间隔天数）</li>
     *   <li>{@code odd_day} — 单日执行（日期为奇数）</li>
     *   <li>{@code even_day} — 双日执行（日期为偶数）</li>
     *   <li>{@code weekday} — 工作日（周一至周五）</li>
     *   <li>{@code weekend} — 周末（周六、周日）</li>
     *   <li>{@code monthly} — 每月特定日期执行（由 repeatConfig 指定日期）</li>
     *   <li>{@code custom} — 自定义周期（由 repeatConfig 指定 JSON 配置）</li>
     * </ul>
     * </p>
     *
     * @param date 查询日期
     * @param task 任务实体（含 repeatType、repeatConfig、weeklySchedule）
     * @return true 如果该日期应执行此任务
     */
    private boolean matchesRepeatSchedule(LocalDate date, PlanTask task) {
        String repeatType = task.getRepeatType();
        // 没有设置重复类型 → 退回到旧逻辑：如果是 daily_recurring 则每天执行，weekly 则按 weeklySchedule 匹配
        if (repeatType == null || repeatType.isBlank()) {
            String category = normalizeCategory(task);
            if ("daily_recurring".equals(category)) {
                return true; // 每日任务，每天执行
            }
            // 旧版 weekly 任务：按 weeklySchedule 匹配
            String weeklySchedule = task.getWeeklySchedule();
            return matchesWeeklyScheduleLegacy(date, weeklySchedule);
        }

        return switch (repeatType) {
            case "daily" -> true; // 每天执行
            case "weekday" -> {
                DayOfWeek dow = date.getDayOfWeek();
                yield dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
            }
            case "weekend" -> {
                DayOfWeek dow = date.getDayOfWeek();
                yield dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
            }
            case "odd_day" -> date.getDayOfMonth() % 2 == 1;
            case "even_day" -> date.getDayOfMonth() % 2 == 0;
            case "weekly" -> {
                // 优先使用 repeatConfig，回退到 weeklySchedule
                String schedule = task.getRepeatConfig();
                if (schedule == null || schedule.isBlank()) {
                    schedule = task.getWeeklySchedule();
                }
                yield matchesWeeklyScheduleLegacy(date, schedule);
            }
            case "interval" -> matchesIntervalSchedule(date, task);
            case "monthly" -> matchesMonthlySchedule(date, task);
            case "custom" -> matchesCustomSchedule(date, task);
            default -> {
                // 未知类型，按旧逻辑处理
                String category = normalizeCategory(task);
                if ("daily_recurring".equals(category)) {
                    yield true;
                }
                yield matchesWeeklyScheduleLegacy(date, task.getWeeklySchedule());
            }
        };
    }

    /**
     * 旧版 weeklySchedule 匹配逻辑（兼容已有数据）。
     */
    private boolean matchesWeeklyScheduleLegacy(LocalDate date, String weeklySchedule) {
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

    /**
     * 间隔天数匹配：每 N 天执行一次。
     * repeatConfig 格式：{"interval_days": 3, "start_date": "2026-07-01"}
     * start_date 为可选的起始日期，默认从任务创建日期或阶段开始日期算起。
     */
    private boolean matchesIntervalSchedule(LocalDate date, PlanTask task) {
        String config = task.getRepeatConfig();
        if (config == null || config.isBlank()) {
            return false;
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            JsonNode root = mapper.readTree(config);
            int intervalDays = root.has("interval_days") ? root.get("interval_days").asInt() : 1;
            if (intervalDays <= 0) intervalDays = 1;

            // 计算起始日期：优先使用配置中的 start_date，否则用任务创建时间的前一天
            LocalDate startDate;
            if (root.has("start_date") && !root.get("start_date").isNull()) {
                startDate = LocalDate.parse(root.get("start_date").asText());
            } else {
                // 默认从 today 往前推一个周期开始算
                startDate = date.minusDays(intervalDays);
            }

            // 如果 date 在 startDate 之前，不匹配
            if (date.isBefore(startDate)) {
                return false;
            }

            // 计算从 startDate 到 date 的天数差
            long daysBetween = ChronoUnit.DAYS.between(startDate, date);
            return daysBetween % intervalDays == 0;
        } catch (Exception e) {
            log.warn("解析 interval 配置失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 每月特定日期匹配。
     * repeatConfig 格式：{"month_day": 15} 或 {"month_day": -1}（月末）
     */
    private boolean matchesMonthlySchedule(LocalDate date, PlanTask task) {
        String config = task.getRepeatConfig();
        if (config == null || config.isBlank()) {
            return false;
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            JsonNode root = mapper.readTree(config);
            int monthDay = root.has("month_day") ? root.get("month_day").asInt() : 1;

            if (monthDay == -1) {
                // 月末：判断是否为当月最后一天
                return date.getDayOfMonth() == date.lengthOfMonth();
            }
            // 判断是否为当月指定日期
            // 如果指定日期 > 当月最大天数，则在当月最后一天执行
            int lastDayOfMonth = date.lengthOfMonth();
            int effectiveDay = Math.min(monthDay, lastDayOfMonth);
            return date.getDayOfMonth() == effectiveDay;
        } catch (Exception e) {
            log.warn("解析 monthly 配置失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 自定义周期匹配。
     * repeatConfig 格式：
     *   {"days": [1, 3, 5]} — 每月1号、3号、5号执行
     *   {"weekdays": ["monday", "wednesday", "friday"]} — 每周一三五执行
     */
    private boolean matchesCustomSchedule(LocalDate date, PlanTask task) {
        String config = task.getRepeatConfig();
        if (config == null || config.isBlank()) {
            return false;
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            JsonNode root = mapper.readTree(config);

            // 按日期匹配：{"days": [1, 15, 20]}
            if (root.has("days") && root.get("days").isArray()) {
                int dayOfMonth = date.getDayOfMonth();
                for (JsonNode d : root.get("days")) {
                    if (d.asInt() == dayOfMonth) {
                        return true;
                    }
                }
            }

            // 按星期几匹配：{"weekdays": ["monday", "wednesday", "friday"]}
            if (root.has("weekdays") && root.get("weekdays").isArray()) {
                String dayName = date.getDayOfWeek().name().toLowerCase();
                for (JsonNode wd : root.get("weekdays")) {
                    if (wd.asText().equalsIgnoreCase(dayName)) {
                        return true;
                    }
                }
            }

            return false;
        } catch (Exception e) {
            log.warn("解析 custom 配置失败: {}", e.getMessage());
            return false;
        }
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : List.of();
    }

    @Data
    public static class DailyTaskSnapshot {
        private LocalDate date;
        private List<TaskItem> items = new ArrayList<>();
        private List<TaskItem> ignoredItems = new ArrayList<>();
        private long total;
        private long completed;
        private long manual;
        private long dailyRecurring;
        private long weekly;
        private long totalEstimated;
        private long completedEstimated;
        private double completionRate;

        private void recalculateRate() {
            if (totalEstimated > 0) {
                completionRate = (double) completedEstimated / totalEstimated;
            } else {
                completionRate = total > 0 ? (double) completed / total : 0.0;
            }
        }

        public Map<String, Object> toSummaryMap() {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("total", total);
            summary.put("completed", completed);
            summary.put("total_estimated", totalEstimated);
            summary.put("completed_estimated", completedEstimated);
            summary.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
            summary.put("from_manual", manual);
            summary.put("from_daily_recurring", dailyRecurring);
            summary.put("from_weekly", weekly);
            summary.put("from_planning", dailyRecurring + weekly);
            return summary;
        }
    }

    @Data
    public static class TaskItem {
        private String id;
        private String todoId;
        private String planTaskId;
        private String taskId;
        private String planId;
        private String planVersion;
        private String title;
        private String priority;
        private String source;
        private String sourceLabel;
        private String taskCategory;
        private boolean completed;
        private boolean ignored;
        private LocalDate dueDate;
        private LocalDateTime completedAt;
        private Integer estimatedMinutes;
        private String phaseName;
        // v2.4: 重复周期
        private String repeatType;
        private String repeatConfig;

        public Map<String, Object> toTodoMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("todo_id", id);
            map.put("plan_task_id", planTaskId);
            map.put("title", title);
            map.put("estimated_minutes", estimatedMinutes != null ? estimatedMinutes : 0);
            map.put("priority", priority != null ? priority : "P1");
            map.put("stage", phaseName);
            map.put("source", source);
            map.put("status", completed ? "completed" : "pending");
            map.put("due_date", dueDate != null ? dueDate.toString() : null);
            map.put("completed_at", completedAt);
            map.put("repeat_type", repeatType);
            map.put("repeat_config", repeatConfig);
            return map;
        }

        public Map<String, Object> toCalendarMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", id);
            map.put("plan_task_id", planTaskId);
            map.put("title", title);
            map.put("completed", completed);
            map.put("source", source);
            map.put("phase_name", phaseName != null ? phaseName : "");
            map.put("estimated_minutes", estimatedMinutes);
            map.put("repeat_type", repeatType);
            map.put("repeat_config", repeatConfig);
            return map;
        }
    }
}
