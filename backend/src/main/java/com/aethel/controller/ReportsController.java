package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.ReportsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "报告", description = "日报与调整模式分析")
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportsController {

    private final ReportsService reportsService;

    @Operation(summary = "获取日报", description = "获取每日报告数据，含AI洞察和建议。")
    @GetMapping("/daily")
    public ApiResponse<?> getDailyReport(@RequestParam(required = false) String date) {
        return ApiResponse.success(reportsService.getDailyReport(date));
    }

    @Operation(summary = "调整模式分析", description = "获取用户近期的调整模式汇总，用于报告中展示。")
    @GetMapping("/adjustment-patterns")
    public ApiResponse<?> getAdjustmentPatterns(
            @RequestParam(required = false, defaultValue = "7") Integer days) {
        return ApiResponse.success(reportsService.getAdjustmentPatterns(days));
    }

    @Operation(summary = "周期报告（v2.0）", description = "获取周报或月报，含与上一周期的对比数据。")
    @GetMapping("/period")
    public ApiResponse<?> getPeriodReport(
            @RequestParam(defaultValue = "weekly") String period) {
        if (!"weekly".equals(period) && !"monthly".equals(period)) {
            return ApiResponse.error("period 参数必须为 'weekly' 或 'monthly'");
        }
        return ApiResponse.success(reportsService.getPeriodReport(period));
    }

    @Operation(summary = "零封监测（v2.0）", description = "检测用户连续 N 天无学习记录。")
    @GetMapping("/zero-days")
    public ApiResponse<?> getZeroDays() {
        return ApiResponse.success(reportsService.detectZeroDays());
    }

    @Operation(summary = "日报历史（v2.0）", description = "获取用户的历史日报列表，按日期倒序。")
    @GetMapping("/daily-history")
    public ApiResponse<?> getDailyHistory(
            @RequestParam(required = false, defaultValue = "30") int limit) {
        return ApiResponse.success(reportsService.getDailyHistory(limit));
    }
}