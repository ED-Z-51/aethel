package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final TodoMapper todoMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;

    public Map<String, Object> getMetrics() {
        String userId = getCurrentUserId();
        LocalDate today = LocalDate.now();

        Map<String, Object> todayTasks = getTodayTasks(userId, today);
        long total = ((Number) todayTasks.get("total")).longValue();
        long completed = ((Number) todayTasks.get("completed")).longValue();
        long totalEstimated = ((Number) todayTasks.getOrDefault("total_estimated", 0)).longValue();
        long completedEstimated = ((Number) todayTasks.getOrDefault("completed_estimated", 0)).longValue();
        // 时间加权完成率：sum(已完成预计时长) / sum(总预计时长)，总时长=0时回退到按个数计算
        double completionRate = totalEstimated > 0
                ? (double) completedEstimated / totalEstimated
                : (total > 0 ? (double) completed / total : 0.0);
        long focusMinutes = pomodoroRecordMapper.sumTodayDuration(userId) / 60;
        long streakDays = pomodoroRecordMapper.getLongestStreak(userId);
        List<Map<String, Object>> weeklyTrend = getWeeklyTrend(userId, today);
        Map<String, Object> phaseProgress = getPhaseProgress(userId);
        List<Map<String, Object>> allPhases = getAllPhases(userId);
        List<Map<String, Object>> tagsDistribution = getTagsDistribution(userId, today);
        List<Map<String, Object>> dailyCompletion30d = getDailyCompletion30d(userId, today);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("today_tasks", todayTasks);
        data.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        data.put("focus_minutes", focusMinutes);
        data.put("streak_days", streakDays);
        data.put("weekly_trend", weeklyTrend);
        data.put("phase_progress", phaseProgress);
        data.put("phases", allPhases);
        data.put("tags_distribution", tagsDistribution);
        data.put("daily_completion", dailyCompletion30d);
        return data;
    }

    private Map<String, Object> getTodayTasks(String userId, LocalDate today) {
        // 1. 手动 Todo（番茄钟在勾选完成之前→用实际，之后→用预计）
        List<com.aethel.entity.Todo> todos = todoMapper.findByFilters(userId, null, null, today);
        long manualTotal = todos.size();
        long manualCompleted = todos.stream()
                .filter(t -> "completed".equals(t.getStatus())).count();
        long manualEstimated = todos.stream()
                .mapToLong(t -> t.getEstimatedMinutes() != null ? t.getEstimatedMinutes() : 0).sum();
        long manualCompletedEstimated = 0;
        for (var t : todos) {
            if (!"completed".equals(t.getStatus())) continue;
            long est = t.getEstimatedMinutes() != null ? t.getEstimatedMinutes() : 0;
            if (t.getCompletedAt() != null) {
                String taskId = t.getTodoId() != null ? t.getTodoId() : t.getPlanTaskId();
                java.time.LocalDateTime firstPomo = taskId != null ? pomodoroRecordMapper.findFirstPomodoroByTaskAndDate(userId, taskId, today) : null;
                if (firstPomo != null && firstPomo.isBefore(t.getCompletedAt())) {
                    long actualMin = pomodoroRecordMapper.sumDurationByTaskAndDate(userId, taskId, today) / 60;
                    manualCompletedEstimated += Math.min(actualMin, est);
                } else {
                    manualCompletedEstimated += est;
                }
            } else {
                manualCompletedEstimated += est;
            }
        }

        // 2. 每日重复任务（番茄钟在勾选完成之前→用实际，之后→用预计）
        long dailyTotal = 0;
        long dailyCompleted = 0;
        long dailyEstimated = 0;
        long dailyCompletedEstimated = 0;
        try {
            List<Plan> activePlans = planMapper.findByUserIdAndStatus(userId, "active");
            for (Plan plan : activePlans) {
                List<PlanPhase> phases = planPhaseMapper.findActivePhasesByDate(plan.getPlanId(), today);
                for (PlanPhase phase : phases) {
                    List<PlanTask> dailyTasks = planTaskMapper.findByPhaseIdAndCategory(phase.getPhaseId(), "daily_recurring");
                    for (PlanTask task : dailyTasks) {
                        int ignored = taskCompletionMapper.countAnyByUserAndTaskAndDate(userId, task.getTaskId(), today);
                        if (ignored > 0 && taskCompletionMapper.countCompletedByUserAndTaskAndDate(userId, task.getTaskId(), today) == 0) continue;
                        dailyTotal++;
                        long est = task.getEstimatedMinutes() != null ? task.getEstimatedMinutes() : 0;
                        dailyEstimated += est;
                        if (taskCompletionMapper.countCompletedByUserAndTaskAndDate(userId, task.getTaskId(), today) > 0) {
                            dailyCompleted++;
                            var tc = taskCompletionMapper.findByUserAndTaskAndDate(userId, task.getTaskId(), today);
                            if (tc != null && tc.getCompletedAt() != null) {
                                java.time.LocalDateTime firstPomo = pomodoroRecordMapper.findFirstPomodoroByTaskAndDate(userId, task.getTaskId(), today);
                                if (firstPomo != null && firstPomo.isBefore(tc.getCompletedAt())) {
                                    long actualMin = pomodoroRecordMapper.sumDurationByTaskAndDate(userId, task.getTaskId(), today) / 60;
                                    dailyCompletedEstimated += Math.min(actualMin, est);
                                } else {
                                    dailyCompletedEstimated += est;
                                }
                            } else {
                                dailyCompletedEstimated += est;
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("获取每日重复任务失败: {}", e.getMessage());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", manualTotal + dailyTotal);
        result.put("completed", manualCompleted + dailyCompleted);
        result.put("total_estimated", manualEstimated + dailyEstimated);
        result.put("completed_estimated", manualCompletedEstimated + dailyCompletedEstimated);
        return result;
    }

    private List<Map<String, Object>> getWeeklyTrend(String userId, LocalDate today) {
        LocalDate weekAgo = today.minusDays(6);
        // Todo 每日汇总
        var summaries = todoMapper.getDailySummary(userId, weekAgo, today);
        Map<LocalDate, Long> completedMap = new HashMap<>();
        Map<LocalDate, Long> totalMap = new HashMap<>();
        for (var s : summaries) {
            completedMap.put(s.getD(), s.completed);
            totalMap.put(s.getD(), s.total);
        }

        // 合入 daily_recurring 任务的完成记录
        try {
            List<com.aethel.entity.TaskCompletion> weekCompletions = taskCompletionMapper.findByUserIdAndDateRange(userId, weekAgo, today);
            for (var tc : weekCompletions) {
                LocalDate d = tc.getCompletionDate();
                long add = Boolean.TRUE.equals(tc.getCompleted()) ? 1 : 0;
                completedMap.merge(d, add, Long::sum);
                // 忽略的 daily_recurring 任务不计入 total（跟 getTodayTasks 逻辑一致）
            }
        } catch (Exception e) {
            log.warn("获取周完成记录失败: {}", e.getMessage());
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

    private List<Map<String, Object>> getAllPhases(String userId) {
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) return List.of();
        List<PlanPhase> phases = planPhaseMapper.findByPlanId(plans.get(0).getPlanId());
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlanPhase p : phases) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", p.getName() != null ? p.getName() : "");
            item.put("progress", p.getProgress() != null ? p.getProgress().doubleValue() : 0.0);
            item.put("start", p.getStartDate() != null ? p.getStartDate().toString() : "");
            item.put("end", p.getEndDate() != null ? p.getEndDate().toString() : "");
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> getTagsDistribution(String userId, LocalDate today) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            // 取当前活跃阶段的日期范围
            LocalDateTime phaseStart = null;
            LocalDateTime phaseEnd = null;
            List<String> phaseTaskNames = new ArrayList<>();
            List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
            if (!plans.isEmpty()) {
                List<PlanPhase> phases = planPhaseMapper.findActivePhasesByDate(plans.get(0).getPlanId(), today);
                if (!phases.isEmpty()) {
                    PlanPhase active = phases.get(0);
                    if (active.getStartDate() != null && active.getEndDate() != null) {
                        phaseStart = active.getStartDate().atStartOfDay();
                        phaseEnd = active.getEndDate().plusDays(1).atStartOfDay();
                    }
                    // 收集该阶段的每日任务名，作为饼图的分组基准
                    List<PlanTask> dailyTasks = planTaskMapper.findByPhaseIdAndCategory(active.getPhaseId(), "daily_recurring");
                    for (PlanTask t : dailyTasks) {
                        if (t.getTitle() != null && !t.getTitle().isBlank()) {
                            phaseTaskNames.add(t.getTitle());
                        }
                    }
                }
            }
            if (phaseStart == null || phaseEnd == null) {
                phaseStart = today.minusDays(7).atStartOfDay();
                phaseEnd = today.plusDays(1).atStartOfDay();
            }
            // 统计当前阶段日期范围内的番茄钟，按 task_name 分组
            var records = pomodoroRecordMapper.findByUserIdAndDateRange(userId, phaseStart, phaseEnd);
            Map<String, Long> countMap = new LinkedHashMap<>();
            for (var r : records) {
                if (!"completed".equals(r.getStatus())) continue;
                String rawName = r.getTaskName();
                String name = (rawName == null || rawName.isBlank()) ? "其他" : rawName;
                // 只统计在当前阶段每日任务名范围内的，其余归入"其他"
                String finalName = name;
                boolean isPhaseTask = phaseTaskNames.isEmpty() || phaseTaskNames.stream().anyMatch(tn -> tn.equals(finalName));
                String key = isPhaseTask ? name : "其他";
                countMap.merge(key, 1L, Long::sum);
            }
            // 按次数排序输出
            List<Map.Entry<String, Long>> sorted = countMap.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .toList();
            for (var entry : sorted) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("name", entry.getKey());
                item.put("value", entry.getValue().intValue());
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取精力分配失败: {}", e.getMessage());
        }
        return result;
    }

    private List<Map<String, Object>> getDailyCompletion30d(String userId, LocalDate today) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            LocalDate start = today.minusDays(60);
            int totalDays = (int) today.toEpochDay() - (int) start.toEpochDay() + 1;
            for (long i = 0; i < totalDays; i++) {
                LocalDate date = start.plusDays(i);
                Map<String, Object> dayTasks = getTodayTasks(userId, date);
                long totalEst = ((Number) dayTasks.getOrDefault("total_estimated", 0)).longValue();
                long completedEst = ((Number) dayTasks.getOrDefault("completed_estimated", 0)).longValue();
                double rate = totalEst > 0 ? (double) completedEst / totalEst : -1.0;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", date.toString());
                item.put("rate", Math.round(rate * 100.0) / 100.0);
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取效率日历失败: {}", e.getMessage());
        }
        return result;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}