package com.aethel.service;

import com.aethel.dto.response.ApiResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 待办事项业务逻辑
 *
 * <p>提供待办的完整 CRUD 操作：</p>
 * <ul>
 *   <li>创建：支持优先级、阶段、来源、截止日期</li>
 *   <li>列表：支持按状态/来源/日期筛选</li>
 *   <li>完成：标记 completed 并记录完成时间</li>
 *   <li>删除：物理删除</li>
 *   <li>每日汇总：供日历模块使用</li>
 * </ul>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Service
@RequiredArgsConstructor
public class TodoService {

    private final TodoMapper todoMapper;
    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final TaskChangeLogService taskChangeLogService;

    /**
     * 创建待办事项。
     */
    @Transactional
    public ApiResponse<?> createTodo(String title, String priority, String stage,
                                      String source, String planTaskId, LocalDate dueDate,
                                      Integer estimatedMinutes) {
        String userId = getCurrentUserId();

        Todo todo = new Todo();
        todo.setUserId(userId);
        todo.setTitle(title);
        todo.setPriority(priority != null ? priority : "P1");
        todo.setStage(stage);
        todo.setSource(source != null ? source : "manual");
        todo.setPlanTaskId(planTaskId);
        todo.setStatus("pending");
        todo.setDueDate(dueDate);
        todo.setEstimatedMinutes(estimatedMinutes != null ? estimatedMinutes : 0);
        todo.setCreatedAt(LocalDateTime.now());

        todoMapper.insert(todo);

        // 记录操作日志
        String src = "manual".equals(source) ? "todo" : "calendar";
        taskChangeLogService.record("todo", todo.getTodoId(), "create", null,
                "新增待办: " + title + (dueDate != null ? " (日期:" + dueDate + ")" : ""), src);

        return ApiResponse.success("创建成功", toMap(todo));
    }

    /**
     * 获取待办列表。
     *
     * @param status 状态过滤
     * @param source 来源过滤
     * @param date   日期过滤
     * @return ApiResponse，包含列表和汇总
     */
    public ApiResponse<?> listTodos(String status, String source, String date) {
        String userId = getCurrentUserId();

        LocalDate filterDate = date != null && !date.isEmpty() ? LocalDate.parse(date) : null;
        List<Todo> todos = todoMapper.findByFilters(userId, status, source, filterDate);

        // v2.2: 合入 daily_recurring 任务（查询时合成）
        List<Map<String, Object>> mergedItems = new ArrayList<>(todos.stream().map(this::toMap).toList());

        if (filterDate != null) {
            // 查出活跃规划中的 daily_recurring 任务
            List<Plan> activePlans = planMapper.findByUserIdAndStatus(userId, "active");
            for (Plan plan : activePlans) {
                List<PlanPhase> phases = planPhaseMapper.findActivePhasesByDate(plan.getPlanId(), filterDate);
                for (PlanPhase phase : phases) {
                    List<PlanTask> dailyTasks = planTaskMapper
                            .findByPhaseIdAndCategory(phase.getPhaseId(), "daily_recurring");
                    for (PlanTask task : dailyTasks) {
                        // 检查是否已在列表中（避免重复）
                        boolean alreadyExists = mergedItems.stream()
                                .anyMatch(m -> task.getTitle().equals(m.get("title")));
                        if (!alreadyExists) {
                            // 检查该日是否已完成
                            int done = taskCompletionMapper.countCompletedByUserAndTaskAndDate(
                                    userId, task.getTaskId(), filterDate);
                            // Fix 3: 检查是否被忽略（有记录但 completed=false 也是忽略）
                            int ignored = taskCompletionMapper.countAnyByUserAndTaskAndDate(
                                    userId, task.getTaskId(), filterDate);
                            if (ignored > 0 && done == 0) {
                                // 被忽略且未完成 → 跳过
                                continue;
                            }
                            Map<String, Object> item = new LinkedHashMap<>();
                            item.put("todo_id", "daily_" + task.getTaskId());
                            item.put("plan_task_id", task.getTaskId());
                            item.put("title", task.getTitle());
                            item.put("estimated_minutes", task.getEstimatedMinutes());
                            item.put("priority", task.getPriority() != null ? task.getPriority() : "P1");
                            item.put("stage", phase.getName());
                            item.put("source", "daily_recurring");
                            item.put("status", done > 0 ? "completed" : "pending");
                            item.put("due_date", filterDate.toString());
                            mergedItems.add(item);
                        }
                    }
                }
            }
        }

        // 汇总（含时间加权完成率）
        long total = mergedItems.size();
        long completed = mergedItems.stream()
                .filter(m -> "completed".equals(m.get("status"))).count();

        // 时间加权：sum(权重) / sum(所有任务预计时长)
        // 权重规则：番茄钟在勾选完成之前→用实际，之后→用预计
        long totalEstimated = mergedItems.stream()
                .mapToLong(m -> ((Number) m.getOrDefault("estimated_minutes", 0)).longValue())
                .sum();
        long completedEstimated = 0;
        for (var m : mergedItems) {
            if (!"completed".equals(m.get("status"))) continue;
            long est = ((Number) m.getOrDefault("estimated_minutes", 0)).longValue();
            String itemSource = (String) m.get("source");
            String taskId = null;
            java.time.LocalDateTime completedAt = null;
            if ("daily_recurring".equals(itemSource)) {
                taskId = (String) m.get("plan_task_id");
                if (taskId != null) {
                    var tc = taskCompletionMapper.findByUserAndTaskAndDate(getCurrentUserId(), taskId, filterDate);
                    if (tc != null) completedAt = tc.getCompletedAt();
                }
            } else {
                String todoId = (String) m.get("todo_id");
                if (todoId != null && !todoId.startsWith("daily_")) {
                    var todo = todoMapper.selectById(todoId);
                    if (todo != null) completedAt = todo.getCompletedAt();
                    taskId = todo != null ? (todo.getTodoId() != null ? todo.getTodoId() : todo.getPlanTaskId()) : null;
                }
            }
            if (taskId != null && completedAt != null) {
                java.time.LocalDateTime firstPomo = pomodoroRecordMapper.findFirstPomodoroByTaskAndDate(getCurrentUserId(), taskId, filterDate);
                if (firstPomo != null && firstPomo.isBefore(completedAt)) {
                    long actualMin = pomodoroRecordMapper.sumDurationByTaskAndDate(getCurrentUserId(), taskId, filterDate) / 60;
                    completedEstimated += Math.min(actualMin, est);
                } else {
                    completedEstimated += est;
                }
            } else {
                completedEstimated += est;
            }
        }

        long fromPlanning = mergedItems.stream()
                .filter(m -> "planning".equals(m.get("source"))).count();
        long fromManual = mergedItems.stream()
                .filter(m -> "manual".equals(m.get("source"))).count();
        long fromDaily = mergedItems.stream()
                .filter(m -> "daily_recurring".equals(m.get("source"))).count();

        Map<String, Object> summary = new HashMap<>();
        summary.put("total", total);
        summary.put("completed", completed);
        summary.put("total_estimated", totalEstimated);
        summary.put("completed_estimated", completedEstimated);
        summary.put("from_planning", fromPlanning);
        summary.put("from_manual", fromManual);
        summary.put("from_daily_recurring", fromDaily);

        Map<String, Object> data = new HashMap<>();
        data.put("todos", mergedItems);
        data.put("summary", summary);

        return ApiResponse.success(data);
    }

