package com.aethel.service;

import com.aethel.entity.UserProfile;
import com.aethel.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 用户日期服务 — 根据用户设置的 daily_reset_time 计算"今天"的日期。
 *
 * <p>默认重置时间为 00:00（午夜），如果用户设置为 04:00，则在 04:00 之前
 * 的时区仍视为"前一天"。影响日报、Todo、番茄钟、仪表盘等所有"今天"概念。</p>
 *
 * <p>所有用 {@code LocalDate.now()} 判断"今天"的代码都应改用本服务。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserDateService {

    private final UserProfileMapper userProfileMapper;

    /**
     * 获取用户视角的"今天"。
     * 如果当前时间 < 用户设置的 daily_reset_time，则返回昨天（用户的"今天"还没开始）。
     */
    public LocalDate getToday(String userId) {
        LocalTime resetTime = getResetTime(userId);
        return computeToday(resetTime);
    }

    /**
     * 获取用户视角的"昨天"（getToday - 1）。
     */
    public LocalDate getYesterday(String userId) {
        return getToday(userId).minusDays(1);
    }

    /**
     * 获取用户视角的"今天"的时间范围 [start, end)。
     * start = getToday(userId).atTime(resetTime)
     * end   = getToday(userId).plusDays(1).atTime(resetTime)
     * 例如重置时间 04:00 时，用户"7月8日"的范围是 [7月8日 04:00 ~ 7月9日 04:00)
     */
    public LocalDateTime[] getTodayRange(String userId) {
        LocalTime resetTime = getResetTime(userId);
        LocalDate today = computeToday(resetTime);
        log.info("getTodayRange user={}: resetTime={}, computeToday={}, range=[{}, {})",
                userId, resetTime, today, today.atTime(resetTime), today.plusDays(1).atTime(resetTime));
        return new LocalDateTime[]{
                today.atTime(resetTime),
                today.plusDays(1).atTime(resetTime)
        };
    }

    /**
     * 获取用户设置的日重置时间。
     */
    /**
     * 将前端传入的实际日期转换为用户视角的查询日期。
     * 如果当前时间 < 重置时间 且 传入日期 == 实际今天，
     * 则返回逻辑今天（实际今天 - 1），否则原样返回。
     * 解决凌晨时分前端传实际今天、但业务上应查逻辑今天的问题。
     */
    public LocalDate toQueryDate(String userId, LocalDate wallClockDate) {
        if (wallClockDate == null) return null;
        LocalTime resetTime = getResetTime(userId);
        LocalTime now = LocalTime.now();
        LocalDate wallClockToday = LocalDate.now();
        if (now.isBefore(resetTime) && wallClockDate.equals(wallClockToday)) {
            LocalDate logicalToday = computeToday(resetTime);
            return logicalToday;
        }
        return wallClockDate;
    }

    /**
     * 获取用户设置的日重置时间。
     */
    public LocalTime getResetTime(String userId) {
        try {
            UserProfile profile = userProfileMapper.findByUserId(userId);
            if (profile != null && profile.getDailyResetTime() != null) {
                return profile.getDailyResetTime();
            }
        } catch (Exception e) {
            log.warn("获取用户日重置时间失败，使用默认 00:00 (userId={})", userId, e);
        }
        return LocalTime.of(0, 0);
    }

    /**
     * 纯静态计算：当前时间 < 重置时间 → 返回昨天，否则返回今天。
     * 可独立测试。
     */
    public static LocalDate computeToday(LocalTime resetTime) {
        if (resetTime == null) {
            return LocalDate.now();
        }
        LocalTime now = LocalTime.now();
        LocalDate nowDate = LocalDate.now();
        return now.isBefore(resetTime) ? nowDate.minusDays(1) : nowDate;
    }
}