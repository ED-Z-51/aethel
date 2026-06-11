package com.aethel.service;

import com.aethel.dto.request.AcceptAdjustmentRequest;
import com.aethel.dto.request.AdjustRequest;
import com.aethel.dto.request.GeneratePlanRequest;
import com.aethel.dto.request.IntentionRequest;
import com.aethel.dto.request.RejectAdjustmentRequest;
import com.aethel.entity.Adjustment;
import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.mapper.AdjustmentMapper;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import com.aethel.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 规划服务单元测试 — 核心业务逻辑全覆盖
 */
@ExtendWith(MockitoExtension.class)
class PlanningServiceTest {

    @Mock private LLMService llmService;
    @Mock private PlanMapper planMapper;
    @Mock private PlanPhaseMapper planPhaseMapper;
    @Mock private PlanTaskMapper planTaskMapper;
    @Mock private AdjustmentMapper adjustmentMapper;
    @Mock private TodoMapper todoMapper;
    @Mock private MemoryService memoryService;
    @Mock private UserProfileMapper userProfileMapper;
    @Mock private TaskCompletionMapper taskCompletionMapper;
    @Mock private TaskChangeLogService taskChangeLogService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private PlanningService planningService;

    @BeforeEach
    void setUp() {
        planningService = new PlanningService(llmService, planMapper, planPhaseMapper,
                planTaskMapper, adjustmentMapper, taskChangeLogService, objectMapper, todoMapper,
                memoryService, userProfileMapper, taskCompletionMapper);
    }

    // ==================== 生成规划 ====================

    @Test
    @DisplayName("生成规划成功 → 返回 plan_id + phases")
    void generatePlan_shouldReturnPlanWithPhases() throws Exception {
        String userId = "user-001";
        GeneratePlanRequest request = new GeneratePlanRequest();
        request.setGoal("考研英语");
        request.setDurationWeeks(12);
        request.setDailyHours(3);

        // v2.2: 两次 LLM 调用 - 第一次生成规划，第二次分类（按返回顺序区分）
        String planJson = """
                {"phases":[{"name":"基础阶段","description":"打基础","week_start":1,"week_end":4,"tasks":[{"title":"背单词","type":"daily","priority":"P0","estimated_minutes":30}]}]}
                """;
        String classifyJson = """
                {"phases":[{"name":"基础阶段","goals":[{"title":"掌握词汇","target":"2000词"}],"daily_tasks":[{"title":"背单词","estimated_minutes":30}],"milestones":[{"date":"2026-07-01","title":"阶段测试"}]}]}
                """;
        when(llmService.chatWithSystem(anyString(), anyString()))
                .thenReturn(planJson, classifyJson)
                .thenAnswer(inv -> planJson); // fallback for any extra calls

        // 模拟 Mapper 插入
        when(planMapper.findByUserIdAndStatus(userId, "active")).thenReturn(List.of());
        when(planMapper.insert(any(Plan.class))).thenAnswer(inv -> {
            Plan p = inv.getArgument(0);
            p.setPlanId("plan-001");
            return 1;
        });
        when(planPhaseMapper.insert(any(PlanPhase.class))).thenAnswer(inv -> {
            PlanPhase pp = inv.getArgument(0);
            pp.setPhaseId("phase-001");
            return 1;
        });
        when(planTaskMapper.insert(any(PlanTask.class))).thenAnswer(inv -> {
            PlanTask pt = inv.getArgument(0);
            pt.setTaskId("task-001");
            return 1;
        });

        // v2.2: classifyAndFillPlan 需要的 Mapper 依赖
        when(planPhaseMapper.findByPlanId(anyString())).thenReturn(List.of());
        when(planTaskMapper.findByPlanId(anyString())).thenReturn(List.of());
        Plan mockPlan = new Plan();
        mockPlan.setPlanId("plan-001");
        mockPlan.setGoal("考研英语");
        when(planMapper.selectById("plan-001")).thenReturn(mockPlan);

        Map<String, Object> result = planningService.generatePlan(request, userId);

        assertNotNull(result);
        assertEquals("plan-001", result.get("plan_id"));
        assertNotNull(result.get("phases"));
        assertTrue(((List<?>) result.get("phases")).size() > 0);

        // v2.2: 验证分类结果存在（替代旧的 Todo 自动同步）
        assertNotNull(result.get("classification"));
    }

