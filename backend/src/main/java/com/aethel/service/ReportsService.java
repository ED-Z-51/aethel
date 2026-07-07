/*
 * ============================================================================
 * ReportsService.java — 数据报告服务
 * ============================================================================
 *
 * 【功能定位】
 * 为前端报告页提供数据：
 *   ① 日报：当日完成率 + 番茄钟总时长 + AI 洞察
 *   ② 周报/月报：跨周期聚合 + AI 趋势分析
 *   ③ 零封监测：检测连续 N 天无执行记录
 *   ④ 日报历史：已保存的日报列表
 *
 * 【答辩要点——日报数据来源】
 * 日报不读历史日报存档，而是从原始数据实时聚合：
 *   task_completions + todos + pomodoro_records
 * 这样日报永远反映最新数据，不依赖历史存档是否完整。
 *
 * AI 洞察是锦上添花——即使 LLM 超时，
 * 也返回原始数据的聚合结果（buildFallbackDailyReport）。
 *
 * 【零封监测逻辑】
 * 扫描从用户注册日到今天的日期范围，
 * 检测连续 ≥ 2 天既无 task_completions 也无 pomodoro_records 的日期段。
 * 修复（Session 35）：从 account creation 开始扫描，避免新用户误报。
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.User;
import com.aethel.mapper.DailyReportMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.UserMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportsService {

    private final PomodoroRecordMapper pomodoroRecordMapper;
    private final LLMService llmService;
    private final DailyReportMapper dailyReportMapper;
    private final TaskAggregationService taskAggregationService;
    private final UserDateService userDateService;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Map<String, Object> getDailyReport(String dateStr) {
        String userId = getCurrentUserId();
        LocalDate date = dateStr != null && !dateStr.isEmpty()
                ? LocalDate.parse(dateStr) : userDateService.getToday(userId);

        long focusMinutes = getFocusMinutes(userId, date);
        long streakDays = pomodoroRecordMapper.getLongestStreak(userId);
        Map<String, Object> todoStats = getTodoStats(userId, date);
        long totalTasks = ((Number) todoStats.get("total")).longValue();
        long completedTasks = ((Number) todoStats.get("completed")).longValue();
        long totalEstimated = ((Number) todoStats.getOrDefault("total_estimated", 0)).longValue();
        long completedEstimated = ((Number) todoStats.getOrDefault("completed_estimated", 0)).longValue();
        double completionRate = totalEstimated > 0
                ? (double) completedEstimated / totalEstimated
                : (totalTasks > 0 ? (double) completedTasks / totalTasks : 0.0);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        stats.put("focus_minutes", focusMinutes);
        stats.put("streak_days", streakDays);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", date.toString());
        data.put("stats", stats);
        data.put("ai_insights", generateAiInsights(completionRate, focusMinutes));
        data.put("suggestions", generateSuggestions(completionRate, focusMinutes));
        data.put("zero_day_warnings", detectZeroDays());
        return data;
    }

    private long getFocusMinutes(String userId, LocalDate date) {
        var records = pomodoroRecordMapper.findByUserIdAndDateRange(
                userId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
        return records.stream()
                .filter(r -> "completed".equals(r.getStatus()))
                .mapToInt(r -> r.getDurationSeconds() != null ? r.getDurationSeconds() : 0)
                .sum() / 60;
    }

    private Map<String, Object> getTodoStats(String userId, LocalDate date) {
        return taskAggregationService.getDailySnapshot(userId, date).toSummaryMap();
    }

    private Map<String, Object> generateAiInsights(double completionRate, long focusMinutes) {
        String prompt = String.format("""
            基于今日数据生成 1-3 条优势洞察和 1-2 条风险提示，仅返回 JSON：
            {
              "strengths": [{"title": "标题", "description": "说明"}],
              "risks": [{"title": "标题", "description": "说明"}]
            }

            任务完成率：%.0f%%
            专注时长：%d 分钟
            """, completionRate * 100, focusMinutes);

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
        strengths.add(Map.of(
                "title", completionRate >= 0.7 ? "节奏稳定" : "仍有记录",
                "description", completionRate >= 0.7
                        ? "今日任务完成率较好，可以继续保持当前安排。"
                        : "今日仍保留了执行数据，可据此调整明日任务量。"));

        List<Map<String, String>> risks = new ArrayList<>();
        if (focusMinutes < 60) {
            risks.add(Map.of("title", "专注时长不足", "description", "今日专注时长偏短，建议明日先安排一个短番茄钟启动。"));
        }

        Map<String, Object> insights = new LinkedHashMap<>();
        insights.put("strengths", strengths);
        insights.put("risks", risks);
        return insights;
    }

    private List<String> generateSuggestions(double completionRate, long focusMinutes) {
        List<String> suggestions = new ArrayList<>();
        if (completionRate < 0.5) {
            suggestions.add("今日完成率偏低，建议明日优先保留 P0 任务，减少并行任务。");
        } else if (completionRate >= 0.9) {
            suggestions.add("今日完成率优秀，可以适当增加一点挑战性任务。");
        } else {
            suggestions.add("保持当前节奏，把最难的任务安排在精力最好的时间段。");
        }
        if (focusMinutes < 60) {
            suggestions.add("建议使用番茄钟工作法，先完成一个 25 分钟专注块。");
        } else if (focusMinutes > 180) {
            suggestions.add("今日专注时长充足，注意休息，避免疲劳累积。");
        }
        return suggestions;
    }

    public Map<String, Object> getPeriodReport(String period) {
        String userId = getCurrentUserId();
        LocalDate today = userDateService.getToday(userId);

        LocalDate currentStart;
        LocalDate currentEnd;
        LocalDate previousStart;
        LocalDate previousEnd;
        if ("weekly".equals(period)) {
            currentStart = today.minusDays(6);
            currentEnd = today;
            previousStart = currentStart.minusDays(7);
            previousEnd = currentStart.minusDays(1);
        } else {
            currentStart = today.minusDays(29);
            currentEnd = today;
            previousStart = currentStart.minusDays(30);
            previousEnd = currentStart.minusDays(1);
        }

        Map<String, Object> currentStats = calculatePeriodStats(userId, currentStart, currentEnd);
        Map<String, Object> previousStats = calculatePeriodStats(userId, previousStart, previousEnd);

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
        comparison.put("description", buildTrendDescription(rateChange, period));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("period", period);
        result.put("current_period", Map.of("start", currentStart.toString(), "end", currentEnd.toString()));
        result.put("previous_period", Map.of("start", previousStart.toString(), "end", previousEnd.toString()));
        result.put("current_stats", currentStats);
        result.put("previous_stats", previousStats);
        result.put("comparison", comparison);
        return result;
    }

    private Map<String, Object> calculatePeriodStats(String userId, LocalDate start, LocalDate end) {
        long total = 0;
        long completed = 0;
        long totalEstimated = 0;
        long completedEstimated = 0;
        long focusMinutes = 0;

        for (TaskAggregationService.DailyTaskSnapshot snapshot :
                taskAggregationService.getDailySnapshots(userId, start, end)) {
            total += snapshot.getTotal();
            completed += snapshot.getCompleted();
            totalEstimated += snapshot.getTotalEstimated();
            completedEstimated += snapshot.getCompletedEstimated();
            focusMinutes += getFocusMinutes(userId, snapshot.getDate());
        }

        double completionRate = totalEstimated > 0
                ? (double) completedEstimated / totalEstimated
                : (total > 0 ? (double) completed / total : 0.0);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total_tasks", total);
        stats.put("completed_tasks", completed);
        stats.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        stats.put("focus_minutes", focusMinutes);
        return stats;
    }

    private String buildTrendDescription(double rateChange, String period) {
        String label = "weekly".equals(period) ? "周" : "月";
        if (rateChange > 10) {
            return "相比上一" + label + "进步明显，继续保持。";
        }
        if (rateChange > 0) {
            return "相比上一" + label + "略有提升。";
        }
        if (rateChange > -10) {
            return "相比上一" + label + "基本持平。";
        }
        return "相比上一" + label + "有所下降，建议回顾任务安排。";
    }

    public List<Map<String, Object>> detectZeroDays() {
        String userId = getCurrentUserId();
        LocalDate today = userDateService.getToday(userId);
        LocalDate scanStart = today.minusDays(6);
        User user = userMapper.selectById(userId);
        if (user != null && user.getCreatedAt() != null) {
            LocalDate accountStart = user.getCreatedAt().toLocalDate();
            if (accountStart.isAfter(scanStart)) {
                scanStart = accountStart;
            }
        }
        List<Map<String, Object>> warnings = new ArrayList<>();
        int zeroStreak = 0;

        for (LocalDate date = today; !date.isBefore(scanStart); date = date.minusDays(1)) {
            boolean hasTaskActivity = taskAggregationService.getDailySnapshot(userId, date).getCompleted() > 0;
            boolean hasPomodoro = !pomodoroRecordMapper.findByUserIdAndDateRange(
                    userId, date.atStartOfDay(), date.plusDays(1).atStartOfDay()).isEmpty();

            if (!hasTaskActivity && !hasPomodoro) {
                zeroStreak++;
            } else {
                addZeroWarningIfNeeded(warnings, date.plusDays(1), zeroStreak);
                zeroStreak = 0;
            }
        }
        if (zeroStreak >= 2) {
            addZeroWarningIfNeeded(warnings, scanStart, zeroStreak);
        }
        return warnings;
    }

    private void addZeroWarningIfNeeded(List<Map<String, Object>> warnings, LocalDate start, int zeroStreak) {
        if (zeroStreak < 2) {
            return;
        }
        LocalDate end = start.plusDays(zeroStreak - 1);
        Map<String, Object> warning = new LinkedHashMap<>();
        warning.put("start_date", start.toString());
        warning.put("end_date", end.toString());
        warning.put("streak_days", zeroStreak);
        warning.put("message", "连续 " + zeroStreak + " 天无学习记录，是否遇到了困难？");
        warnings.add(warning);
    }

    public List<Map<String, Object>> getDailyHistory(int limit) {
        String userId = getCurrentUserId();
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            var reports = dailyReportMapper.findRecentByUserId(userId, Math.min(limit, 100));
            for (var report : reports) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("report_id", report.getReportId());
                item.put("report_date", report.getReportDate() != null ? report.getReportDate().toString() : null);
                item.put("full_report", extractFullDailyReport(report.getContent()));
                item.put("content", report.getContent());
                item.put("ai_insight", report.getAiInsight());
                item.put("adjustment_summary", report.getAdjustmentSummary());
                item.put("status", report.getStatus());
                item.put("created_at", report.getCreatedAt() != null ? report.getCreatedAt().toString() : null);
                result.add(item);
            }
        } catch (Exception e) {
            log.warn("获取日报历史失败: {}", e.getMessage());
        }
        return result;
    }

    private String extractFullDailyReport(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(content);
            JsonNode reply = root.get("reply");
            if (reply != null && !reply.asText("").isBlank()) {
                return reply.asText();
            }
        } catch (Exception ignored) {
        }
        return content;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
