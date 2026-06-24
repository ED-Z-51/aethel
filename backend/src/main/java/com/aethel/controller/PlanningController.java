/*
 * ============================================================================
 * PlanningController.java — 规划 CRUD 控制器
 * ============================================================================
 *
 * 【功能定位】
 * 提供规划的完整 CRUD 接口：
 *   ① 生成规划草稿（POST /api/agent/plan-draft）
 *   ② 保存规划（POST /api/agent/generate-plan）
 *   ③ 阶段 CRUD（POST/PUT/DELETE /api/plans/phases）
 *   ④ 任务 CRUD（POST/PUT/DELETE /api/plans/tasks）
 *   ⑤ 获取当前规划（GET /api/plans/current）
 *
 * 【答辩要点——手动编辑路径】
 * 早期版本规划调整走"Ai 建议"路径（调 AI 生成调整方案），
 * 但用户明确不需要这个功能，改为纯手动编辑模式：
 *   ① 用户在规划页直接增删改阶段/任务
 *   ② 每次操作自动记录到 task_change_log
 *   ③ AI 在日报/对话中读到变更记录后主动询问原因
 *
 * 【调整流程（Session 22 重构后）】
 * 用户修改规划 → Controller 接收请求 → PlanningService CRUD
 * → taskChangeLogService.record() 自动记录 → AI 下次 System Prompt 读到
 * ============================================================================
 */
package com.aethel.controller;

import com.aethel.dto.request.CreatePhaseRequest;
import com.aethel.dto.request.CreateTaskRequest;
import com.aethel.dto.request.GeneratePlanRequest;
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
