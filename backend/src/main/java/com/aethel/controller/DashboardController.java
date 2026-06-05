package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "仪表盘", description = "首页仪表盘核心指标数据")
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "获取仪表盘数据", description = "获取首页仪表盘所需的核心指标，包括今日任务、专注时长、阶段进度等。")
    @GetMapping("/metrics")
    public ApiResponse<?> getMetrics() {
        return ApiResponse.success(dashboardService.getMetrics());
    }
}