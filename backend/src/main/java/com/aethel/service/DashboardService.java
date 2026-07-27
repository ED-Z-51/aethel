/*
 * ============================================================================
 * DashboardService.java �?仪表盘指标聚合服�?
 * ============================================================================
 *
 * 【功能定位�?
 * 为前端仪表盘页面提供 7 项核心指标的聚合数据�?
 *   �?时间加权完成率（按预计分钟数加权�?
 *   �?各阶段完成进�?
 *   �?精力分配（各科专注时长占比）
 *   �?效率日历�?0 天完成率热力图）
 *   �?阶段甘特图（阶段时间线）
 *   �?各阶段状态（已完�?进行�?待开始）
 *
 * 【数据来源�?
 * 所有数据从底层表实时聚合，不依赖缓存：
 *   plans / plan_phases / plan_tasks       �?规划与阶�?
 *   todos / task_completions               �?完成�?
 *   pomodoro_records                       �?番茄钟专注时�?
 *   TaskAggregationService                 �?任务聚合口径
 *
 * 【答辩要点�?
 * 仪表盘的"效率日历"最初会把没有执行数据的日期也标为红色（0%完成率）�?
 * 导致新用户看到的全是红色。Session 30 修复�?
 *   只显示有 task_completions �?pomodoro_records 的日�?
 *   没有执行数据的日期不显示完成率（has_data=false�?
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.DailyReport;
import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskCompletion;
import com.aethel.mapper.DailyReportMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private final UserDateService userDateService;
    private final DailyReportMapper dailyReportMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Map<String, Object> getMetrics() {
        String userId = getCurrentUserId();
        LocalDate today = userDateService.getToday(userId);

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
        LocalDateTime[] todayRange = userDateService.getTodayRange(userId);
        data.put("focus_minutes", pomodoroRecordMapper.sumTodayDuration(userId, todayRange[0], todayRange[1]) / 60);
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
        Plan plan = plans.get(0);
        String currentVersion = plan.getVersion();
        // 只取当前规划版本的阶段，找当前进行中的阶�?
        LocalDate today = userDateService.getToday(userId);
        PlanPhase current = null;
        for (PlanPhase p : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            if (currentVersion != null && !currentVersion.equals(p.getPlanVersion())) {
                continue;
            }
            // 找进行中的阶段（未完成且日期在范围内�?
            if (p.getEndDate() != null && !p.getEndDate().isBefore(today)) {
                if (current == null || (p.getStartDate() != null && p.getStartDate().isBefore(
                        current.getStartDate() != null ? current.getStartDate() : today))) {
                    current = p;
                }
            }
        }
        if (current == null) {
            return Map.of("name", "", "progress", 0, "start", "", "end", "");
        }

        // 实时计算进度：基�?phase_goal + milestone 的完成率
        List<PlanTask> tasks = planTaskMapper.findByPhaseId(current.getPhaseId());
        long goalTotal = 0, goalDone = 0;
        long msTotal = 0, msDone = 0;
        for (PlanTask t : tasks) {
            String cat = t.getTaskCategory();
            if ("phase_goal".equals(cat)) { goalTotal++; if (Boolean.TRUE.equals(t.getCompleted())) goalDone++; }
            else if ("milestone".equals(cat)) { msTotal++; if (Boolean.TRUE.equals(t.getCompleted())) msDone++; }
        }
        long total = goalTotal + msTotal;
        double realProgress = total > 0 ? (double)(goalDone + msDone) / total : 0.0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", current.getName() != null ? current.getName() : "");
        result.put("progress", realProgress);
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
        LocalDate today = userDateService.getToday(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (PlanPhase phase : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            // 当前版本阶段：始终显�?
            if (currentVersion != null && currentVersion.equals(phase.getPlanVersion())) {
                result.add(toPhaseMap(phase));
                continue;
            }
            // 旧版本阶段：仅当 end_date 已过（自然完成）时显�?
            if (phase.getEndDate() != null && phase.getEndDate().isBefore(today)) {
                result.add(toPhaseMap(phase));
            }
        }
        return result;
    }

    private Map<String, Object> toPhaseMap(PlanPhase phase) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("name", phase.getName() != null ? phase.getName() : "");
        item.put("progress", phase.getProgress() != null ? phase.getProgress().doubleValue() : 0.0);
        item.put("start", phase.getStartDate() != null ? phase.getStartDate().toString() : "");
        item.put("end", phase.getEndDate() != null ? phase.getEndDate().toString() : "");
        return item;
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
            // 批量查询日期范围内的日报，用于过去日期的固定完成率
            Map<LocalDate, Double> reportRates = getDailyReportRates(userId, start, today);

            for (LocalDate date = start; !date.isAfter(today); date = date.plusDays(1)) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", date.toString());
                boolean hasData = activeDates.contains(date);
                item.put("has_data", hasData);

                if (hasData) {
                    double rate;
                    if (date.isBefore(today) && reportRates.containsKey(date)) {
                        // 过去日期且有日报：使用日报保存的快照完成率（固定）
                        rate = reportRates.get(date);
                    } else {
                        // 今天或没有日报的过去日期：使用实时聚合
                        TaskAggregationService.DailyTaskSnapshot snapshot =
                                taskAggregationService.getDailySnapshot(userId, date);
                        rate = snapshot.getCompletionRate();
                    }
                    item.put("rate", Math.round(rate * 100.0) / 100.0);
                }
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取效率日历失败: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 从 daily_reports 表中读取过去日期的完成率快照。
     * 日报 finalize 时保存的 content.json_data.completion_rate 是时间加权完成率，
     * 以此作为效率日历过去日期的固定值，不受后续任务调整影响。
     */
    // 优先匹配 "时间加权完成率：62.9%" "时间加权完成率 | 62.9%" "时间加权完成率** | | | **62.9%**"
    private static final Pattern TIME_WEIGHTED_RATE_PATTERN =
            Pattern.compile("时间加权完成率[^0-9]*(\\d+\\.?\\d*)\\s*%");
    // 兜底匹配 "完成率：50.8%" 或 "完成率 | 50.8%"（取最后一个匹配，即总完成率而非单个任务）
    private static final Pattern GENERIC_RATE_PATTERN =
            Pattern.compile("完成率[^0-9]*(\\d+\\.?\\d*)\\s*%");

    private Map<LocalDate, Double> getDailyReportRates(String userId, LocalDate start, LocalDate today) {
        Map<LocalDate, Double> rates = new LinkedHashMap<>();
        try {
            List<DailyReport> reports = dailyReportMapper.findRecentByUserId(userId, 90);
            for (DailyReport report : reports) {
                if (report.getReportDate() == null || report.getContent() == null) continue;
                // 只取今天之前的日报
                if (!report.getReportDate().isBefore(today)) continue;
                // 只取 final 状态的日报
                if (!"final".equals(report.getStatus())) continue;
                Double rate = extractCompletionRate(report.getContent());
                if (rate != null) {
                    rates.put(report.getReportDate(), rate);
                }
            }
        } catch (Exception e) {
            log.warn("读取日报完成率快照失败: {}", e.getMessage());
        }
        return rates;
    }

    /**
     * 从日报 content JSON 中提取完成率（0-1 范围）。
     * 优先：json_data.completion_rate（结构化数据，100%精确）
     * 次优：reply 文本中匹配"时间加权完成率"（精确到总完成率）
     * 兜底：reply 文本中取最后一个"完成率X%"（排除单个任务的完成率）
     */
    private Double extractCompletionRate(String content) {
        try {
            JsonNode root = objectMapper.readTree(content);
            JsonNode jsonData = root.get("json_data");
            // 优先：json_data.completion_rate（可能是百分比如 50 或小数如 0.5）
            if (jsonData != null && jsonData.has("completion_rate")) {
                double rate = jsonData.get("completion_rate").asDouble();
                if (rate >= 0 && rate <= 100) {
                    return rate > 1.0 ? rate / 100.0 : rate;
                }
            }
            // 从 reply 文本中正则提取
            JsonNode replyNode = root.get("reply");
            if (replyNode != null && !replyNode.asText().isBlank()) {
                String reply = replyNode.asText();

                // 次优：先匹配"时间加权完成率"（精确到总完成率，排除单个任务）
                Matcher twMatcher = TIME_WEIGHTED_RATE_PATTERN.matcher(reply);
                if (twMatcher.find()) {
                    double rate = Double.parseDouble(twMatcher.group(1));
                    if (rate >= 0 && rate <= 100) {
                        return rate / 100.0;
                    }
                }

                // 兜底：取最后一个"完成率X%"（排除表头，排除单个任务，只取最后一个即总完成率）
                Matcher genMatcher = GENERIC_RATE_PATTERN.matcher(reply);
                double lastRate = -1;
                while (genMatcher.find()) {
                    lastRate = Double.parseDouble(genMatcher.group(1));
                }
                if (lastRate >= 0 && lastRate <= 100) {
                    return lastRate / 100.0;
                }
            }
        } catch (Exception ignored) {
            // 单条解析失败不影响其他
        }
        return null;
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

