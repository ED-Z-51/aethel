package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.CalendarService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "日历", description = "日历阶段数据接口")
@RestController
@RequestMapping("/api/calendar")
@RequiredArgsConstructor
public class CalendarController {

    private final CalendarService calendarService;

    @Operation(summary = "获取日历阶段数据", description = "获取规划阶段的时间范围，用于日历页的阶段覆盖层展示。")
    @GetMapping("/phases")
    public ApiResponse<?> getPhases() {
        return ApiResponse.success(calendarService.getCalendarPhases());
    }
}