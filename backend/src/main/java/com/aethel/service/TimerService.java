package com.aethel.service;

import com.aethel.dto.request.StartTimerRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.PomodoroRecord;
import com.aethel.entity.Timer;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TimerMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 番茄钟业务逻辑
 *
 * <p>提供番茄钟的完整生命周期管理：</p>
 * <ul>
 *   <li>开始：校验冲突 → 创建新番茄钟</li>
 *   <li>暂停：记录已用时间 → 标记 paused</li>
 *   <li>恢复：重新计算结束时间 → 标记 running</li>
 *   <li>完成：标记 completed → 写入完成记录</li>
 *   <li>查询：当前状态 / 今日记录</li>
 * </ul>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimerService {

    private final TimerMapper timerMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final UserDateService userDateService;

    /**
     * 开始一个新番茄钟。
     *
     * <p>校验规则：</p>
     * <ul>
     *   <li>如果已有 running 或 paused 的番茄钟，返回 409 冲突</li>
     *   <li>如果存在超时的 running 番茄钟，自动清理</li>
     * </ul>
     *
     * @param request 开始请求（任务名称、时长等）
     * @return ApiResponse，成功返回番茄钟状态
     */
    @Transactional
    public ApiResponse<?> startTimer(StartTimerRequest request) {
        String userId = getCurrentUserId();

        // 清理超时的番茄钟
        timerMapper.expireOvertimeTimers(userId);

        // 检查是否已有活跃番茄钟
        Timer active = timerMapper.findActiveByUserId(userId);
        if (active != null) {
            return ApiResponse.error(409, "已有运行中的番茄钟，请先完成或等待它结束");
        }

        // 确定时长（默认 25 分钟）
        int durationMinutes = request.getDurationMinutes() != null ? request.getDurationMinutes() : 25;

        // 创建新番茄钟
        Timer timer = new Timer();
        timer.setUserId(userId);
        timer.setTaskName(request.getTaskName());
        timer.setTaskId(request.getTaskId());
        timer.setTag(request.getTag());
        timer.setDurationMinutes(durationMinutes);
        timer.setStartTime(LocalDateTime.now());
        timer.setEndTime(LocalDateTime.now().plusMinutes(durationMinutes));
        timer.setStatus("running");
        timer.setElapsedSeconds(0);
        timer.setCreatedAt(LocalDateTime.now());

        timerMapper.insert(timer);

        Map<String, Object> data = new HashMap<>();
        data.put("timer_id", timer.getTimerId());
        data.put("task_name", timer.getTaskName());
        data.put("task_id", timer.getTaskId());
        data.put("tag", timer.getTag());
        data.put("duration_minutes", durationMinutes);
        data.put("status", "running");
        data.put("start_time", timer.getStartTime());
        data.put("end_time", timer.getEndTime());
        data.put("elapsed_seconds", 0);
        data.put("remaining_seconds", durationMinutes * 60);

        return ApiResponse.success("番茄钟已启动", data);
    }

    /**
     * 暂停正在运行的番茄钟。
     *
     * @param timerId 番茄钟 ID
     * @return ApiResponse，成功返回当前状态
     */
    @Transactional
    public ApiResponse<?> pauseTimer(String timerId) {
        if (timerId == null || timerId.isBlank()) {
            return ApiResponse.error("timer_id 不能为空");
        }
        Timer timer = getOwnedTimer(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        if (!"running".equals(timer.getStatus())) {
            return ApiResponse.error(409, "番茄钟不在运行中状态");
        }

        // 累计已用时间：之前存储的 + 本轮从 startTime 到现在的秒数
        int additionalElapsed = (int) Duration.between(timer.getStartTime(), LocalDateTime.now()).getSeconds();
        int totalElapsed = timer.getElapsedSeconds() + additionalElapsed;

        timer.setStatus("paused");
        timer.setElapsedSeconds(totalElapsed);
        timerMapper.updateById(timer);

        int remaining = timer.getDurationMinutes() * 60 - totalElapsed;

        return ApiResponse.success(Map.of(
            "timer_id", timerId,
            "task_name", timer.getTaskName(),
            "status", "paused",
            "elapsed_seconds", totalElapsed,
            "remaining_seconds", Math.max(0, remaining)
        ));
    }

    /**
     * 恢复已暂停的番茄钟。
     *
     * @param timerId 番茄钟 ID
     * @return ApiResponse，成功返回当前状态
     */
    @Transactional
    public ApiResponse<?> resumeTimer(String timerId) {
        if (timerId == null || timerId.isBlank()) {
            return ApiResponse.error("timer_id 不能为空");
        }
        Timer timer = getOwnedTimer(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        if (!"paused".equals(timer.getStatus())) {
            return ApiResponse.error(409, "番茄钟不在暂停状态");
        }

        int remaining = timer.getDurationMinutes() * 60 - timer.getElapsedSeconds();

        timer.setStatus("running");
        // 重置 startTime 为当前时间，后续计时基于本轮恢复点
        timer.setStartTime(LocalDateTime.now());
        // 重新计算结束时间：当前时间 + 剩余秒数
        timer.setEndTime(LocalDateTime.now().plusSeconds(Math.max(0, remaining)));
        timerMapper.updateById(timer);

        return ApiResponse.success(Map.of(
            "timer_id", timerId,
            "task_name", timer.getTaskName(),
            "status", "running",
            "remaining_seconds", Math.max(0, remaining),
            "end_time", timer.getEndTime()
        ));
    }

    /**
     * 完成番茄钟。
     *
     * <p>将番茄钟标记为 completed，同时向 {@code pomodoro_records} 表插入一条完成记录。</p>
     *
     * @param timerId 番茄钟 ID
     * @return ApiResponse，成功返回完成信息
     */
    @Transactional
    public ApiResponse<?> completeTimer(String timerId) {
        if (timerId == null || timerId.isBlank()) {
            return ApiResponse.error("timer_id 不能为空");
        }
        Timer timer = getOwnedTimer(timerId);
        if (timer == null) {
            return ApiResponse.error("番茄钟不存在");
        }

        if ("completed".equals(timer.getStatus())) {
            return ApiResponse.error(409, "番茄钟已经完成");
        }

        // 计算实际专注时长
        int elapsed;
        if ("paused".equals(timer.getStatus())) {
            elapsed = timer.getElapsedSeconds();
        } else {
            // running：已用时间 = 之前存储的 + 本轮从 startTime 到现在的秒数
            int additionalElapsed = (int) Duration.between(timer.getStartTime(), LocalDateTime.now()).getSeconds();
            elapsed = timer.getElapsedSeconds() + additionalElapsed;
        }
        elapsed = Math.min(elapsed, timer.getDurationMinutes() * 60);

        // 更新番茄钟状态
        timer.setStatus("completed");
        timer.setElapsedSeconds(elapsed);
        timerMapper.updateById(timer);

        // 写入完成记录
        PomodoroRecord record = new PomodoroRecord();
        record.setUserId(timer.getUserId());
        record.setTimerId(timerId);
        record.setTaskName(timer.getTaskName());
        record.setTaskId(timer.getTaskId());
        record.setTag(timer.getTag());
        record.setDurationSeconds(elapsed);
        record.setStatus("completed");
        record.setCompletedAt(LocalDateTime.now());
        pomodoroRecordMapper.insert(record);

        return ApiResponse.success("番茄钟已完成", Map.of(
            "timer_id", timerId,
            "task_name", timer.getTaskName(),
            "status", "completed",
            "actual_duration_seconds", elapsed,
            "completed_at", record.getCompletedAt()
        ));
    }

    /**
     * 获取用户当前活跃的番茄钟状态。
     *
     * <p>如果存在超时的 running 番茄钟，先自动完成再返回 null。</p>
     *
     * @return ApiResponse，有活跃番茄钟返回状态，否则 data=null
     */
    @Transactional
    public ApiResponse<?> getCurrentTimer() {
        String userId = getCurrentUserId();

        // 先自动完成所有超时的番茄钟（确保 pomodoro_records 有记录）
        // 解决浏览器息屏/切换应用导致前端无法调用 complete 接口的问题
        List<Timer> expiredTimers = timerMapper.findExpiredTimers(userId);
        for (Timer expired : expiredTimers) {
            try {
                completeTimer(expired.getTimerId());
            } catch (Exception e) {
                log.warn("自动完成过期番茄钟失败 timerId={}: {}", expired.getTimerId(), e.getMessage());
            }
        }

        // 再清理超时的（兜底，防止有遗漏）
        timerMapper.expireOvertimeTimers(userId);

        Timer timer = timerMapper.findActiveByUserId(userId);
        if (timer == null) {
            return ApiResponse.success(null);
        }

        int elapsed;
        int remaining;

        if ("paused".equals(timer.getStatus())) {
            elapsed = timer.getElapsedSeconds();
            remaining = timer.getDurationMinutes() * 60 - elapsed;
        } else {
            // running：已用时间 = 之前存储的 + 本轮从 startTime 到现在的秒数
            int additionalElapsed = (int) Duration.between(timer.getStartTime(), LocalDateTime.now()).getSeconds();
            elapsed = timer.getElapsedSeconds() + additionalElapsed;
            remaining = timer.getDurationMinutes() * 60 - elapsed;

            // 如果时间到了，自动完成
            if (remaining <= 0) {
                return completeTimer(timer.getTimerId());
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("timer_id", timer.getTimerId());
        data.put("task_name", timer.getTaskName());
        data.put("task_id", timer.getTaskId());
        data.put("tag", timer.getTag());
        data.put("duration_minutes", timer.getDurationMinutes());
        data.put("status", timer.getStatus());
        data.put("start_time", timer.getStartTime());
        data.put("end_time", timer.getEndTime());
        data.put("elapsed_seconds", elapsed);
        data.put("remaining_seconds", Math.max(0, remaining));

        return ApiResponse.success(data);
    }

    /**
     * 获取用户今日番茄钟记录。
     *
     * @return ApiResponse，包含记录列表和汇总
     */
    public ApiResponse<?> getTodayRecords() {
        String userId = getCurrentUserId();
        LocalDateTime[] range = userDateService.getTodayRange(userId);
        LocalDateTime rangeStart = range[0], rangeEnd = range[1];

        List<PomodoroRecord> records = pomodoroRecordMapper.findTodayByUserId(userId, rangeStart, rangeEnd);
        long completedCount = pomodoroRecordMapper.countTodayCompleted(userId, rangeStart, rangeEnd);
        long totalSeconds = pomodoroRecordMapper.sumTodayDuration(userId, rangeStart, rangeEnd);

        // 计算连续番茄钟数（连续完成无中断的个数）
        int streakCount = 0;
        for (PomodoroRecord r : records) {
            if ("completed".equals(r.getStatus())) {
                streakCount++;
            } else {
                break;
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("completed_count", completedCount);
        summary.put("total_minutes", totalSeconds / 60);
        summary.put("streak_count", streakCount);

        Map<String, Object> data = new HashMap<>();
        data.put("sessions", records.stream().map(r -> {
            Map<String, Object> s = new HashMap<>();
            s.put("record_id", r.getRecordId());
            s.put("task_name", r.getTaskName());
            s.put("task_id", r.getTaskId());
            s.put("tag", r.getTag());
            s.put("duration_seconds", r.getDurationSeconds());
            s.put("status", r.getStatus());
            s.put("completed_at", r.getCompletedAt());
            return s;
        }).toList());
        data.put("summary", summary);

        return ApiResponse.success(data);
    }

    // ========== 辅助方法 ==========

    /**
     * 从 Spring Security 上下文中获取当前用户 ID。
     * 由 JwtAuthenticationFilter 在请求开始时注入。
     *
     * @return 用户 ID
     */
    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    /**
     * 获取当前用户拥有的指定番茄钟。
     * 验证番茄钟的所有权，防止越权操作。
     *
     * @param timerId 番茄钟 ID
     * @return Timer 实体，不存在或无权限返回 null
     */
    private Timer getOwnedTimer(String timerId) {
        Timer timer = timerMapper.selectById(timerId);
        if (timer == null) {
            return null;
        }
        // 校验所有权
        if (!timer.getUserId().equals(getCurrentUserId())) {
            return null;
        }
        return timer;
    }
}