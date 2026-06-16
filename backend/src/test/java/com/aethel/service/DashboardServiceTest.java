package com.aethel.service;

import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.PomodoroRecordMapper;
import com.aethel.mapper.TaskCompletionMapper;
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
 * 仪表盘服务单元测试
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private PlanMapper planMapper;
    @Mock private PlanPhaseMapper planPhaseMapper;
    @Mock private PlanTaskMapper planTaskMapper;
    @Mock private TaskCompletionMapper taskCompletionMapper;
    @Mock private TodoMapper todoMapper;
    @Mock private PomodoroRecordMapper pomodoroRecordMapper;
    @Mock private AdjustmentMapper adjustmentMapper;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(planMapper, planPhaseMapper,
                planTaskMapper, taskCompletionMapper, todoMapper, pomodoroRecordMapper, adjustmentMapper);

        // 模拟 Spring Security 上下文
        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("user-001");
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(securityContext);
    }

    @Test
    @DisplayName("获取指标 → 返回全部 7 个字段")
    void getMetrics_shouldReturnAllFields() {
        // 模拟所有 Mapper 返回空数据
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.sumTodayDuration(anyString())).thenReturn(0L);
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(0L);
        when(todoMapper.getDailySummary(anyString(), any(), any()))
                .thenReturn(List.of());
        when(planMapper.findByUserIdAndStatus(anyString(), any()))
                .thenReturn(List.of());
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> metrics = dashboardService.getMetrics();

        assertNotNull(metrics);
        assertEquals(7, metrics.size(), "应返回 7 个字段");

        assertTrue(metrics.containsKey("today_tasks"));
        assertTrue(metrics.containsKey("completion_rate"));
        assertTrue(metrics.containsKey("focus_minutes"));
        assertTrue(metrics.containsKey("streak_days"));
        assertTrue(metrics.containsKey("weekly_trend"));
        assertTrue(metrics.containsKey("phase_progress"));
        assertTrue(metrics.containsKey("recent_adjustments"));
    }

    @Test
    @DisplayName("有 Tod0 数据时 → 计算正确完成率")
    void getMetrics_withTodos_shouldCalculateRate() {
        var completed = mock(com.aethel.entity.Todo.class);
        when(completed.getStatus()).thenReturn("completed");
        var pending = mock(com.aethel.entity.Todo.class);
        when(pending.getStatus()).thenReturn("pending");

        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of(completed, pending));
        when(pomodoroRecordMapper.sumTodayDuration(anyString())).thenReturn(1800L); // 30分钟
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(5L);
        when(todoMapper.getDailySummary(anyString(), any(), any()))
                .thenReturn(List.of());
        when(planMapper.findByUserIdAndStatus(anyString(), any()))
                .thenReturn(List.of());
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> metrics = dashboardService.getMetrics();

        Map<String, Object> todayTasks = (Map<String, Object>) metrics.get("today_tasks");
        assertEquals(2L, ((Number) todayTasks.get("total")).longValue());
        assertEquals(1L, ((Number) todayTasks.get("completed")).longValue());
        assertEquals(0.5, (Double) metrics.get("completion_rate"), 0.01);
        assertEquals(30L, ((Number) metrics.get("focus_minutes")).longValue());
    }

    @Test
    @DisplayName("有番茄钟数据 → streak_days 应正确")
    void getMetrics_withPomodoro_shouldReturnStreak() {
        when(todoMapper.findByFilters(anyString(), any(), any(), any()))
                .thenReturn(List.of());
        when(pomodoroRecordMapper.sumTodayDuration(anyString())).thenReturn(1800L);
        when(pomodoroRecordMapper.getLongestStreak(anyString())).thenReturn(3L);
        when(todoMapper.getDailySummary(anyString(), any(), any()))
                .thenReturn(List.of());
        when(planMapper.findByUserIdAndStatus(anyString(), any()))
                .thenReturn(List.of());
        when(adjustmentMapper.findRecentByUserId(anyString(), anyInt()))
                .thenReturn(List.of());

        Map<String, Object> metrics = dashboardService.getMetrics();
        assertEquals(30L, ((Number) metrics.get("focus_minutes")).longValue());
        assertEquals(3L, ((Number) metrics.get("streak_days")).longValue());
    }
}