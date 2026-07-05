package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.TodoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * 待办事项控制器
 *
 * <p>提供待办的完整 REST API，包括增删改查和每日汇总。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Tag(name = "待办", description = "待办事项相关接口（CRUD + 每日汇总）")
@RestController
@RequestMapping("/api/todos")
@RequiredArgsConstructor
public class TodoController {

    private final TodoService todoService;

    @Operation(summary = "创建待办", description = "创建一个新的待办事项。支持设置优先级、阶段、来源、起始日期和截止日期。")
    @PostMapping
    public ApiResponse<?> createTodo(@RequestBody Map<String, String> request) {
        String title = request.get("title");
        if (title == null || title.isBlank()) {
            return ApiResponse.error("待办标题不能为空");
        }
        Integer estimatedMinutes = null;
        try {
            String em = request.get("estimated_minutes");
            if (em != null && !em.isBlank()) estimatedMinutes = Integer.parseInt(em);
        } catch (NumberFormatException ignored) {}
        LocalDate dueDate = request.get("due_date") != null ? LocalDate.parse(request.get("due_date")) : null;
        LocalDate startDate = null;
        String sd = request.get("start_date");
        if (sd != null && !sd.isBlank()) {
            startDate = LocalDate.parse(sd);
        }
        return todoService.createTodo(
            title,
            request.get("priority"),
            request.get("stage"),
            request.get("source"),
            request.get("plan_task_id"),
            dueDate,
            estimatedMinutes,
            startDate
        );
    }

    @Operation(summary = "获取待办列表", description = "获取待办事项列表，支持按状态、来源、日期筛选。")
    @GetMapping
    public ApiResponse<?> listTodos(
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "all") String source,
            @RequestParam(required = false) String date) {
        return todoService.listTodos(status, source, date);
    }

    @Operation(summary = "完成待办", description = "将指定待办事项标记为已完成。")
    @PatchMapping("/{todoId}/complete")
    public ApiResponse<?> completeTodo(@PathVariable String todoId) {
        return todoService.completeTodo(todoId);
    }

    @Operation(summary = "更新待办", description = "更新待办的标题或截止日期（Fix 4: 日历增删改用）。")
    @PutMapping("/{todoId}")
    public ApiResponse<?> updateTodo(@PathVariable String todoId, @RequestBody Map<String, String> request) {
        String title = request.get("title");
        LocalDate dueDate = request.get("due_date") != null ? LocalDate.parse(request.get("due_date")) : null;
        Integer estimatedMinutes = null;
        try {
            String em = request.get("estimated_minutes");
            if (em != null && !em.isBlank()) estimatedMinutes = Integer.parseInt(em);
        } catch (NumberFormatException ignored) {}
        return todoService.updateTodo(todoId, title, dueDate, estimatedMinutes);
    }

    @Operation(summary = "删除待办", description = "删除指定待办事项。")
    @DeleteMapping("/{todoId}")
    public ApiResponse<?> deleteTodo(@PathVariable String todoId) {
        return todoService.deleteTodo(todoId);
    }

    @Operation(summary = "获取每日汇总", description = "获取每天的任务完成汇总，供日历模块使用。")
    @GetMapping("/daily-summary")
    public ApiResponse<?> getDailySummary(
            @RequestParam(required = false) String start_date,
            @RequestParam(required = false) String end_date) {
        return todoService.getDailySummary(start_date, end_date);
    }
}