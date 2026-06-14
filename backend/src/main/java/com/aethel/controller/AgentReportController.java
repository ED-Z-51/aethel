package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.AgentReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j

/**
 * Agent 简报控制器
 *
 * <p>定制 Agent 生成的结构化能力报告管理接口。</p>
 *
 * @since 2026-06-06
 */
@Tag(name = "Agent简报", description = "定制 Agent 能力报告生成与同步")
@RestController
@RequestMapping("/api/agents/reports")
@RequiredArgsConstructor
public class AgentReportController {

    private final AgentReportService agentReportService;

    @Operation(summary = "生成 Agent 简报", description = "基于 Agent 与用户的真实对话记录，由 Agent 自身生成能力评估报告。仅关联主目标的Agent可生成。")
    @PostMapping("/generate/{agentId}")
    public ApiResponse<?> generateReport(@PathVariable String agentId,
                                         @RequestParam(defaultValue = "weekly_assessment") String reportType) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            // 检查 Agent 是否关联主目标
            var agent = agentReportService.checkAgentLinked(agentId, userId);
            if (agent.getLinkedToMainGoal() == null || !agent.getLinkedToMainGoal()) {
                return ApiResponse.error(400, "未关联主目标的 Agent 无法生成能力报告");
            }
            var report = agentReportService.generateReport(agentId, userId, reportType);
            return ApiResponse.success("报告已生成", report);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        } catch (RuntimeException e) {
            log.error("生成报告失败: agentId={}, userId={}, error={}", agentId, userId, e.getMessage());
            return ApiResponse.error(500, "报告生成失败: " + e.getMessage());
        }
    }

    @Operation(summary = "同步简报到用户画像", description = "将简报中的弱点标签合并到用户画像中。")
    @PostMapping("/sync/{reportId}")
    public ApiResponse<?> syncReport(@PathVariable String reportId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            var result = agentReportService.syncReport(reportId, userId);
            return ApiResponse.success("报告已同步", result);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @Operation(summary = "获取待处理简报", description = "获取所有 status=pending 的简报。")
    @GetMapping("/pending")
    public ApiResponse<?> getPendingReports() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponse.success(agentReportService.getPendingReports(userId));
    }

    @Operation(summary = "获取最近简报列表", description = "获取用户最近的简报列表摘要。")
    @GetMapping("/recent")
    public ApiResponse<?> getRecentReports(@RequestParam(defaultValue = "20") int limit) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponse.success(agentReportService.getRecentReports(userId, limit));
    }

    @Operation(summary = "获取全部报告（含Agent信息）", description = "供个人中心评估报告中心展示，含Agent名称/角色。")
    @GetMapping("/all")
    public ApiResponse<?> getAllReports(@RequestParam(defaultValue = "50") int limit) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponse.success(agentReportService.getAllReportsWithAgentInfo(userId, limit));
    }

    @Operation(summary = "删除报告", description = "用户删除不准确的报告。")
    @DeleteMapping("/{reportId}")
    public ApiResponse<?> deleteReport(@PathVariable String reportId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            agentReportService.deleteReport(reportId, userId);
            return ApiResponse.success("报告已删除");
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }
}