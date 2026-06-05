package com.aethel.service;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.Todo;
import com.aethel.mapper.TodoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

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

    /**
     * 创建待办事项。
     *
     * @param title       任务标题
     * @param priority    优先级（P0/P1/P2）
     * @param stage       所属阶段
     * @param source      来源（planning/manual）
     * @param planTaskId  关联规划任务 ID
     * @param dueDate     截止日期
     * @return ApiResponse
     */
    @Transactional
    public ApiResponse<?> createTodo(String title, String priority, String stage,
                                      String source, String planTaskId, LocalDate dueDate) {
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
        todo.setCreatedAt(LocalDateTime.now());

        todoMapper.insert(todo);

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

        // 汇总
        long total = todos.size();
        long completed = todos.stream().filter(t -> "completed".equals(t.getStatus())).count();
        long fromPlanning = todos.stream().filter(t -> "planning".equals(t.getSource())).count();
        long fromManual = todos.stream().filter(t -> "manual".equals(t.getSource())).count();

        Map<String, Object> summary = new HashMap<>();
        summary.put("total", total);
        summary.put("completed", completed);
        summary.put("from_planning", fromPlanning);
        summary.put("from_manual", fromManual);

        Map<String, Object> data = new HashMap<>();
        data.put("todos", todos.stream().map(this::toMap).toList());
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
        Todo todo = getOwnedTodo(todoId);
        if (todo == null) {
            return ApiResponse.error("待办事项不存在");
        }
        if ("completed".equals(todo.getStatus())) {
            return ApiResponse.error(409, "待办事项已完成");
        }

        todo.setStatus("completed");
        todo.setCompletedAt(LocalDateTime.now());
        todoMapper.updateById(todo);

        return ApiResponse.success(toMap(todo));
    }

    /**
     * 删除待办事项。
     *
     * @param todoId 待办 ID
     * @return ApiResponse
     */
    @Transactional
    public ApiResponse<?> deleteTodo(String todoId) {
        Todo todo = getOwnedTodo(todoId);
        if (todo == null) {
            return ApiResponse.error("待办事项不存在");
        }
        todoMapper.deleteById(todoId);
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
        m.put("created_at", todo.getCreatedAt());
        m.put("completed_at", todo.getCompletedAt());
        return m;
    }
}