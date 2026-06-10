package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.TaskCompletion;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.service.CalendarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Tag(name = "日历", description = "日历阶段数据接口")
@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class CalendarController {

    private final CalendarService calendarService;
    private final TaskCompletionMapper taskCompletionMapper;

    @Operation(summary = "获取日历阶段数据", description = "获取规划阶段的时间范围，用于日历页的阶段覆盖层展示。")
    @GetMapping("/phases")
    public ApiResponse<?> getPhases() {
        return ApiResponse.success(calendarService.getCalendarPhases());
    }

    @Operation(summary = "勾选/取消每日任务完成", description = "勾选或取消勾选 daily_recurring 任务的完成状态。")
    @PostMapping("/completions")
    public ApiResponse<?> toggleCompletion(@RequestBody Map<String, String> request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        String planTaskId = request.get("plan_task_id");
        String dateStr = request.get("completion_date");
        String completedStr = request.get("completed");

        if (planTaskId == null || planTaskId.isBlank()) {
            return ApiResponse.error("plan_task_id 不能为空");
        }
        LocalDate date = (dateStr != null && !dateStr.isBlank())
                ? LocalDate.parse(dateStr) : LocalDate.now();
        boolean completed = completedStr == null || Boolean.parseBoolean(completedStr);

        int count = taskCompletionMapper.countAnyByUserAndTaskAndDate(userId, planTaskId, date);
        if (completed && count == 0) {
            // 新建完成记录
            TaskCompletion tc = new TaskCompletion();
            tc.setUserId(userId);
            tc.setPlanTaskId(planTaskId);
            tc.setCompletionDate(date);
            tc.setCompleted(true);
            tc.setCompletedAt(LocalDateTime.now());
            taskCompletionMapper.insert(tc);
        } else if (!completed && count > 0) {
            // 取消完成
            taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, date);
        }

        return ApiResponse.success(Map.of(
                "plan_task_id", planTaskId,
                "completion_date", date.toString(),
                "completed", completed
        ));
    }
}