/*
 * ============================================================================
 * DashboardService.java — 仪表盘指标聚合服务
 * ============================================================================
 *
 * 【功能定位】
 * 为前端仪表盘页面提供 7 项核心指标的聚合数据：
 *   ① 时间加权完成率（按预计分钟数加权）
 *   ② 各阶段完成进度
 *   ③ 精力分配（各科专注时长占比）
 *   ④ 效率日历（60 天完成率热力图）
 *   ⑤ 阶段甘特图（阶段时间线）
 *   ⑥ 各阶段状态（已完成/进行中/待开始）
 *
 * 【数据来源】
 * 所有数据从底层表实时聚合，不依赖缓存：
 *   plans / plan_phases / plan_tasks       → 规划与阶段
 *   todos / task_completions               → 完成率
 *   pomodoro_records                       → 番茄钟专注时长
 *   TaskAggregationService                 → 任务聚合口径
 *
 * 【答辩要点】
 * 仪表盘的"效率日历"最初会把没有执行数据的日期也标为红色（0%完成率），
 * 导致新用户看到的全是红色。Session 30 修复：
 *   只显示有 task_completions 或 pomodoro_records 的日期
 *   没有执行数据的日期不显示完成率（has_data=false）
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final TaskAggregationService taskAggregationService;

    public Map<String, Object> getMetrics() {
        String userId = getCurrentUserId();
        LocalDate today = LocalDate.now();

        Map<String, Object> todayTasks = getTodayTasks(userId, today);
        long total = ((Number) todayTasks.get("total")).longValue();
        long completed = ((Number) todayTasks.get("completed")).longValue();
        long totalEstimated = ((Number) todayTasks.getOrDefault("total_estimated", 0)).longValue();
        long completedEstimated = ((Number) todayTasks.getOrDefault("completed_estimated", 0)).longValue();
        double completionRate = totalEstimated > 0
                ? (double) completedEstimated / totalEstimated
                : (total > 0 ? (double) completed / total : 0.0);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("today_tasks", todayTasks);
        data.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        data.put("focus_minutes", pomodoroRecordMapper.sumTodayDuration(userId) / 60);
        data.put("streak_days", pomodoroRecordMapper.getLongestStreak(userId));
        data.put("weekly_trend", getWeeklyTrend(userId, today));
        data.put("phase_progress", getPhaseProgress(userId));
        data.put("phases", getAllPhases(userId));
        data.put("tags_distribution", getTagsDistribution(userId, today));
        data.put("daily_completion", getDailyCompletion30d(userId, today));
        return data;
    }

    private Map<String, Object> getTodayTasks(String userId, LocalDate today) {
        return taskAggregationService.getDailySnapshot(userId, today).toSummaryMap();
    }

    private List<Map<String, Object>> getWeeklyTrend(String userId, LocalDate today) {
        LocalDate start = today.minusDays(6);
        List<Map<String, Object>> trend = new ArrayList<>();
        for (TaskAggregationService.DailyTaskSnapshot snapshot :
                taskAggregationService.getDailySnapshots(userId, start, today)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", snapshot.getDate().toString());
            item.put("rate", Math.round(snapshot.getCompletionRate() * 100.0) / 100.0);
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
        PlanPhase current = phases.stream()
                .filter(p -> p.getProgress() == null || p.getProgress().compareTo(BigDecimal.ONE) < 0)
                .findFirst()
                .orElse(phases.isEmpty() ? null : phases.get(phases.size() - 1));
        if (current == null) {
            return Map.of("name", "", "progress", 0, "start", "", "end", "");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", current.getName() != null ? current.getName() : "");
        result.put("progress", current.getProgress() != null ? current.getProgress().doubleValue() : 0.0);
        result.put("start", current.getStartDate() != null ? current.getStartDate().toString() : "");
        result.put("end", current.getEndDate() != null ? current.getEndDate().toString() : "");
        return result;
    }

    private List<Map<String, Object>> getAllPhases(String userId) {
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return List.of();
        }
        Plan plan = plans.get(0);
        String currentVersion = plan.getVersion();
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlanPhase phase : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            // 只返回当前规划版本的阶段
            if (currentVersion != null && !currentVersion.equals(phase.getPlanVersion())) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", phase.getName() != null ? phase.getName() : "");
            item.put("progress", phase.getProgress() != null ? phase.getProgress().doubleValue() : 0.0);
            item.put("start", phase.getStartDate() != null ? phase.getStartDate().toString() : "");
            item.put("end", phase.getEndDate() != null ? phase.getEndDate().toString() : "");
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> getTagsDistribution(String userId, LocalDate today) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            LocalDateTime phaseStart = today.minusDays(7).atStartOfDay();
            LocalDateTime phaseEnd = today.plusDays(1).atStartOfDay();
            List<String> activeTaskNames = new ArrayList<>();
            List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
            if (!plans.isEmpty()) {
                List<PlanPhase> activePhases = planPhaseMapper.findActivePhasesByDate(plans.get(0).getPlanId(), today);
                if (!activePhases.isEmpty()) {
                    PlanPhase active = activePhases.get(0);
                    if (active.getStartDate() != null && active.getEndDate() != null) {
                        phaseStart = active.getStartDate().atStartOfDay();
                        phaseEnd = active.getEndDate().plusDays(1).atStartOfDay();
                    }
                    for (PlanTask task : planTaskMapper.findByPhaseId(active.getPhaseId())) {
                        if (task.getTitle() != null && !task.getTitle().isBlank()) {
                            activeTaskNames.add(task.getTitle());
                        }
                    }
                }
            }

            Map<String, Long> countMap = new LinkedHashMap<>();
            for (var record : pomodoroRecordMapper.findByUserIdAndDateRange(userId, phaseStart, phaseEnd)) {
                if (!"completed".equals(record.getStatus())) {
                    continue;
                }
                String rawName = record.getTaskName();
                String name = (rawName == null || rawName.isBlank()) ? "其他" : rawName;
                boolean inActivePlan = activeTaskNames.isEmpty() || activeTaskNames.contains(name);
                countMap.merge(inActivePlan ? name : "其他", 1L, Long::sum);
            }
            countMap.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .forEach(entry -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("name", entry.getKey());
                        item.put("value", entry.getValue().intValue());
                        result.add(item);
                    });
        } catch (Exception e) {
            log.warn("获取精力分配失败: {}", e.getMessage());
        }
        return result;
    }

    private List<Map<String, Object>> getDailyCompletion30d(String userId, LocalDate today) {
        LocalDate start = today.minusDays(60);
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            Set<LocalDate> activeDates = getExecutionDates(userId, start, today);
            for (TaskAggregationService.DailyTaskSnapshot snapshot :
                    taskAggregationService.getDailySnapshots(userId, start, today)) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", snapshot.getDate().toString());
                boolean hasData = activeDates.contains(snapshot.getDate());
                item.put("has_data", hasData);
                if (hasData) {
                    item.put("rate", Math.round(snapshot.getCompletionRate() * 100.0) / 100.0);
                }
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取效率日历失败: {}", e.getMessage());
        }
        return result;
    }

    private Set<LocalDate> getExecutionDates(String userId, LocalDate start, LocalDate today) {
        Set<LocalDate> dates = new HashSet<>();
        for (TaskCompletion completion : taskCompletionMapper.findByUserIdAndDateRange(userId, start, today)) {
            if (completion.getCompletionDate() != null) {
                dates.add(completion.getCompletionDate());
            }
        }
        for (PomodoroRecordMapper.DailyStats stats :
                pomodoroRecordMapper.getDailyStats(userId, start.atStartOfDay(), today.plusDays(1).atStartOfDay())) {
            if (stats.getDate() != null) {
                dates.add(stats.getDate());
            }
        }
        return dates;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