    @Test
    @DisplayName("生成规划时 LLM 不可用 → 抛出异常")
    void generatePlan_llmFails_shouldThrow() throws Exception {
        when(llmService.chatWithSystem(anyString(), anyString()))
                .thenThrow(new java.io.IOException("API down"));

        GeneratePlanRequest request = new GeneratePlanRequest();
        request.setGoal("测试");
        request.setDurationWeeks(4);
        request.setDailyHours(2);

        assertThrows(RuntimeException.class, () ->
                planningService.generatePlan(request, "user-001"));
    }

    // ==================== 获取当前规划 ====================

    @Test
    @DisplayName("有活跃规划 → 返回规划含阶段和任务")
    void getCurrentPlan_shouldReturnPlan() {
        Plan plan = new Plan();
        plan.setPlanId("plan-001");
        plan.setGoal("考研");
        plan.setStatus("active");
        plan.setVersion("v1.0");
        plan.setCreatedAt(LocalDateTime.now());
        plan.setUpdatedAt(LocalDateTime.now());

        PlanPhase phase = new PlanPhase();
        phase.setPhaseId("phase-001");
        phase.setName("基础阶段");
        phase.setWeekStart(1);
        phase.setWeekEnd(4);
        phase.setStartDate(java.time.LocalDate.now());
        phase.setEndDate(java.time.LocalDate.now().plusWeeks(4));
        phase.setProgress(BigDecimal.valueOf(0.5));

        when(planMapper.findByUserIdAndStatus("user-001", "active"))
                .thenReturn(List.of(plan));
        when(planPhaseMapper.findByPlanId("plan-001"))
                .thenReturn(List.of(phase));
        when(planTaskMapper.findByPhaseId("phase-001"))
                .thenReturn(List.of());

        Map<String, Object> result = planningService.getCurrentPlan("user-001");

        assertNotNull(result);
        assertEquals("plan-001", result.get("plan_id"));
        assertEquals("考研", result.get("goal"));
        assertEquals("v1.0", result.get("version"));
        assertNotNull(result.get("phases"));
    }

    @Test
    @DisplayName("无活跃规划 → 返回 null")
    void getCurrentPlan_noPlan_shouldReturnNull() {
        when(planMapper.findByUserIdAndStatus("user-001", "active"))
                .thenReturn(List.of());
        assertNull(planningService.getCurrentPlan("user-001"));
    }

    // ==================== 调整规划 ====================

    @Test
    @DisplayName("请求调整 → 生成调整建议并持久化")
    void adjust_shouldCreateAdjustment() throws Exception {
        Plan plan = new Plan();
        plan.setPlanId("plan-001");
        plan.setUserId("user-001");
        plan.setGoal("考研");

        AdjustRequest request = new AdjustRequest();
        request.setPlanId("plan-001");
        request.setReason("时间不够");

        when(planMapper.selectById("plan-001")).thenReturn(plan);

        String llmResponse = """
                {"suggested_changes":[{"type":"reduce_task","description":"减少词汇量"}],"reasoning":"时间紧张","intention":{"tag":"时间压力","question":"是否压力大？","details":"推测"}}
                """;
        when(llmService.chatWithSystem(anyString(), anyString())).thenReturn(llmResponse);

        when(adjustmentMapper.insert(any(Adjustment.class))).thenAnswer(inv -> {
            Adjustment a = inv.getArgument(0);
            a.setAdjustmentId("adj-001");
            return 1;
        });

        Map<String, Object> result = planningService.adjust("user-001", request);

        assertNotNull(result);
        assertEquals("adj-001", result.get("adjustment_id"));
        assertEquals("pending", result.get("status"));
        assertNotNull(result.get("intention"));
        verify(adjustmentMapper).insert(any());
    }

