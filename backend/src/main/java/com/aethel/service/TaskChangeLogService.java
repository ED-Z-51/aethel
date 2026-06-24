package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.TaskChangeLog;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TaskChangeLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 操作变更日志服务
 *
 * <p>记录用户对所有任务/阶段/待办的手动增删改操作。
 * 每次对话时 AI 读取最近变更，用于感知用户行为、日报复盘分析。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskChangeLogService {

    private final TaskChangeLogMapper taskChangeLogMapper;
    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final ObjectMapper objectMapper;

    /**
     * 记录一条操作变更。
     *
     * @param targetType 操作对象类型：task / phase / milestone / todo
     * @param targetId   操作对象 ID
     * @param action     操作类型：create / update / delete / complete / ignore
     * @param changes    字段级变更列表，每项 {"field":"title","old":"旧值","new":"新值"}
     * @param summary    自然语言摘要，如"背单词 从30min改为60min"
     * @param source     操作来源：planning_page / calendar / todo
     */
    public void record(String targetType, String targetId, String action,
                       List<Map<String, String>> changes, String summary, String source) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            TaskChangeLog entity = new TaskChangeLog();
            entity.setUserId(userId);
            entity.setTargetType(targetType);
            entity.setTargetId(targetId);
            enrichPlanVersion(entity);
            entity.setAction(action);
            entity.setChanges(changes != null && !changes.isEmpty() ? objectMapper.writeValueAsString(changes) : null);
            entity.setSummary(summary);
            entity.setSource(source);
            entity.setCreatedAt(LocalDateTime.now());
            taskChangeLogMapper.insert(entity);
            log.debug("记录操作变更: user={}, action={}, target={}, summary={}", userId, action, targetType, summary);
        } catch (Exception e) {
            log.warn("记录操作变更失败: {}", e.getMessage());
        }
    }

    /**
     * 获取用户近期操作变更记录（默认最近24小时，最多30条）。
     */
    public List<TaskChangeLog> getRecentChanges(String userId) {
        LocalDateTime since = LocalDateTime.now().minusHours(24);
        return taskChangeLogMapper.findRecentByUser(userId, since, 30);
    }

    private void enrichPlanVersion(TaskChangeLog entity) {
        try {
            String targetType = entity.getTargetType();
            String targetId = entity.getTargetId();
            if (targetType == null || targetId == null || targetId.isBlank()) {
                return;
            }
            Plan plan = null;
            String version = null;
            if ("plan".equals(targetType)) {
                plan = planMapper.selectById(targetId);
            } else if ("phase".equals(targetType)) {
                PlanPhase phase = planPhaseMapper.selectById(targetId);
                if (phase != null) {
                    entity.setPlanId(phase.getPlanId());
                    version = phase.getPlanVersion();
                    plan = planMapper.selectById(phase.getPlanId());
                }
            } else if ("task".equals(targetType) || "milestone".equals(targetType)) {
                PlanTask task = planTaskMapper.selectById(targetId);
                if (task != null) {
                    entity.setPlanId(task.getPlanId());
                    version = task.getPlanVersion();
                    plan = planMapper.selectById(task.getPlanId());
                }
            }

            if (plan != null) {
                entity.setPlanId(plan.getPlanId());
                entity.setPlanVersion(version != null ? version : plan.getVersion());
            }
        } catch (Exception e) {
            log.debug("补全操作日志规划版本失败: {}", e.getMessage());
        }
    }
}
