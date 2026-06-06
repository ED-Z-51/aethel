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

    @Operation(summary = "获取日报", description = "获取每日/每周/每月报告数据，含AI洞察和建议。")
    @GetMapping("/daily")
    public ApiResponse<?> getDailyReport(
            @RequestParam(required = false) String date,
            @RequestParam(required = false, defaultValue = "daily") String period) {
        return ApiResponse.success(reportsService.getReport(date, period));
    }

    @Operation(summary = "调整模式分析", description = "获取用户近期的调整模式汇总，用于报告中展示。")
    @GetMapping("/adjustment-patterns")
    public ApiResponse<?> getAdjustmentPatterns(
            @RequestParam(required = false, defaultValue = "7") Integer days) {
        return ApiResponse.success(reportsService.getAdjustmentPatterns(days));
    }
}