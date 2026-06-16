package com.aethel.service;

import com.aethel.entity.Adjustment;
import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.DailyReportMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportsService {

    private final TodoMapper todoMapper;
    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final AdjustmentMapper adjustmentMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final LLMService llmService;
    private final DailyReportMapper dailyReportMapper;

    public Map<String, Object> getDailyReport(String dateStr) {
        String userId = getCurrentUserId();
        LocalDate date = dateStr != null && !dateStr.isEmpty()
                ? LocalDate.parse(dateStr) : LocalDate.now();

        long focusMinutes = getFocusMinutes(userId, date);
        long streakDays = pomodoroRecordMapper.getLongestStreak(userId);
        Map<String, Object> todoStats = getTodoStats(userId, date);
        long totalTasks = ((Number) todoStats.get("total")).longValue();
        long completedTasks = ((Number) todoStats.get("completed")).longValue();
        double completionRate = totalTasks > 0 ? (double) completedTasks / totalTasks : 0.0;

        List<Map<String, Object>> patterns = getAdjustmentPatterns(userId, 7);
        double adoptionRate = calculateAdoptionRate(userId);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        stats.put("focus_minutes", focusMinutes);
        stats.put("streak_days", streakDays);
        stats.put("adoption_rate", Math.round(adoptionRate * 100.0) / 100.0);

        Map<String, Object> aiInsights = generateAiInsights(completionRate, focusMinutes, patterns);
        List<String> suggestions = generateSuggestions(completionRate, focusMinutes, patterns);

        // v2.0: 检测用户手动变更（无原因的 manual 调整）
        List<String> detectedChanges = detectManualChanges(userId, date);

        // v2.0: 零封监测
        List<Map<String, Object>> zeroDayWarnings = detectZeroDays();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", date.toString());
        data.put("stats", stats);
        data.put("ai_insights", aiInsights);
        data.put("adjustment_patterns", patterns);
        data.put("suggestions", suggestions);
        data.put("detected_changes", detectedChanges);
        data.put("zero_day_warnings", zeroDayWarnings);
        return data;
    }

    /**
     * v2.0: 检测用户近期的手动变更（status=manual 的调整记录）。
     * <p>用于日报中 Agent 提问确认意图：用户改了 Todo/日历/规划，但未填原因。</p>
     */
    private List<String> detectManualChanges(String userId, LocalDate date) {
        List<Adjustment> recent = adjustmentMapper.findRecentByUserId(userId, 20);
        LocalDate weekAgo = date.minusDays(7);

        return recent.stream()
                .filter(a -> "manual".equals(a.getStatus()))
                .filter(a -> a.getCreatedAt() != null
                        && !a.getCreatedAt().toLocalDate().isBefore(weekAgo))
                .map(a -> a.getReason() != null ? a.getReason() : "未记录的手动变更")
                .toList();
    }

    public Map<String, Object> getAdjustmentPatterns(int days) {
        String userId = getCurrentUserId();
        List<Map<String, Object>> patterns = getAdjustmentPatterns(userId, days);
        int total = patterns.stream().mapToInt(p -> ((Number) p.get("count")).intValue()).sum();
        String aiSummary = generateAdjustmentSummary(patterns, total);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total_adjustments", total);
        data.put("patterns", patterns);
        data.put("ai_summary", aiSummary);
        return data;
    }

    private long getFocusMinutes(String userId, LocalDate date) {
        var start = date.atStartOfDay();
        var end = date.plusDays(1).atStartOfDay();
        var records = pomodoroRecordMapper.findByUserIdAndDateRange(userId, start, end);
        return records.stream()
                .filter(r -> "completed".equals(r.getStatus()))
                .mapToInt(r -> r.getDurationSeconds() != null ? r.getDurationSeconds() : 0)
                .sum() / 60;
    }

    private Map<String, Object> getTodoStats(String userId, LocalDate date) {
        var todos = todoMapper.findByFilters(userId, null, null, date);
        long total = todos.size();
        long completed = todos.stream()
                .filter(t -> "completed".equals(t.getStatus())).count();

        // v2.2: 合入 task_completions（daily_recurring 的按天完成记录）
        var completions = taskCompletionMapper.findByUserIdAndDate(userId, date);
        long completionTotal = completions.size();
        long completionDone = completions.stream()
                .filter(c -> Boolean.TRUE.equals(c.getCompleted()))
                .count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total + completionTotal);
        result.put("completed", completed + completionDone);
        return result;
    }

    private List<Map<String, Object>> getAdjustmentPatterns(String userId, int days) {
        List<Adjustment> recent = adjustmentMapper.findRecentByUserId(userId, 50);
        LocalDate cutoff = LocalDate.now().minusDays(days);

        Map<String, List<Adjustment>> grouped = recent.stream()
                .filter(a -> a.getCreatedAt() != null
                        && a.getCreatedAt().toLocalDate().isAfter(cutoff.minusDays(1)))
                .collect(Collectors.groupingBy(
                        a -> a.getIntentionTag() != null ? a.getIntentionTag() : "其他"));

        List<Map<String, Object>> patterns = new ArrayList<>();
        for (var entry : grouped.entrySet()) {
            String tag = entry.getKey();
            List<Adjustment> list = entry.getValue();
            long count = list.size();
            int half = list.size() / 2;
            long firstHalf = half > 0
                    ? list.subList(0, half).stream().filter(a -> "accepted".equals(a.getStatus())).count()
                    : 0;
            long secondHalf = half > 0
                    ? list.subList(half, list.size()).stream().filter(a -> "accepted".equals(a.getStatus())).count()
                    : 0;
            String trend = secondHalf > firstHalf ? "up" : secondHalf < firstHalf ? "down" : "stable";

            Map<String, Object> pattern = new LinkedHashMap<>();
            pattern.put("tag", tag);
            pattern.put("count", count);
            pattern.put("trend", trend);
            pattern.put("description", getPatternDescription(tag));
            patterns.add(pattern);
        }

        patterns.sort((a, b) -> Long.compare(
                ((Number) b.get("count")).longValue(),
                ((Number) a.get("count")).longValue()));
        return patterns;
    }

    private double calculateAdoptionRate(String userId) {
        var recent = adjustmentMapper.findRecentByUserId(userId, 50);
        if (recent.isEmpty()) return 0.0;
        long accepted = recent.stream()
                .filter(a -> "accepted".equals(a.getStatus()) || "manual".equals(a.getStatus()))
                .count();
        return (double) accepted / recent.size();
    }

    private Map<String, Object> generateAiInsights(double completionRate, long focusMinutes,
                                                    List<Map<String, Object>> patterns) {
        String prompt = String.format("""
            基于以下今日学习数据，生成2-3条积极洞察和1-2条风险提示，以JSON格式返回。
            要求返回严格JSON格式，不要有其他文字：
            {
              "strengths": [{"title": "简短标题", "description": "详细说明"}],
              "risks": [{"title": "简短标题", "description": "详细说明"}]
            }

            数据：
            - 任务完成率：%.0f%%
            - 专注时长：%d 分钟
            - 调整模式：%s
            """, completionRate * 100, focusMinutes,
                patterns.stream().map(p -> p.get("tag") + ":" + p.get("count")).collect(Collectors.joining(", ")));

        try {
            String aiResponse = llmService.chat(prompt);
            int start = aiResponse.indexOf('{');
            int end = aiResponse.lastIndexOf('}') + 1;
            if (start >= 0 && end > start) {
                String json = aiResponse.substring(start, end);
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                return mapper.readValue(json, Map.class);
            }
        } catch (Exception e) {
            log.warn("AI 洞察生成失败，使用默认值: {}", e.getMessage());
        }

        List<Map<String, String>> strengths = new ArrayList<>();
        Map<String, String> s1 = new LinkedHashMap<>();
        s1.put("title", "保持节奏");
        s1.put("description", completionRate >= 0.7
                ? "今日任务完成率良好，继续保持！"
                : "建议适当调整每日任务量，保持可持续节奏。");
        strengths.add(s1);

        List<Map<String, String>> risks = new ArrayList<>();
        if (focusMinutes < 60) {
            Map<String, String> r1 = new LinkedHashMap<>();
            r1.put("title", "专注时长不足");
            r1.put("description", "今日专注时长较短，建议增加番茄钟轮次。");
            risks.add(r1);
        }

        Map<String, Object> insights = new LinkedHashMap<>();
        insights.put("strengths", strengths);
        insights.put("risks", risks);
        return insights;
    }

    private List<String> generateSuggestions(double completionRate, long focusMinutes,
                                              List<Map<String, Object>> patterns) {
        List<String> suggestions = new ArrayList<>();

        if (completionRate < 0.5) {
            suggestions.add("今日完成率偏低，建议明日优先完成 P0 任务，减少任务并行。");
        } else if (completionRate >= 0.9) {
            suggestions.add("今日完成率优秀，可适当增加挑战性任务。");
        } else {
            suggestions.add("保持当前节奏，建议将最难的任务安排在精力最充沛的时间段。");
        }

        if (focusMinutes < 60) {
            suggestions.add("建议使用番茄钟工作法，每次专注25分钟，提升专注时长。");
        } else if (focusMinutes > 180) {
            suggestions.add("今日专注时长充足，注意适当休息，避免疲劳。");
        }

        boolean hasTimePressure = patterns.stream().anyMatch(p -> "时间压力".equals(p.get("tag")));
        if (hasTimePressure) {
            suggestions.add("近期因时间压力进行了多次调整，建议重新评估每日总负荷。");
        }

        return suggestions;
    }

    private String generateAdjustmentSummary(List<Map<String, Object>> patterns, int total) {
        if (total == 0) return "本周暂无规划调整记录，学习计划执行稳定。";

        String patternDesc = patterns.stream()
                .map(p -> p.get("tag") + "(" + p.get("count") + "次)")
                .collect(Collectors.joining("、"));
        return String.format("本周共调整了 %d 次规划，涉及 %s。请关注调整趋势，适时优化学习计划。",
                total, patternDesc);
    }

    private String getPatternDescription(String tag) {
        return switch (tag) {
            case "时间压力" -> "因外部事务主动缩减任务量";
            case "进度超前" -> "提前完成阶段目标，申请加速";
            case "目标调整" -> "学习目标或方向发生变更";
            case "其他" -> "其他原因的规划调整";
            default -> tag + "相关的规划调整";
        };
    }

    // ============================================================
    // 版本 2.0 — 跨周期对比（周报/月报）
    // ============================================================

    /**
     * 获取周期报告（周报/月报），含与上一周期的对比数据。
     *
     * @param period "weekly" 或 "monthly"
     * @return 包含本期 stats、上期 stats、对比变化率、趋势描述的报告
     */
    public Map<String, Object> getPeriodReport(String period) {
        String userId = getCurrentUserId();
        LocalDate today = LocalDate.now();

        // 计算本期和上期的日期范围
        LocalDate currentStart, currentEnd, previousStart, previousEnd;
        if ("weekly".equals(period)) {
            currentStart = today.minusDays(6);
            currentEnd = today;
            previousStart = currentStart.minusDays(7);
            previousEnd = currentStart.minusDays(1);
        } else { // monthly
            currentStart = today.minusDays(29);
            currentEnd = today;
            previousStart = currentStart.minusDays(30);
            previousEnd = currentStart.minusDays(1);
        }

        // 本期数据
        Map<String, Object> currentStats = calculatePeriodStats(userId, currentStart, currentEnd);
        // 上期数据
        Map<String, Object> previousStats = calculatePeriodStats(userId, previousStart, previousEnd);

        // 对比变化率
        double currentRate = ((Number) currentStats.get("completion_rate")).doubleValue();
        double previousRate = ((Number) previousStats.get("completion_rate")).doubleValue();
        double rateChange = previousRate > 0 ? (currentRate - previousRate) / previousRate * 100 : 0;

        long curFocus = ((Number) currentStats.get("focus_minutes")).longValue();
        long prevFocus = ((Number) previousStats.get("focus_minutes")).longValue();
        double focusChange = prevFocus > 0 ? (double) (curFocus - prevFocus) / prevFocus * 100 : 0;

        Map<String, Object> comparison = new LinkedHashMap<>();
        comparison.put("completion_rate_change", Math.round(rateChange * 10.0) / 10.0);
        comparison.put("focus_minutes_change", Math.round(focusChange * 10.0) / 10.0);
        comparison.put("trend", rateChange > 5 ? "improving" : rateChange < -5 ? "declining" : "stable");

        // 趋势描述
        String trendDescription;
        if (rateChange > 10) {
            trendDescription = "相比上" + (period.equals("weekly") ? "周" : "月") + "进步明显，保持节奏！";
        } else if (rateChange > 0) {
            trendDescription = "相比上" + (period.equals("weekly") ? "周" : "月") + "略有提升，继续努力。";
        } else if (rateChange > -10) {
            trendDescription = "相比上" + (period.equals("weekly") ? "周" : "月") + "基本持平。";
        } else {
            trendDescription = "相比上" + (period.equals("weekly") ? "周" : "月") + "有所下降，建议回顾调整。";
        }
        comparison.put("description", trendDescription);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("period", period);
        result.put("current_period", Map.of("start", currentStart.toString(), "end", currentEnd.toString()));
        result.put("previous_period", Map.of("start", previousStart.toString(), "end", previousEnd.toString()));
        result.put("current_stats", currentStats);
        result.put("previous_stats", previousStats);
        result.put("comparison", comparison);
        return result;
    }

    /**
     * 计算某时间范围内的聚合统计。
     */
    private Map<String, Object> calculatePeriodStats(String userId, LocalDate start, LocalDate end) {
        var todos = todoMapper.findAllByDateRange(userId, start, end);
        long total = todos.size();
        long completed = todos.stream().filter(t -> "completed".equals(t.getStatus())).count();

        // v2.2: 合入 task_completions
        var completions = taskCompletionMapper.findByUserIdAndDateRange(userId, start, end);
        long completionDone = completions.stream()
                .filter(c -> Boolean.TRUE.equals(c.getCompleted()))
                .count();
        total += completions.size();
        completed += completionDone;

        double completionRate = total > 0 ? (double) completed / total : 0.0;

        long focusMinutes = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            focusMinutes += getFocusMinutes(userId, date);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total_tasks", total);
        stats.put("completed_tasks", completed);
        stats.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        stats.put("focus_minutes", focusMinutes);
        return stats;
    }

    // ============================================================
    // 版本 2.0 — 零封监测（连续 N 天未学习）
    // ============================================================

    /**
     * 检测零封天数：连续 N 天既无 Todo 完成也无番茄钟记录。
     * <p>用于日报中 Agent 主动提问。</p>
     *
     * @return 零封警告列表
     */
    public List<Map<String, Object>> detectZeroDays() {
        String userId = getCurrentUserId();
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> warnings = new ArrayList<>();

        // 检测最近 7 天
        int zeroStreak = 0;
        for (int i = 0; i < 7; i++) {
            LocalDate date = today.minusDays(i);
            var todos = todoMapper.findByFilters(userId, null, null, date);
            boolean hasTodoActivity = todos.stream().anyMatch(t -> "completed".equals(t.getStatus()));

            var start = date.atStartOfDay();
            var end = date.plusDays(1).atStartOfDay();
            var records = pomodoroRecordMapper.findByUserIdAndDateRange(userId, start, end);
            boolean hasPomodoro = !records.isEmpty();

            if (!hasTodoActivity && !hasPomodoro) {
                zeroStreak++;
            } else {
                if (zeroStreak >= 2) {
                    // 连续零日的起始日 = 当前检查日期的后一天（前一个无活动日的开始）
                    // 连续零日的结束日 = 起始日 + (zeroStreak - 1) 天
                    LocalDate streakStart = date.plusDays(1);
                    LocalDate streakEnd = streakStart.plusDays(zeroStreak - 1);
                    Map<String, Object> warning = new LinkedHashMap<>();
                    warning.put("start_date", streakStart.toString());
                    warning.put("end_date", streakEnd.toString());
                    warning.put("streak_days", zeroStreak);
                    warning.put("message", "连续 " + zeroStreak + " 天无学习记录，是否遇到什么困难？");
                    warnings.add(warning);
                }
                zeroStreak = 0;
            }
        }

        // 如果一直连续到最远（7天前）
        if (zeroStreak >= 2) {
            LocalDate streakStart = today.minusDays(6);
            LocalDate streakEnd = streakStart.plusDays(zeroStreak - 1);
            Map<String, Object> warning = new LinkedHashMap<>();
            warning.put("start_date", streakStart.toString());
            warning.put("end_date", streakEnd.toString());
            warning.put("streak_days", zeroStreak);
            warning.put("message", "最近 " + zeroStreak + " 天无学习记录，是否调整了计划？");
            warnings.add(warning);
        }

        return warnings;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    // ============================================================
    // 日报历史（Batch 3）：查看历史日报
    // ============================================================

    /**
     * 获取用户的历史日报列表（按日期倒序）。
     *
     * @param limit 返回条数，默认 30
     * @return 日报列表（含 date / ai_insight / adjustment_summary / created_at）
     */
    public List<Map<String, Object>> getDailyHistory(int limit) {
        String userId = getCurrentUserId();
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            var reports = dailyReportMapper.findRecentByUserId(userId, Math.min(limit, 100));
            for (var r : reports) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("report_id", r.getReportId());
                item.put("report_date", r.getReportDate() != null ? r.getReportDate().toString() : null);
                item.put("ai_insight", r.getAiInsight());
                item.put("adjustment_summary", r.getAdjustmentSummary());
                item.put("status", r.getStatus());
                item.put("created_at", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取日报历史失败: {}", e.getMessage());
        }
        return result;
    }
}