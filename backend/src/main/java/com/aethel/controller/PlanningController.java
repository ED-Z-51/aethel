package com.aethel.controller;

import com.aethel.dto.request.AcceptAdjustmentRequest;
import com.aethel.dto.request.AdjustRequest;
import com.aethel.dto.request.CreatePhaseRequest;
import com.aethel.dto.request.CreateTaskRequest;
import com.aethel.dto.request.GeneratePlanRequest;
import com.aethel.dto.request.IntentionRequest;
import com.aethel.dto.request.RejectAdjustmentRequest;
import com.aethel.dto.request.UpdatePhaseRequest;
import com.aethel.dto.request.UpdateTaskRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.PlanningService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@Tag(name = "规划", description = "长期规划相关接口")
@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PlanningController {

    private final PlanningService planningService;

    @Operation(summary = "生成规划草稿（不保存，仅预览）")
    @PostMapping("/api/agent/plan-draft")
    public ApiResponse<?> generatePlanDraft(@Valid @RequestBody GeneratePlanRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("用户 {} 请求规划草稿: goal={}", userId, request.getGoal());
        try {
            Map<String, Object> draft = planningService.generatePlanDraft(request, userId);
            return ApiResponse.success(draft);
        } catch (RuntimeException e) {
            log.error("生成规划草稿失败", e);
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @Operation(summary = "生成规划")
    @PostMapping("/api/agent/generate-plan")
    public ApiResponse<?> generatePlan(@Valid @RequestBody GeneratePlanRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("用户 {} 请求生成规划: goal={}", userId, request.getGoal());
        try {
            Map<String, Object> plan = planningService.generatePlan(request, userId);
            return ApiResponse.success("规划生成成功", plan);
        } catch (RuntimeException e) {
            log.error("生成规划失败", e);
            return ApiResponse.error(500, e.getMessage());
        }
    }

    @Operation(summary = "获取当前规划")
    @GetMapping("/api/plans/current")
    public ApiResponse<?> getCurrentPlan() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.debug("用户 {} 获取当前规划", userId);
        Map<String, Object> plan = planningService.getCurrentPlan(userId);
        if (plan == null) {
            return ApiResponse.error(404, "暂无规划");
        }
        return ApiResponse.success(plan);
    }

    @Operation(summary = "请求调整规划", description = "AI 根据用户原因生成调整建议，含意图推测。")
    @PostMapping("/api/plans/adjust")
    public ApiResponse<?> adjust(@Valid @RequestBody AdjustRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("用户 {} 请求调整规划 {}: reason={}", userId, request.getPlanId(), request.getReason());
        try {
            Map<String, Object> result = planningService.adjust(userId, request);
            return ApiResponse.success("调整建议已生成", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        } catch (RuntimeException e) {
            log.error("生成调整建议失败", e);
            return ApiResponse.error(500, "生成调整建议失败");
        }
    }

    @Operation(summary = "采纳调整建议", description = "用户采纳 AI 生成的调整建议，更新规划版本号。")
    @PostMapping("/api/plans/adjust/accept")
    public ApiResponse<?> acceptAdjustment(@Valid @RequestBody AcceptAdjustmentRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("用户 {} 采纳调整建议: {}", userId, request.getAdjustmentId());
        try {
            Map<String, Object> result = planningService.accept(userId, request);
            return ApiResponse.success("调整已应用", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "反馈调整意图", description = "用户对 AI 推测的调整意图进行确认或修正。")
    @PostMapping("/api/plans/adjust/intention")
    public ApiResponse<?> feedbackIntention(@Valid @RequestBody IntentionRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            Map<String, Object> result = planningService.feedbackIntention(userId, request);
            return ApiResponse.success("意图已记录", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "忽略调整建议", description = "用户选择忽略 AI 生成的调整建议。")
    @PostMapping("/api/plans/adjust/reject")
    public ApiResponse<?> rejectAdjustment(@Valid @RequestBody RejectAdjustmentRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            planningService.reject(userId, request);
            return ApiResponse.success("已忽略", null);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // ============================================================
    // 版本 2.0 — 手动编辑 CRUD（不经过 AI）
    // ============================================================

    @Operation(summary = "手动新增阶段（v2.0）")
    @PostMapping("/api/plans/phases")
    public ApiResponse<?> createPhase(@Valid @RequestBody CreatePhaseRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.createPhase(userId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "手动更新阶段（v2.0）")
    @PutMapping("/api/plans/phases")
    public ApiResponse<?> updatePhase(@Valid @RequestBody UpdatePhaseRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.updatePhase(userId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "手动删除阶段（v2.0）", description = "级联删除阶段内的所有任务。")
    @DeleteMapping("/api/plans/phases/{phaseId}")
    public ApiResponse<?> deletePhase(@PathVariable String phaseId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.deletePhase(userId, phaseId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "手动新增任务（v2.0）")
    @PostMapping("/api/plans/tasks")
    public ApiResponse<?> createTask(@Valid @RequestBody CreateTaskRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.createTask(userId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "手动更新任务（v2.0）")
    @PutMapping("/api/plans/tasks")
    public ApiResponse<?> updateTask(@Valid @RequestBody UpdateTaskRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.updateTask(userId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "手动删除任务（v2.0）")
    @DeleteMapping("/api/plans/tasks/{taskId}")
    public ApiResponse<?> deleteTask(@PathVariable String taskId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            return ApiResponse.success(planningService.deleteTask(userId, taskId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // ============================================================
    // v2.2 — AI 分类 + 补齐
    // ============================================================

    @Operation(summary = "AI 自检分类 + 补齐（v2.2）",
               description = "将规划任务分类为 phase_goal/daily_recurring/milestone，"
                           + "缺失维度自动补齐。新建规划时自动调用，也支持手动触发。")
    @PostMapping("/api/plans/{planId}/classify")
    public ApiResponse<?> classifyAndFill(@PathVariable String planId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("用户 {} 请求分类规划 {}", userId, planId);
        try {
            Map<String, Object> result = planningService.classifyAndFillPlan(planId, userId);
            return ApiResponse.success("分类完成", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            log.error("分类规划失败 planId={}", planId, e);
            return ApiResponse.error(500, "分类失败: " + e.getMessage());
        }
    }
}
