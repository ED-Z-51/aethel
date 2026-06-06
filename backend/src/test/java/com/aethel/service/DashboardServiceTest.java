package com.aethel.service;

import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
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
 * 仪表盘服务单元测试
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private PlanMapper planMapper;
    @Mock private PlanPhaseMapper planPhaseMapper;
    @Mock private TodoMapper todoMapper;
    @Mock private PomodoroRecordMapper pomodoroRecordMapper;
    @Mock private AdjustmentMapper adjustmentMapper;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(planMapper, planPhaseMapper,
                todoMapper, pomodoroRecordMapper, adjustmentMapper);

        // 模拟 Spring Security 上下文
        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("user-001");
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(securityContext);
    }

    @Test
    @DisplayName("获取指标 → 返回全部 10 个字段")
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
        when(pomodoroRecordMapper.getTagDistribution(anyString(), any(), any()))
                .thenReturn(List.of());

        Map<String, Object> metrics = dashboardService.getMetrics();

        assertNotNull(metrics);
        assertEquals(10, metrics.size(), "应返回 10 个字段（含图表数据）");

        assertTrue(metrics.containsKey("today_tasks"));
        assertTrue(metrics.containsKey("completion_rate"));
        assertTrue(metrics.containsKey("focus_minutes"));
        assertTrue(metrics.containsKey("streak_days"));
        assertTrue(metrics.containsKey("weekly_trend"));
        assertTrue(metrics.containsKey("phase_progress"));
        assertTrue(metrics.containsKey("recent_adjustments"));
        // 图表字段
        assertTrue(metrics.containsKey("tags_distribution"));
        assertTrue(metrics.containsKey("daily_completion_30d"));
        assertTrue(metrics.containsKey("phases"));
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
        when(pomodoroRecordMapper.getTagDistribution(anyString(), any(), any()))
                .thenReturn(List.of());

        Map<String, Object> metrics = dashboardService.getMetrics();

        Map<String, Object> todayTasks = (Map<String, Object>) metrics.get("today_tasks");
        assertEquals(2L, ((Number) todayTasks.get("total")).longValue());
        assertEquals(1L, ((Number) todayTasks.get("completed")).longValue());
        assertEquals(0.5, (Double) metrics.get("completion_rate"), 0.01);
        assertEquals(30L, ((Number) metrics.get("focus_minutes")).longValue());
    }

    @Test
    @DisplayName("有番茄钟标签 → tags_distribution 应包含数据")
    void getMetrics_withTags_shouldReturnDistribution() {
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

        var tagStat = new PomodoroRecordMapper.TagStat();
        tagStat.tag = "英语";
        tagStat.count = 5;
        when(pomodoroRecordMapper.getTagDistribution(anyString(), any(), any()))
                .thenReturn(List.of(tagStat));

        Map<String, Object> metrics = dashboardService.getMetrics();
        List<Map<String, Object>> tags = (List<Map<String, Object>>) metrics.get("tags_distribution");
        assertNotNull(tags);
        assertFalse(tags.isEmpty());
        assertEquals("英语", tags.get(0).get("name"));
        assertEquals(5L, ((Number) tags.get(0).get("value")).longValue());
    }
}