package com.aethel.service;

import com.aethel.entity.Adjustment;
import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final TodoMapper todoMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final AdjustmentMapper adjustmentMapper;

    public Map<String, Object> getMetrics() {
        String userId = getCurrentUserId();
        LocalDate today = LocalDate.now();

        Map<String, Object> todayTasks = getTodayTasks(userId, today);
        long total = ((Number) todayTasks.get("total")).longValue();
        long completed = ((Number) todayTasks.get("completed")).longValue();
        double completionRate = total > 0 ? (double) completed / total : 0.0;
        long focusMinutes = pomodoroRecordMapper.sumTodayDuration(userId) / 60;
        long streakDays = pomodoroRecordMapper.getLongestStreak(userId);
        List<Map<String, Object>> weeklyTrend = getWeeklyTrend(userId, today);
        Map<String, Object> phaseProgress = getPhaseProgress(userId);
        List<Map<String, Object>> recentAdjustments = getRecentAdjustments(userId);

        // ── 图表数据 ──
        List<Map<String, Object>> tagsDistribution = getTagsDistribution(userId, today);
        List<Map<String, Object>> dailyCompletion30d = getDailyCompletion30d(userId, today);
        List<Map<String, Object>> phaseList = getPhaseList(userId);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("today_tasks", todayTasks);
        data.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        data.put("focus_minutes", focusMinutes);
        data.put("streak_days", streakDays);
        data.put("weekly_trend", weeklyTrend);
        data.put("phase_progress", phaseProgress);
        data.put("recent_adjustments", recentAdjustments);
        // 图表数据
        data.put("tags_distribution", tagsDistribution);
        data.put("daily_completion_30d", dailyCompletion30d);
        data.put("phases", phaseList);
        return data;
    }

    private Map<String, Object> getTodayTasks(String userId, LocalDate today) {
        List<com.aethel.entity.Todo> todos = todoMapper.findByFilters(userId, null, null, today);
        long total = todos.size();
        long completedCount = todos.stream()
                .filter(t -> "completed".equals(t.getStatus())).count();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("completed", completedCount);
        return result;
    }

    private List<Map<String, Object>> getWeeklyTrend(String userId, LocalDate today) {
        LocalDate weekAgo = today.minusDays(6);
        var summaries = todoMapper.getDailySummary(userId, weekAgo, today);
        Map<LocalDate, Long> completedMap = new HashMap<>();
        Map<LocalDate, Long> totalMap = new HashMap<>();
        for (var s : summaries) {
            completedMap.put(s.getD(), s.completed);
            totalMap.put(s.getD(), s.total);
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate date = weekAgo.plusDays(i);
            long t = totalMap.getOrDefault(date, 0L);
            long c = completedMap.getOrDefault(date, 0L);
            double rate = t > 0 ? (double) c / t : 0.0;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", date.toString());
            item.put("rate", Math.round(rate * 100.0) / 100.0);
            trend.add(item);
        }
        return trend;
    }

    private Map<String, Object> getPhaseProgress(String userId) {
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return Map.of("name", "", "progress", 0, "start", "", "end", "");
        }
        List<PlanPhase> phases = planPhaseMapper.findByPlanId(plans.get(0).getPlanId());
        PlanPhase current = null;
        for (PlanPhase p : phases) {
            if (p.getProgress() == null || p.getProgress().compareTo(BigDecimal.ONE) < 0) {
                current = p;
                break;
            }
        }
        if (current == null && !phases.isEmpty()) current = phases.get(phases.size() - 1);
        if (current == null) return Map.of("name", "", "progress", 0, "start", "", "end", "");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", current.getName() != null ? current.getName() : "");
        result.put("progress", current.getProgress() != null ? current.getProgress().doubleValue() : 0.0);
        result.put("start", current.getStartDate() != null ? current.getStartDate().toString() : "");
        result.put("end", current.getEndDate() != null ? current.getEndDate().toString() : "");
        return result;
    }

    private List<Map<String, Object>> getRecentAdjustments(String userId) {
        return adjustmentMapper.findRecentByUserId(userId, 3).stream().map(a -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("adjustment_id", a.getAdjustmentId());
            item.put("reason", a.getReason());
            item.put("intention_tag", a.getIntentionTag());
            item.put("status", a.getStatus());
            item.put("created_at", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
            return item;
        }).toList();
    }

    // ============================================================
    // 图表数据辅助方法
    // ============================================================

    /**
     * 获取各标签专注时长分布（供精力分配饼图使用）。
     */
    private List<Map<String, Object>> getTagsDistribution(String userId, LocalDate today) {
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime monthEnd = today.plusDays(1).atTime(LocalTime.MIN);
        var tags = pomodoroRecordMapper.getTagDistribution(userId, monthStart, monthEnd);
        List<Map<String, Object>> result = new ArrayList<>();
        for (var t : tags) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", t.tag);
            item.put("value", t.count);
            result.add(item);
        }
        return result;
    }

    /**
     * 获取近 30 天每日完成率（供效率日历热力图使用）。
     */
    private List<Map<String, Object>> getDailyCompletion30d(String userId, LocalDate today) {
        LocalDate start = today.minusDays(29);
        var summaries = todoMapper.getDailySummary(userId, start, today);
        Map<LocalDate, DailyCompletion> map = new HashMap<>();
        for (var s : summaries) {
            map.put(s.getD(), new DailyCompletion(s.getTotal(), s.getCompleted()));
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            LocalDate date = start.plusDays(i);
            DailyCompletion dc = map.get(date);
            long t = dc != null ? dc.total : 0;
            long c = dc != null ? dc.completed : 0;
            double rate = t > 0 ? (double) c / t : 0.0;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", date.toString());
            item.put("rate", Math.round(rate * 100.0) / 100.0);
            result.add(item);
        }
        return result;
    }

    /**
     * 获取全部分阶段列表（供甘特图使用）。
     */
    private List<Map<String, Object>> getPhaseList(String userId) {
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) return Collections.emptyList();

        List<PlanPhase> phases = planPhaseMapper.findByPlanId(plans.get(0).getPlanId());
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlanPhase p : phases) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("phase_id", p.getPhaseId());
            item.put("name", p.getName());
            item.put("week_start", p.getWeekStart());
            item.put("week_end", p.getWeekEnd());
            item.put("start_date", p.getStartDate() != null ? p.getStartDate().toString() : null);
            item.put("end_date", p.getEndDate() != null ? p.getEndDate().toString() : null);
            item.put("progress", p.getProgress() != null ? p.getProgress().doubleValue() : 0.0);
            result.add(item);
        }
        return result;
    }

    /** 每日完成量内部类 */
    private record DailyCompletion(long total, long completed) {}

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}