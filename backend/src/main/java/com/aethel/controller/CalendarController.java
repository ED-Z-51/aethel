package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.service.CalendarService;
import com.aethel.service.TaskChangeLogService;
import com.aethel.service.UserDateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Tag(name = "日历", description = "日历阶段数据接口")
@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class CalendarController {

    private final CalendarService calendarService;
    private final TaskCompletionMapper taskCompletionMapper;
    private final PlanTaskMapper planTaskMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final TaskChangeLogService taskChangeLogService;
    private final UserDateService userDateService;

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
                ? LocalDate.parse(dateStr) : userDateService.getToday(userId);
        boolean completed = completedStr == null || Boolean.parseBoolean(completedStr);

        // 先清理同天所有已有记录，避免忽略+完成切换时唯一约束冲突
        taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, date);
        if (completed) {
            TaskCompletion tc = new TaskCompletion();
            tc.setUserId(userId);
            tc.setPlanTaskId(planTaskId);
            applyPlanSnapshot(tc, planTaskId);
            tc.setCompletionDate(date);
            tc.setCompleted(true);
            tc.setCompletedAt(LocalDateTime.now());
            taskCompletionMapper.insert(tc);
        }

        return ApiResponse.success(Map.of(
                "plan_task_id", planTaskId,
                "completion_date", date.toString(),
                "completed", completed
        ));
    }

    @Operation(summary = "忽略每日任务（单日或后续所有）", description = "删除日历中的每日任务：scope=today仅忽略当日，scope=future忽略从该日到阶段结束的所有日期。")
    @PostMapping("/ignore-daily-task")
    public ApiResponse<?> ignoreDailyTask(@RequestBody Map<String, String> request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        String planTaskId = request.get("plan_task_id");
        String dateStr = request.get("date");
        String scope = request.getOrDefault("scope", "today");

        if (planTaskId == null || planTaskId.isBlank()) {
            return ApiResponse.error("plan_task_id 不能为空");
        }
        LocalDate startDate = (dateStr != null && !dateStr.isBlank())
                ? LocalDate.parse(dateStr) : userDateService.getToday(userId);

        // 查找任务所属阶段，获取阶段结束日期
        PlanTask task = planTaskMapper.selectById(planTaskId);
        if (task == null) {
            return ApiResponse.error("任务不存在");
        }
        var phase = planPhaseMapper.selectById(task.getPhaseId());
        if (phase == null || phase.getEndDate() == null) {
            return ApiResponse.error("任务所属阶段不存在或未设置结束日期");
        }

        if ("today".equals(scope)) {
            // 仅忽略当日：写入 completed=false
            int count = taskCompletionMapper.countAnyByUserAndTaskAndDate(userId, planTaskId, startDate);
            if (count == 0) {
                TaskCompletion tc = new TaskCompletion();
                tc.setUserId(userId);
                tc.setPlanTaskId(planTaskId);
                applyPlanSnapshot(tc, planTaskId);
                tc.setCompletionDate(startDate);
                tc.setCompleted(false);
                tc.setCompletedAt(LocalDateTime.now());
                taskCompletionMapper.insert(tc);
            } else {
                // 已有记录（可能是完成的），先删再写忽略
                taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, startDate);
                TaskCompletion tc = new TaskCompletion();
                tc.setUserId(userId);
                tc.setPlanTaskId(planTaskId);
                applyPlanSnapshot(tc, planTaskId);
                tc.setCompletionDate(startDate);
                tc.setCompleted(false);
                tc.setCompletedAt(LocalDateTime.now());
                taskCompletionMapper.insert(tc);
            }
            taskChangeLogService.record("task", planTaskId, "ignore",
                    List.of(Map.of("field", "ignored_date", "new", startDate.toString())),
                    "忽略每日任务: " + task.getTitle() + " (" + startDate + ")", "calendar");
            return ApiResponse.success(Map.of("scope", "today", "affected_dates", 1));
        } else if ("future".equals(scope)) {
            // 删除后续所有：从今天到阶段结束日全部写入忽略标记
            LocalDate endDate = phase.getEndDate();
            int count = 0;
            for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
                int existing = taskCompletionMapper.countAnyByUserAndTaskAndDate(userId, planTaskId, d);
                if (existing > 0) {
                    taskCompletionMapper.deleteByUserAndTaskAndDate(userId, planTaskId, d);
                }
                TaskCompletion tc = new TaskCompletion();
                tc.setUserId(userId);
                tc.setPlanTaskId(planTaskId);
                applyPlanSnapshot(tc, planTaskId);
                tc.setCompletionDate(d);
                tc.setCompleted(false);
                tc.setCompletedAt(LocalDateTime.now());
                taskCompletionMapper.insert(tc);
                count++;
            }
            taskChangeLogService.record("task", planTaskId, "ignore",
                    List.of(Map.of("field", "ignored_dates_range", "new", startDate + "~" + endDate)),
                    "忽略后续所有每日任务: " + task.getTitle() + " (从" + startDate + "到" + endDate + "共" + count + "天)", "calendar");
            return ApiResponse.success(Map.of("scope", "future", "affected_dates", count));
        }

        return ApiResponse.error("无效的 scope 参数，仅支持 today/future");
    }

    private void applyPlanSnapshot(TaskCompletion completion, String planTaskId) {
        PlanTask task = planTaskMapper.selectById(planTaskId);
        if (task != null) {
            completion.setPlanId(task.getPlanId());
            completion.setPlanVersion(task.getPlanVersion());
        }
    }
}
