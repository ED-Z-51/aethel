package com.aethel.controller;

import com.aethel.dto.request.*;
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
}