    /**
     * 标记待办为已完成。
     *
     * @param todoId 待办 ID
     * @return ApiResponse
     */
    @Transactional
    public ApiResponse<?> completeTodo(String todoId) {
        // v2.2: 支持合成 daily_recurring 任务的完成标记/取消
        if (todoId != null && todoId.startsWith("daily_")) {
            String planTaskId = todoId.substring("daily_".length());
            String userId = getCurrentUserId();
            LocalDate today = LocalDate.now();
            int count = taskCompletionMapper.countCompletedByUserAndTaskAndDate(userId, planTaskId, today);
            if (count > 0) {
                taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, today);
                taskChangeLogService.record("task", planTaskId, "complete", null,
                        "取消每日任务完成: " + planTaskId, "todo");
                return ApiResponse.success(Map.of("undo", true));
            } else {
                // 先清理同天的忽略记录（completed=false），避免唯一约束冲突
                taskCompletionMapper.deleteIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
                TaskCompletion tc = new TaskCompletion();
                tc.setUserId(userId);
                tc.setPlanTaskId(planTaskId);
                tc.setCompletionDate(today);
                tc.setCompleted(true);
                tc.setCompletedAt(LocalDateTime.now());
                taskCompletionMapper.insert(tc);
                taskChangeLogService.record("task", planTaskId, "complete", null,
                        "完成每日任务: " + planTaskId, "todo");
                return ApiResponse.success(Map.of("completed", true));
            }
        }

        Todo todo = getOwnedTodo(todoId);
        if (todo == null) {
            return ApiResponse.error("待办事项不存在");
        }
        boolean nowCompleted;
        if ("completed".equals(todo.getStatus())) {
            todo.setStatus("pending");
            todo.setCompletedAt(null);
            nowCompleted = false;
        } else {
            todo.setStatus("completed");
            todo.setCompletedAt(LocalDateTime.now());
            nowCompleted = true;
        }
        todoMapper.updateById(todo);

        taskChangeLogService.record("todo", todoId, nowCompleted ? "complete" : "update",
                List.of(Map.of("field", "status", "old", nowCompleted ? "pending" : "completed", "new", nowCompleted ? "completed" : "pending")),
                (nowCompleted ? "完成" : "取消完成") + "待办: " + todo.getTitle(), "todo");

        // Bug 4: 同步到关联的 plan_task（里程碑/阶段目标勾选联动）

        // Bug 4: 同步到关联的 plan_task（里程碑/阶段目标勾选联动）
        if (todo.getPlanTaskId() != null) {
            PlanTask planTask = planTaskMapper.selectById(todo.getPlanTaskId());
            if (planTask != null && ("milestone".equals(planTask.getTaskCategory())
                    || "phase_goal".equals(planTask.getTaskCategory()))) {
                planTask.setCompleted(nowCompleted);
                planTaskMapper.updateById(planTask);
            }
        }

