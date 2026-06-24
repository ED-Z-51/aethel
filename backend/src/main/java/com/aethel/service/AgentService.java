package com.aethel.service;

import com.aethel.entity.Agent;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 定制 Agent 业务逻辑
 *
 * <p>提供自定义 Agent 的 CRUD 操作。</p>
 *
 * @author 人员B
 * @since 2026-06-05
 */
@Service
@RequiredArgsConstructor
public class AgentService {

    private final AgentMapper agentMapper;
    private final AgentReportMapper agentReportMapper;

    public List<Agent> listByUserId(String userId) {
        return agentMapper.findByUserId(userId);
    }

    public Agent create(String userId, String name, String role, String description, boolean linkedToMainGoal) {
        Agent agent = new Agent();
        agent.setUserId(userId);
        agent.setName(name);
        agent.setRole(role);
        agent.setDescription(description);
        agent.setType("custom");
        agent.setLinkedToMainGoal(linkedToMainGoal);
        agent.setStatus("active");
        agent.setCreatedAt(LocalDateTime.now());
        agentMapper.insert(agent);
        return agent;
    }

    public Map<String, Object> setLinkStatus(String agentId, String userId, boolean linked) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) {
            throw new IllegalArgumentException("Agent 不存在");
        }
        if (!agent.getUserId().equals(userId)) {
            throw new IllegalArgumentException("无权操作此 Agent");
        }
        agent.setLinkedToMainGoal(linked);
        agentMapper.updateById(agent);

        return Map.of(
                "agent_id", agent.getAgentId(),
                "linked_to_main_goal", agent.getLinkedToMainGoal()
        );
    }

    /**
     * 按 ID 和用户 ID 查询 Agent（带权限校验）
     */
    public Agent getById(String agentId, String userId) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent != null && agent.getUserId().equals(userId)) {
            return agent;
        }
        return null;
    }

    /**
     * 更新 Agent 信息（仅更新可修改字段：name, description, linkedToMainGoal）
     */
    public Agent update(String agentId, String userId, String name, String description, Boolean linkedToMainGoal) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) {
            throw new IllegalArgumentException("Agent 不存在");
        }
        if (!agent.getUserId().equals(userId)) {
            throw new IllegalArgumentException("无权操作此 Agent");
        }
        if (name != null && !name.isBlank()) agent.setName(name);
        if (description != null) agent.setDescription(description);
        if (linkedToMainGoal != null) agent.setLinkedToMainGoal(linkedToMainGoal);
        agentMapper.updateById(agent);
        return agent;
    }

    /**
     * 删除 Agent（级联删除关联的报告）
     */
    public void deleteById(String agentId, String userId) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) {
            throw new IllegalArgumentException("Agent 不存在");
        }
        if (!agent.getUserId().equals(userId)) {
            throw new IllegalArgumentException("无权操作此 Agent");
        }
        // 先删关联的报告（避免 FK 约束，兼容没有 ON DELETE CASCADE 的数据库）
        agentReportMapper.deleteByAgentId(agentId);
        agentMapper.deleteById(agentId);
    }
}