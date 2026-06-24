package com.aethel.controller;

import com.aethel.dto.request.StartTimerRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.TimerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 番茄钟控制器
 *
 * <p>提供番茄钟的完整 REST API，包括开始、暂停、恢复、完成、查询状态和今日记录。
 * 所有接口需要 JWT 认证。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Tag(name = "番茄钟", description = "番茄钟计时相关接口（开始/暂停/恢复/完成/查询）")
@RestController
@RequestMapping("/api/timer")
@RequiredArgsConstructor
public class TimerController {

    private final TimerService timerService;

    @Operation(summary = "开始番茄钟", description = "开始一个新的番茄钟计时。若已有运行中的番茄钟则返回 409 冲突。")
    @PostMapping("/start")
    public ApiResponse<?> startTimer(@Valid @RequestBody StartTimerRequest request) {
        return timerService.startTimer(request);
    }

    @Operation(summary = "暂停番茄钟", description = "暂停正在运行的番茄钟，记录已用时间。")
    @PostMapping("/pause")
    public ApiResponse<?> pauseTimer(@RequestBody Map<String, String> request) {
        return timerService.pauseTimer(request.get("timer_id"));
    }

    @Operation(summary = "恢复番茄钟", description = "恢复已暂停的番茄钟，重新计算结束时间。")
    @PostMapping("/resume")
    public ApiResponse<?> resumeTimer(@RequestBody Map<String, String> request) {
        return timerService.resumeTimer(request.get("timer_id"));
    }

    @Operation(summary = "完成番茄钟", description = "手动完成番茄钟，自动写入专注记录。")
    @PostMapping("/complete")
    public ApiResponse<?> completeTimer(@RequestBody Map<String, String> request) {
        return timerService.completeTimer(request.get("timer_id"));
    }

    @Operation(summary = "获取当前番茄钟状态", description = "获取用户当前正在运行或暂停的番茄钟状态。前端每秒轮询此接口更新倒计时。")
    @GetMapping("/current")
    public ApiResponse<?> getCurrentTimer() {
        return timerService.getCurrentTimer();
    }

    @Operation(summary = "获取今日番茄钟记录", description = "获取用户今日的番茄钟完成记录列表和汇总统计。")
    @GetMapping("/today")
    public ApiResponse<?> getTodayRecords() {
        return timerService.getTodayRecords();
    }
}