    @Test
    @DisplayName("调整他人规划 → 抛异常")
    void adjust_otherUsersPlan_shouldThrow() {
        Plan plan = new Plan();
        plan.setPlanId("plan-001");
        plan.setUserId("user-other");

        when(planMapper.selectById("plan-001")).thenReturn(plan);

        AdjustRequest request = new AdjustRequest();
        request.setPlanId("plan-001");

        assertThrows(IllegalArgumentException.class,
                () -> planningService.adjust("user-001", request));
    }

    @Test
    @DisplayName("规划不存在时调整 → 抛异常")
    void adjust_planNotFound_shouldThrow() {
        when(planMapper.selectById("ghost")).thenReturn(null);

        AdjustRequest request = new AdjustRequest();
        request.setPlanId("ghost");

        assertThrows(IllegalArgumentException.class,
                () -> planningService.adjust("user-001", request));
    }

    // ==================== 采纳调整 ====================

    @Test
    @DisplayName("采纳调整 → 版本号递增 v1.0 → v1.1")
    void accept_shouldIncrementVersion() {
        Plan plan = new Plan();
        plan.setPlanId("plan-001");
        plan.setVersion("v1.0");

        Adjustment adjustment = new Adjustment();
        adjustment.setAdjustmentId("adj-001");
        adjustment.setPlanId("plan-001");
        adjustment.setUserId("user-001");
        adjustment.setStatus("pending");
        adjustment.setSuggestedChanges("[]");

        when(adjustmentMapper.selectById("adj-001")).thenReturn(adjustment);
        when(planMapper.selectById("plan-001")).thenReturn(plan);

        AcceptAdjustmentRequest request = new AcceptAdjustmentRequest();
        request.setAdjustmentId("adj-001");

        Map<String, Object> result = planningService.accept("user-001", request);

        assertEquals("v1.1", result.get("version"));
        assertEquals("accepted", adjustment.getStatus());
        verify(adjustmentMapper).updateById(adjustment);
        verify(planMapper).updateById(plan);
    }

    @Test
    @DisplayName("采纳已处理的调整 → 抛异常")
    void accept_alreadyProcessed_shouldThrow() {
        Adjustment adjustment = new Adjustment();
        adjustment.setAdjustmentId("adj-001");
        adjustment.setUserId("user-001");
        adjustment.setStatus("accepted");

        when(adjustmentMapper.selectById("adj-001")).thenReturn(adjustment);

        AcceptAdjustmentRequest request = new AcceptAdjustmentRequest();
        request.setAdjustmentId("adj-001");

        assertThrows(IllegalArgumentException.class,
                () -> planningService.accept("user-001", request));
    }

    // ==================== 反馈意图 ====================

    @Test
    @DisplayName("反馈意图 → 意图标签被更新")
    void feedbackIntention_shouldUpdateTag() {
        Adjustment adj = new Adjustment();
        adj.setAdjustmentId("adj-001");
        adj.setUserId("user-001");

        when(adjustmentMapper.selectById("adj-001")).thenReturn(adj);

        IntentionRequest request = new IntentionRequest();
        request.setAdjustmentId("adj-001");
        request.setIntentionTag("时间压力");
        request.setConfirmed(true);

        Map<String, Object> result = planningService.feedbackIntention("user-001", request);

        assertEquals("时间压力", result.get("intention_tag"));
        assertEquals(true, result.get("confirmed"));
        verify(adjustmentMapper).updateById(adj);
    }

    // ==================== 忽略调整 ====================

    @Test
    @DisplayName("忽略调整 → 状态变为 rejected")
    void reject_shouldSetRejected() {
        Adjustment adj = new Adjustment();
        adj.setAdjustmentId("adj-001");
        adj.setUserId("user-001");
        adj.setStatus("pending");

        when(adjustmentMapper.selectById("adj-001")).thenReturn(adj);

        RejectAdjustmentRequest request = new RejectAdjustmentRequest();
        request.setAdjustmentId("adj-001");

        planningService.reject("user-001", request);
        assertEquals("rejected", adj.getStatus());
        verify(adjustmentMapper).updateById(adj);
    }
}