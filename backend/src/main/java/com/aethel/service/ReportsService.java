package com.aethel.service;

import com.aethel.entity.Adjustment;
import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.PomodoroRecordMapper;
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
    private final LLMService llmService;

    /**
     * 获取报告（支持 daily / weekly / monthly 三种粒度）。
     */
    public Map<String, Object> getReport(String dateStr, String period) {
        String userId = getCurrentUserId();
        LocalDate refDate = dateStr != null && !dateStr.isEmpty()
                ? LocalDate.parse(dateStr) : LocalDate.now();

        // 计算起止日期范围
        LocalDate startDate;
        LocalDate endDate;
        switch (period) {
            case "weekly":
                startDate = refDate.minusDays(6);
                endDate = refDate;
                break;
            case "monthly":
                startDate = refDate.withDayOfMonth(1);
                endDate = refDate;
                break;
            default: // daily
                startDate = refDate;
                endDate = refDate;
                break;
        }

        // 聚合时段内数据
        long totalFocusMinutes = 0;
        long totalTasks = 0;
        long completedTasks = 0;
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            totalFocusMinutes += getFocusMinutes(userId, d);
            Map<String, Object> todoStats = getTodoStats(userId, d);
            totalTasks += ((Number) todoStats.get("total")).longValue();
            completedTasks += ((Number) todoStats.get("completed")).longValue();
        }

        long streakDays = pomodoroRecordMapper.getLongestStreak(userId);
        double completionRate = totalTasks > 0 ? (double) completedTasks / totalTasks : 0.0;
        int patternsDays = "monthly".equals(period) ? 30 : ("weekly".equals(period) ? 7 : 1);
        List<Map<String, Object>> patterns = getAdjustmentPatterns(userId, patternsDays);
        double adoptionRate = calculateAdoptionRate(userId);

        // 时段内每日完成率趋势
        List<Map<String, Object>> trend = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            Map<String, Object> ts = getTodoStats(userId, d);
            long t = ((Number) ts.get("total")).longValue();
            long c = ((Number) ts.get("completed")).longValue();
            double r = t > 0 ? (double) c / t : 0.0;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", d.toString());
            item.put("rate", Math.round(r * 100.0) / 100.0);
            trend.add(item);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("completion_rate", Math.round(completionRate * 100.0) / 100.0);
        stats.put("focus_minutes", totalFocusMinutes);
        stats.put("streak_days", streakDays);
        stats.put("adoption_rate", Math.round(adoptionRate * 100.0) / 100.0);
        stats.put("trend", trend);

        Map<String, Object> aiInsights = generateAiInsights(completionRate, totalFocusMinutes, patterns);
        List<String> suggestions = generateSuggestions(completionRate, totalFocusMinutes, patterns);

        String label = "daily".equals(period) ? refDate.toString()
                : "weekly".equals(period) ? startDate + " ~ " + endDate
                : startDate + " ~ " + endDate;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", label);
        data.put("period", period);
        data.put("stats", stats);
        data.put("ai_insights", aiInsights);
        data.put("adjustment_patterns", patterns);
        data.put("suggestions", suggestions);
        return data;
    }

    public Map<String, Object> getDailyReport(String dateStr) {
        return getReport(dateStr, "daily");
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
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("completed", completed);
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
        long accepted = recent.stream().filter(a -> "accepted".equals(a.getStatus())).count();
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

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}