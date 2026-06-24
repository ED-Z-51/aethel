package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 统计数据控制器
 *
 * <p>提供番茄钟完成记录的聚合统计接口，供数据看板和报告页面使用。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Tag(name = "统计", description = "统计数据相关接口（番茄钟聚合分析）")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "获取数据摘要", description = "获取番茄钟统计数据摘要，支持按周/月/全部范围查询。")
    @GetMapping("/summary")
    public ApiResponse<?> getSummary(@RequestParam(defaultValue = "week") String period) {
        return statsService.getSummary(period);
    }
}