        return ApiResponse.success(toMap(todo));
    }

    /**
     * 更新待办事项（Fix 4: 日历增删改用）。
     *
     * @param todoId  待办 ID
     * @param title   新标题（null 表示不修改）
     * @param dueDate 新截止日期（null 表示不修改）
     * @return ApiResponse
     */
    @Transactional
    public ApiResponse<?> updateTodo(String todoId, String title, LocalDate dueDate, Integer estimatedMinutes) {
        Todo todo = getOwnedTodo(todoId);
        if (todo == null) {
            return ApiResponse.error("待办事项不存在");
        }
        if (title != null && !title.isBlank()) {
            todo.setTitle(title);
        }
        if (dueDate != null) {
            todo.setDueDate(dueDate);
        }
        if (estimatedMinutes != null) {
            todo.setEstimatedMinutes(estimatedMinutes);
        }
        todoMapper.updateById(todo);
        return ApiResponse.success("更新成功", toMap(todo));
    }

    /**
     * 删除待办事项。
     *
     * @param todoId 待办 ID
     * @return ApiResponse
     */
    @Transactional
    public ApiResponse<?> deleteTodo(String todoId) {
        // Fix 3: daily_recurring 合成 ID "daily_{planTaskId}" → 写入忽略标记
        if (todoId != null && todoId.startsWith("daily_")) {
            String planTaskId = todoId.substring("daily_".length());
            String userId = getCurrentUserId();
            LocalDate today = LocalDate.now();
            // 获取任务标题（查 plan_tasks）
            String taskTitle = planTaskId;
            try {
                PlanTask pt = planTaskMapper.selectById(planTaskId);
                if (pt != null && pt.getTitle() != null) taskTitle = pt.getTitle();
            } catch (Exception ignored) {}
            int ignoredCount = taskCompletionMapper.countIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
            if (ignoredCount > 0) {
                taskCompletionMapper.deleteIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
                taskChangeLogService.record("task", planTaskId, "ignore", null,
                        "取消忽略每日任务: " + taskTitle, "todo");
                return ApiResponse.success("已取消忽略", null);
            } else {
                TaskCompletion ignore = new TaskCompletion();
                ignore.setUserId(userId);
                ignore.setPlanTaskId(planTaskId);
                ignore.setCompletionDate(today);
                ignore.setCompleted(false);
                ignore.setCompletedAt(LocalDateTime.now());
                taskCompletionMapper.insert(ignore);
                taskChangeLogService.record("task", planTaskId, "ignore", null,
                        "忽略每日任务: " + taskTitle, "todo");
                return ApiResponse.success("已忽略", null);
            }
        }

        Todo todo = getOwnedTodo(todoId);
        if (todo == null) {
            return ApiResponse.error("待办事项不存在");
        }
        todoMapper.deleteById(todoId);
        taskChangeLogService.record("todo", todoId, "delete", null,
                "删除待办: " + todo.getTitle(), "todo");
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 获取每日任务完成汇总。
     *
     * @param startDateStr 开始日期
     * @param endDateStr   结束日期
     * @return ApiResponse，包含每日汇总数组
     */
    public ApiResponse<?> getDailySummary(String startDateStr, String endDateStr) {
        String userId = getCurrentUserId();

        LocalDate startDate = startDateStr != null ? LocalDate.parse(startDateStr) : LocalDate.now().minusDays(7);
        LocalDate endDate = endDateStr != null ? LocalDate.parse(endDateStr) : LocalDate.now();

        List<TodoMapper.DailyTodoSummary> summaries = todoMapper.getDailySummary(userId, startDate, endDate);

        List<Map<String, Object>> daily = summaries.stream().map(s -> {
            Map<String, Object> item = new HashMap<>();
            item.put("date", s.getD().toString());
            item.put("total", s.getTotal());
            item.put("completed", s.getCompleted());
            return item;
        }).toList();

        return ApiResponse.success(Map.of("daily", daily));
    }

    // ========== 辅助方法 ==========

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private Todo getOwnedTodo(String todoId) {
        Todo todo = todoMapper.selectById(todoId);
        if (todo == null) return null;
        if (!todo.getUserId().equals(getCurrentUserId())) return null;
        return todo;
    }

    private Map<String, Object> toMap(Todo todo) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("todo_id", todo.getTodoId());
        m.put("title", todo.getTitle());
        m.put("priority", todo.getPriority());
        m.put("stage", todo.getStage());
        m.put("source", todo.getSource());
        m.put("status", todo.getStatus());
        m.put("due_date", todo.getDueDate() != null ? todo.getDueDate().toString() : null);
        m.put("estimated_minutes", todo.getEstimatedMinutes() != null ? todo.getEstimatedMinutes() : 0);
        m.put("created_at", todo.getCreatedAt());
        m.put("completed_at", todo.getCompletedAt());
        return m;
    }
}