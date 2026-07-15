package com.aethel.service;

import com.aethel.mapper.DailyReportMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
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

    @Mock private PomodoroRecordMapper pomodoroRecordMapper;
    @Mock private LLMService llmService;
    @Mock private DailyReportMapper dailyReportMapper;
    @Mock private TaskAggregationService taskAggregationService;
    @Mock private UserMapper userMapper;
    @Mock private UserDateService userDateService;

    private ReportsService reportsService;

    @BeforeEach
    void setUp() {
        reportsService = new ReportsService(pomodoroRecordMapper,
                llmService, dailyReportMapper, taskAggregationService,
                userDateService, userMapper);
        Mockito.lenient().when(userDateService.getToday(anyString())).thenReturn(LocalDate.of(2026, 7, 16));
        Mockito.lenient().when(userDateService.getTodayRange(anyString())).thenReturn(
                new LocalDateTime[]{LocalDateTime.of(2026, 7, 16, 0, 0),
                        LocalDateTime.of(2026, 7, 17, 0, 0)});

        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("user-001");
        SecurityContext ctx = mock(SecurityContext.class);
        when(ctx.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(ctx);
    }

    @Test
    @DisplayName("获取日报 → 返回全部必需字段")
    void getDailyReport_shouldReturnAllFields() {
        var snap = new TaskAggregationService.DailyTaskSnapshot();
        snap.setDate(LocalDate.now());
        when(taskAggregationService.getDailySnapshot(anyString(), any()))
                .thenReturn(snap);
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(0L);

        Map<String, Object> report = reportsService.getDailyReport(null);

        assertNotNull(report);
        assertTrue(report.containsKey("date"));
        assertTrue(report.containsKey("stats"));
        assertTrue(report.containsKey("ai_insights"));
        assertTrue(report.containsKey("suggestions"));

        Map<String, Object> stats = (Map<String, Object>) report.get("stats");
        assertTrue(stats.containsKey("completion_rate"));
        assertTrue(stats.containsKey("focus_minutes"));
        assertTrue(stats.containsKey("streak_days"));
    }

    @Test
    @DisplayName("日报 stats 计算 → 数据正确")
    void getDailyReport_shouldCalculateStats() {
        var snap = new TaskAggregationService.DailyTaskSnapshot();
        snap.setDate(LocalDate.parse("2026-06-05"));
        snap.setTotal(2);
        snap.setCompleted(2);
        when(taskAggregationService.getDailySnapshot(anyString(), any()))
                .thenReturn(snap);
        when(pomodoroRecordMapper.findByUserIdAndDateRange(anyString(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(3L);

        Map<String, Object> report = reportsService.getDailyReport("2026-06-05");
        Map<String, Object> stats = (Map<String, Object>) report.get("stats");

        assertEquals("2026-06-05", report.get("date"));
        assertEquals(3L, ((Number) stats.get("streak_days")).longValue());
    }

    // ==================== 多周期报告（待版本2.0实现） ====================
    // 周报/月报方法已在旧版本中移除，版本2.0将在Phase 2重新实现

}