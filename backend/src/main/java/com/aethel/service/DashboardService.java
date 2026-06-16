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
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final com.aethel.mapper.TaskCompletionMapper taskCompletionMapper;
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

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("today_tasks", todayTasks);
        data.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        data.put("focus_minutes", focusMinutes);
        data.put("streak_days", streakDays);
        data.put("weekly_trend", weeklyTrend);
        data.put("phase_progress", phaseProgress);
        data.put("recent_adjustments", recentAdjustments);
        return data;
    }

    private Map<String, Object> getTodayTasks(String userId, LocalDate today) {
        List<com.aethel.entity.Todo> todos = todoMapper.findByFilters(userId, null, null, today);
        
        Set<String> todoTitles = new HashSet<>();
        long total = todos.size();
        long completedCount = todos.stream()
                .filter(t -> {
                    todoTitles.add(t.getTitle());
                    return "completed".equals(t.getStatus());
                }).count();

        List<Plan> activePlans = planMapper.findByUserIdAndStatus(userId, "active");
        for (Plan plan : activePlans) {
            List<com.aethel.entity.PlanPhase> phases = planPhaseMapper.findActivePhasesByDate(plan.getPlanId(), today);
            for (com.aethel.entity.PlanPhase phase : phases) {
                List<com.aethel.entity.PlanTask> dailyTasks = planTaskMapper
                        .findByPhaseIdAndCategory(phase.getPhaseId(), "daily_recurring");
                for (com.aethel.entity.PlanTask task : dailyTasks) {
                    if (!todoTitles.contains(task.getTitle())) {
                        int done = taskCompletionMapper.countCompletedByUserAndTaskAndDate(
                                userId, task.getTaskId(), today);
                        int ignored = taskCompletionMapper.countAnyByUserAndTaskAndDate(
                                userId, task.getTaskId(), today);
                        if (!(ignored > 0 && done == 0)) {
                            total++;
                            if (done > 0) {
                                completedCount++;
                            }
                        }
                    }
                }
            }
        }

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
            item.put("id", a.getAdjustmentId());
            item.put("reason", a.getReason());
            item.put("intention_tag", a.getIntentionTag());
            item.put("status", a.getStatus());
            item.put("created_at", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
            return item;
        }).toList();
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}