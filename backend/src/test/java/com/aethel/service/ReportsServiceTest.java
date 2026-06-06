package com.aethel.service;

import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TodoMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 报告服务单元测试
 */
@ExtendWith(MockitoExtension.class)
class ReportsServiceTest {

    @Mock private TodoMapper todoMapper;
    @Mock private PomodoroRecordMapper pomodoroRecordMapper;
    @Mock private AdjustmentMapper adjustmentMapper;
    @Mock private LLMService llmService;

    private ReportsService reportsService;

    @BeforeEach
    void setUp() {
        reportsService = new ReportsService(todoMapper, pomodoroRecordMapper,
                adjustmentMapper, llmService);

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("user-001");
        SecurityContext ctx = mock(SecurityContext.class);
        when(ctx.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(ctx);
    }

    @Test
    @DisplayName("获取日报 → 返回全部必需字段")
    void getDailyReport_shouldReturnAllFields() {
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(0L);
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> report = reportsService.getDailyReport(null);

        assertNotNull(report);
        assertTrue(report.containsKey("date"));
        assertTrue(report.containsKey("stats"));
        assertTrue(report.containsKey("ai_insights"));
        assertTrue(report.containsKey("adjustment_patterns"));
        assertTrue(report.containsKey("suggestions"));

        Map<String, Object> stats = (Map<String, Object>) report.get("stats");
        assertTrue(stats.containsKey("completion_rate"));
        assertTrue(stats.containsKey("focus_minutes"));
        assertTrue(stats.containsKey("streak_days"));
        assertTrue(stats.containsKey("adoption_rate"));
    }

    @Test
    @DisplayName("日报 stats 计算 → 数据正确")
    void getDailyReport_shouldCalculateStats() {
        var todo = mock(com.aethel.entity.Todo.class);
        when(todo.getStatus()).thenReturn("completed");
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of(todo, todo)); // 2 个待办，全完成
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(3L);
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> report = reportsService.getDailyReport("2026-06-05");
        Map<String, Object> stats = (Map<String, Object>) report.get("stats");

        assertEquals("2026-06-05", report.get("date"));
        assertEquals(1.0, (Double) stats.get("completion_rate"), 0.01);
        assertEquals(3L, ((Number) stats.get("streak_days")).longValue());
    }

    @Test
    @DisplayName("调整模式分析 → 返回聚合数据")
    void getAdjustmentPatterns_shouldReturnAggregatedData() {
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> result = reportsService.getAdjustmentPatterns(7);

        assertNotNull(result);
        assertTrue(result.containsKey("total_adjustments"));
        assertTrue(result.containsKey("patterns"));
        assertTrue(result.containsKey("ai_summary"));
        assertEquals(0, ((Number) result.get("total_adjustments")).intValue());
    }

    // ==================== 多周期报告 ====================

    @Test
    @DisplayName("周报 → 聚合 7 天数据")
    void getReport_weekly_shouldAggregate7Days() {
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(0L);
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> report = reportsService.getReport(null, "weekly");

        assertEquals("weekly", report.get("period"));
        assertNotNull(report.get("stats"));
        Map<String, Object> stats = (Map<String, Object>) report.get("stats");
        assertTrue(stats.containsKey("trend"), "周报应包含 trend 字段");
    }

    @Test
    @DisplayName("月报 → 聚合当月数据")
    void getReport_monthly_shouldAggregateMonth() {
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(0L);
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> report = reportsService.getReport(null, "monthly");

        assertEquals("monthly", report.get("period"));
        assertNotNull(report.get("stats"));
    }
}