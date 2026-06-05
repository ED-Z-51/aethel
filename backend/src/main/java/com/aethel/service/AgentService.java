package com.aethel.service;

import com.aethel.entity.Agent;
import com.aethel.mapper.AgentMapper;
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

    public List<Agent> listByUserId(String userId) {
        return agentMapper.findByUserId(userId);
    }

    public Agent create(String userId, String name, String role, boolean linkedToMainGoal) {
        Agent agent = new Agent();
        agent.setUserId(userId);
        agent.setName(name);
        agent.setRole(role);
        agent.setType("planning");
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
}