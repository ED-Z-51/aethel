package com.aethel.service;

import com.aethel.dto.response.ApiResponse;
import com.aethel.mapper.PomodoroRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 统计数据业务逻辑
 *
 * <p>聚合番茄钟完成记录（pomodoro_records），生成看板和报告需要的统计数据。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final UserDateService userDateService;

    /**
     * 获取统计数据摘要。
     *
     * @param period 统计周期：week（本周）/ month（本月）/ all（全部）
     * @return ApiResponse，包含番茄钟数、总时长、每日分布等
     */
    public ApiResponse<?> getSummary(String period) {
        String userId = getCurrentUserId();

        LocalDateTime startDate;
        LocalDateTime endDate = LocalDateTime.now().plusDays(1).with(LocalTime.MIN);

        switch (period) {
            case "month":
                startDate = userDateService.getToday(userId).withDayOfMonth(1).atStartOfDay();
                break;
            case "all":
                startDate = LocalDate.of(2020, 1, 1).atStartOfDay();
                break;
            default: // week
                startDate = userDateService.getToday(userId).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
                break;
        }

        // 获取按日聚合数据
        List<PomodoroRecordMapper.DailyStats> dailyStats =
                pomodoroRecordMapper.getDailyStats(userId, startDate, endDate);

        // 总番茄钟数
        long totalPomodoros = dailyStats.stream().mapToLong(d -> d.count).sum();

        // 总时长（分钟）
        long totalMinutes = dailyStats.stream().mapToLong(d -> d.totalSeconds).sum() / 60;

        // 每日番茄钟数数组
        long[] dailyPomodoros = fillDailyArray(dailyStats, startDate.toLocalDate(), endDate.toLocalDate());

        // 平均时长
        double avgDuration = totalPomodoros > 0
                ? (double) dailyStats.stream().mapToLong(d -> d.totalSeconds).sum() / totalPomodoros / 60.0
                : 0.0;

        // 最长连续打卡
        long longestStreak = pomodoroRecordMapper.getLongestStreak(userId);

        // 标签分布
        List<PomodoroRecordMapper.TagStat> tags = pomodoroRecordMapper.getTagDistribution(userId, startDate, endDate);
        Map<String, Object> tagsMap = new LinkedHashMap<>();
        for (PomodoroRecordMapper.TagStat t : tags) {
            tagsMap.put(t.tag, t.count);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("period", period);
        data.put("total_pomodoros", totalPomodoros);
        data.put("total_minutes", totalMinutes);
        data.put("daily_pomodoros", dailyPomodoros);
        data.put("tags_distribution", tagsMap);
        data.put("completion_rate", 0.0);   // 由人员A的规划模块提供
        data.put("average_duration", Math.round(avgDuration * 10.0) / 10.0);
        data.put("longest_streak", longestStreak);

        return ApiResponse.success(data);
    }

    /**
     * 将每日统计数据填入一个等长的数组中。
     * 按 period 长度填充，没有记录的日期填 0。
     */
    private long[] fillDailyArray(List<PomodoroRecordMapper.DailyStats> dailyStats,
                                   LocalDate start, LocalDate end) {
        Map<LocalDate, Long> map = dailyStats.stream()
                .collect(Collectors.toMap(d -> d.date, d -> d.count));

        int days = (int) start.datesUntil(end).count();
        long[] result = new long[days];
        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            result[i] = map.getOrDefault(d, 0L);
        }
        return result;
    }

    /**
     * 从 Spring Security 上下文中获取当前用户 ID。
     *
     * @return 用户 ID
     */
    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}