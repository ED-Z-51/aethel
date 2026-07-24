package com.aethel.service;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.entity.Todo;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class TodoService {

    private final TodoMapper todoMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final TaskChangeLogService taskChangeLogService;
    private final TaskAggregationService taskAggregationService;
    private final UserDateService userDateService;

    @Transactional
    public ApiResponse<?> createTodo(String title, String priority, String stage,
                                      String source, String planTaskId, LocalDate dueDate,
                                      Integer estimatedMinutes, LocalDate startDate) {
        String userId = getCurrentUserId();

        // 日重置时间修正：如果 due_date 等于实际今天且当前时间在重置时间之前，
        // 则将 due_date 调整为用户的逻辑今天（即实际今天 - 1）
        LocalDate adjustedDueDate = dueDate;
        if (dueDate != null) {
            LocalTime resetTime = userDateService.getResetTime(userId);
            LocalTime now = LocalTime.now();
            LocalDate wallClockToday = LocalDate.now();
            if (now.isBefore(resetTime) && dueDate.equals(wallClockToday)) {
                adjustedDueDate = userDateService.getToday(userId);
                log.debug("调整todo due_date: {} → {} (重置时间={}, 用户={})",
                        dueDate, adjustedDueDate, resetTime, userId);
            }
        }
        // startDate 同理调整
        LocalDate adjustedStartDate = startDate;
        if (startDate != null) {
            LocalTime resetTime = userDateService.getResetTime(userId);
            LocalTime now = LocalTime.now();
            LocalDate wallClockToday = LocalDate.now();
            if (now.isBefore(resetTime) && startDate.equals(wallClockToday)) {
                adjustedStartDate = userDateService.getToday(userId);
            }
        }

        Todo todo = new Todo();
        todo.setUserId(userId);
        todo.setTitle(title);
        todo.setPriority(priority != null ? priority : "P1");
        todo.setStage(stage);
        todo.setSource(source != null ? source : "manual");
        todo.setPlanTaskId(planTaskId);
        todo.setStatus("pending");
        todo.setDueDate(adjustedDueDate);
        todo.setStartDate(adjustedStartDate);
        todo.setEstimatedMinutes(estimatedMinutes != null ? estimatedMinutes : 0);
        todo.setCreatedAt(LocalDateTime.now());
        todoMapper.insert(todo);

        String dateInfo = (startDate != null && !startDate.equals(dueDate))
                ? " (起始:" + startDate + ", 截止:" + dueDate + ")"
                : (dueDate != null ? " (日期:" + dueDate + ")" : "");
        String src = "manual".equals(source) ? "todo" : "calendar";
        taskChangeLogService.record("todo", todo.getTodoId(), "create", null,
                "新增待办: " + title + dateInfo, src);
        return ApiResponse.success("创建成功", toMap(todo));
    }

    public ApiResponse<?> listTodos(String status, String source, String date) {
        String userId = getCurrentUserId();
        LocalDate filterDate = date != null && !date.isEmpty()
                ? userDateService.toQueryDate(userId, LocalDate.parse(date)) : null;

        List<Map<String, Object>> items;
        Map<String, Object> summary;
        if (filterDate != null) {
            // 基础查询：从逻辑今天的快照获取任务
            List<TaskAggregationService.TaskItem> combined = new ArrayList<>(
                    taskAggregationService.getDailySnapshot(userId, filterDate).getItems());

            // 如果在重置时段内（逻辑今天 ≠ 实际今天），也要包含实际今天的任务
            // 因为用户创建任务时 due_date 存的是实际今天的日期
            LocalDate wallClockToday = LocalDate.now();
            if (!filterDate.equals(wallClockToday)) {
                List<TaskAggregationService.TaskItem> wallClockItems =
                        taskAggregationService.getDailySnapshot(userId, wallClockToday).getItems();
                // 去重合并
                Set<String> existingKeys = new java.util.HashSet<>();
                for (TaskAggregationService.TaskItem item : combined) {
                    existingKeys.add(item.getId());
                }
                for (TaskAggregationService.TaskItem item : wallClockItems) {
                    if (!existingKeys.contains(item.getId())) {
                        combined.add(item);
                        existingKeys.add(item.getId());
                    }
                }
            }

            List<TaskAggregationService.TaskItem> filtered = combined.stream()
                            .filter(item -> matchesStatus(item, status))
                            .filter(item -> matchesSource(item, source))
                            .toList();
            items = filtered.stream().map(TaskAggregationService.TaskItem::toTodoMap).toList();
            summary = taskAggregationService.summarizeItems(userId, filterDate, filtered);
        } else {
            items = todoMapper.findByFilters(userId, status, source, null).stream()
                    .map(this::toMap)
                    .toList();
            summary = buildSummaryFromMaps(items);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("todos", items);
        data.put("summary", summary);
        return ApiResponse.success(data);
    }

    @Transactional
    public ApiResponse<?> completeTodo(String todoId) {
        if (todoId != null && todoId.startsWith("daily_")) {
            String planTaskId = todoId.substring("daily_".length());
            String userId = getCurrentUserId();
            LocalDate today = userDateService.getToday(userId);
            int count = taskCompletionMapper.countCompletedByUserAndTaskAndDate(userId, planTaskId, today);
            if (count > 0) {
                taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, today);
                taskChangeLogService.record("task", planTaskId, "complete", null,
                        "取消每日任务完成: " + planTaskId, "todo");
                return ApiResponse.success(Map.of("undo", true));
            }

            taskCompletionMapper.deleteIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
            TaskCompletion completion = new TaskCompletion();
            completion.setUserId(userId);
            completion.setPlanTaskId(planTaskId);
            applyPlanSnapshot(completion, planTaskId);
            completion.setCompletionDate(today);
            completion.setCompleted(true);
            completion.setCompletedAt(LocalDateTime.now());
            taskCompletionMapper.insert(completion);
            taskChangeLogService.record("task", planTaskId, "complete", null,
                    "完成每日任务: " + planTaskId, "todo");
            return ApiResponse.success(Map.of("completed", true));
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
                List.of(Map.of("field", "status",
                        "old", nowCompleted ? "pending" : "completed",
                        "new", nowCompleted ? "completed" : "pending")),
                (nowCompleted ? "完成" : "取消完成") + "待办: " + todo.getTitle(), "todo");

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
            // 日重置时间修正：同 createTodo 逻辑
            String userId = getCurrentUserId();
            LocalTime resetTime = userDateService.getResetTime(userId);
            LocalTime now = LocalTime.now();
            LocalDate wallClockToday = LocalDate.now();
            if (now.isBefore(resetTime) && dueDate.equals(wallClockToday)) {
                dueDate = userDateService.getToday(userId);
            }
            todo.setDueDate(dueDate);
        }
        if (estimatedMinutes != null) {
            todo.setEstimatedMinutes(estimatedMinutes);
        }
        todoMapper.updateById(todo);
        return ApiResponse.success("更新成功", toMap(todo));
    }

    @Transactional
    public ApiResponse<?> deleteTodo(String todoId) {
        if (todoId != null && todoId.startsWith("daily_")) {
            String planTaskId = todoId.substring("daily_".length());
            String userId = getCurrentUserId();
            LocalDate today = userDateService.getToday(userId);
            String taskTitle = planTaskId;
            PlanTask task = planTaskMapper.selectById(planTaskId);
            if (task != null && task.getTitle() != null) {
                taskTitle = task.getTitle();
            }

            int ignoredCount = taskCompletionMapper.countIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
            if (ignoredCount > 0) {
                taskCompletionMapper.deleteIgnoredByUserAndTaskAndDate(userId, planTaskId, today);
                taskChangeLogService.record("task", planTaskId, "ignore", null,
                        "取消忽略每日任务: " + taskTitle, "todo");
                return ApiResponse.success("已取消忽略", null);
            }

            TaskCompletion ignored = new TaskCompletion();
            ignored.setUserId(userId);
            ignored.setPlanTaskId(planTaskId);
            applyPlanSnapshot(ignored, planTaskId);
            ignored.setCompletionDate(today);
            ignored.setCompleted(false);
            ignored.setCompletedAt(LocalDateTime.now());
            taskCompletionMapper.insert(ignored);
            taskChangeLogService.record("task", planTaskId, "ignore", null,
                    "忽略每日任务: " + taskTitle, "todo");
            return ApiResponse.success("已忽略", null);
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

    public ApiResponse<?> getDailySummary(String startDateStr, String endDateStr) {
        String userId = getCurrentUserId();
        LocalDate today = userDateService.getToday(userId);
        LocalDate startDate = startDateStr != null ? LocalDate.parse(startDateStr) : today.minusDays(7);
        LocalDate endDate = endDateStr != null ? LocalDate.parse(endDateStr) : today;

        List<Map<String, Object>> daily = taskAggregationService.getDailySnapshots(userId, startDate, endDate).stream()
                .map(snapshot -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("date", snapshot.getDate().toString());
                    item.put("total", snapshot.getTotal());
                    item.put("completed", snapshot.getCompleted());
                    item.put("completion_rate", Math.round(snapshot.getCompletionRate() * 100.0) / 100.0);
                    return item;
                })
                .toList();

        return ApiResponse.success(Map.of("daily", daily));
    }

    private boolean matchesStatus(TaskAggregationService.TaskItem item, String status) {
        if (status == null || status.isBlank() || "all".equals(status)) {
            return true;
        }
        return ("completed".equals(status) && item.isCompleted())
                || ("pending".equals(status) && !item.isCompleted());
    }

    private boolean matchesSource(TaskAggregationService.TaskItem item, String source) {
        if (source == null || source.isBlank() || "all".equals(source)) {
            return true;
        }
        if ("planning".equals(source)) {
            return "daily_recurring".equals(item.getSource()) || "weekly".equals(item.getSource());
        }
        return source.equals(item.getSource());
    }

    private Map<String, Object> buildSummary(List<TaskAggregationService.TaskItem> items) {
        long total = items.size();
        long completed = items.stream().filter(TaskAggregationService.TaskItem::isCompleted).count();
        long totalEstimated = items.stream()
                .mapToLong(item -> item.getEstimatedMinutes() != null ? item.getEstimatedMinutes() : 0)
                .sum();
        long completedEstimated = items.stream()
                .filter(TaskAggregationService.TaskItem::isCompleted)
                .mapToLong(item -> item.getEstimatedMinutes() != null ? item.getEstimatedMinutes() : 0)
                .sum();
        long manual = items.stream().filter(item -> "manual".equals(item.getSource())).count();
        long daily = items.stream().filter(item -> "daily_recurring".equals(item.getSource())).count();
        long weekly = items.stream().filter(item -> "weekly".equals(item.getSource())).count();
        return summaryMap(total, completed, totalEstimated, completedEstimated, manual, daily, weekly);
    }

    private Map<String, Object> buildSummaryFromMaps(List<Map<String, Object>> items) {
        long total = items.size();
        long completed = items.stream().filter(item -> "completed".equals(item.get("status"))).count();
        long totalEstimated = items.stream()
                .mapToLong(item -> ((Number) item.getOrDefault("estimated_minutes", 0)).longValue())
                .sum();
        long completedEstimated = items.stream()
                .filter(item -> "completed".equals(item.get("status")))
                .mapToLong(item -> ((Number) item.getOrDefault("estimated_minutes", 0)).longValue())
                .sum();
        long manual = items.stream().filter(item -> "manual".equals(item.get("source"))).count();
        long daily = items.stream().filter(item -> "daily_recurring".equals(item.get("source"))).count();
        long weekly = items.stream().filter(item -> "weekly".equals(item.get("source"))).count();
        return summaryMap(total, completed, totalEstimated, completedEstimated, manual, daily, weekly);
    }

    private Map<String, Object> summaryMap(long total, long completed, long totalEstimated,
                                           long completedEstimated, long manual, long daily, long weekly) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("completed", completed);
        summary.put("total_estimated", totalEstimated);
        summary.put("completed_estimated", completedEstimated);
        summary.put("from_manual", manual);
        summary.put("from_daily_recurring", daily);
        summary.put("from_weekly", weekly);
        summary.put("from_planning", daily + weekly);
        return summary;
    }

    private void applyPlanSnapshot(TaskCompletion completion, String planTaskId) {
        PlanTask task = planTaskMapper.selectById(planTaskId);
        if (task != null) {
            completion.setPlanId(task.getPlanId());
            completion.setPlanVersion(task.getPlanVersion());
        }
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private Todo getOwnedTodo(String todoId) {
        Todo todo = todoMapper.selectById(todoId);
        if (todo == null) {
            return null;
        }
        return todo.getUserId().equals(getCurrentUserId()) ? todo : null;
    }

    private Map<String, Object> toMap(Todo todo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("todo_id", todo.getTodoId());
        map.put("plan_task_id", todo.getPlanTaskId());
        map.put("title", todo.getTitle());
        map.put("priority", todo.getPriority());
        map.put("stage", todo.getStage());
        map.put("source", todo.getSource());
        map.put("status", todo.getStatus());
        map.put("due_date", todo.getDueDate() != null ? todo.getDueDate().toString() : null);
        map.put("estimated_minutes", todo.getEstimatedMinutes() != null ? todo.getEstimatedMinutes() : 0);
        map.put("created_at", todo.getCreatedAt());
        map.put("completed_at", todo.getCompletedAt());
        return map;
    }
}
