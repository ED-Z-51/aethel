package com.aethel.service;

import com.aethel.entity.Agent;
import com.aethel.entity.AgentReport;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
import com.aethel.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Agent 简报业务逻辑
 *
 * <p>定制 Agent 生成结构化能力报告，同步到规划 Agent 的用户画像中。</p>
 *
 * @since 2026-06-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentReportService {

    private final AgentReportMapper agentReportMapper;
    private final AgentMapper agentMapper;
    private final UserProfileMapper userProfileMapper;
    private final LLMService llmService;
    private final ObjectMapper objectMapper;

    /**
     * 生成 Agent 简报（调用 LLM 分析对话历史生成结构化报告）。
     *
     * @param agentId    来源 Agent ID
     * @param userId     用户 ID
     * @param reportType 报告类型
     * @param chatHistory 最近对话摘要
     * @return 生成的简报
     */
    @Transactional
    public AgentReport generateReport(String agentId, String userId, String reportType, String chatHistory) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) throw new IllegalArgumentException("Agent 不存在");

        // 调用 LLM 生成结构化分析
        String systemPrompt = """
                你是一个学习评估助手。请根据用户的对话记录，生成一份结构化能力评估报告。
                只输出 JSON 格式，不要包含其他文字：

                {
                    "capability_changes": [
                        {"skill": "技能名", "trend": "improving/declining/stable", "accuracy": 0.65}
                    ],
                    "weakness_tags": ["弱点1", "弱点2"],
                    "key_metrics": {"accuracy": 0.65, "avg_time": 120},
                    "tactical_suggestion": "建议..."
                }
                """;

        String userMessage = String.format("""
                Agent 名称：%s
                Agent 角色：%s
                报告类型：%s
                用户对话摘要：%s
                """, agent.getName(), agent.getRole(), reportType, chatHistory);

        try {
            String llmResponse = llmService.chatWithSystem(systemPrompt, userMessage);
            String json = llmResponse;
            if (json.contains("```")) {
                json = json.replaceAll("(?s)```(?:json)?\\s*", "").trim();
            }

            var root = objectMapper.readTree(json);

            AgentReport report = new AgentReport();
            report.setAgentId(agentId);
            report.setUserId(userId);
            report.setReportType(reportType);
            report.setPeriodStart(LocalDate.now().minusDays(7));
            report.setPeriodEnd(LocalDate.now());

            report.setCapabilityChanges(root.has("capability_changes")
                    ? objectMapper.writeValueAsString(root.get("capability_changes")) : "[]");
            report.setWeaknessTags(root.has("weakness_tags")
                    ? objectMapper.writeValueAsString(root.get("weakness_tags")) : "[]");
            report.setKeyMetrics(root.has("key_metrics")
                    ? objectMapper.writeValueAsString(root.get("key_metrics")) : "{}");
            report.setTacticalSuggestion(root.has("tactical_suggestion")
                    ? root.get("tactical_suggestion").asText() : null);
            report.setStatus("pending");
            report.setCreatedAt(LocalDateTime.now());

            agentReportMapper.insert(report);
            log.info("Agent {} 生成报告 {}: {}", agentId, report.getReportId(), reportType);
            return report;

        } catch (Exception e) {
            log.error("生成 Agent 报告失败: {}", e.getMessage());
            throw new RuntimeException("报告生成失败", e);
        }
    }

    /**
     * 同步简报到用户画像（更新 weakness_tags）。
     * <p>将简报中的弱点标签合并到用户画像的 weakness_tags 中。</p>
     */
    @Transactional
    public Map<String, Object> syncReport(String reportId, String userId) {
        AgentReport report = agentReportMapper.selectById(reportId);
        if (report == null) throw new IllegalArgumentException("报告不存在");
        if (!report.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");

        UserProfile profile = userProfileMapper.findByUserId(userId);
        if (profile == null) throw new IllegalArgumentException("用户画像不存在");

        // 合并弱点标签
        String existingWeakness = profile.getWeaknessTags();
        String newWeakness = report.getWeaknessTags();

        try {
            List<String> allWeaknesses = new ArrayList<>();
            if (existingWeakness != null && !existingWeakness.isBlank()) {
                var existingTags = objectMapper.readTree(existingWeakness);
                if (existingTags.isArray()) {
                    existingTags.forEach(t -> allWeaknesses.add(t.has("tag") ? t.get("tag").asText() : t.asText()));
                }
            }
            if (newWeakness != null && !newWeakness.isBlank()) {
                var newTags = objectMapper.readTree(newWeakness);
                if (newTags.isArray()) {
                    newTags.forEach(t -> {
                        String tagText = t.isTextual() ? t.asText() : t.has("tag") ? t.get("tag").asText() : t.asText();
                        if (!allWeaknesses.contains(tagText)) allWeaknesses.add(tagText);
                    });
                }
            }

            // 转为带置信度的 JSON
            var tagsArray = objectMapper.createArrayNode();
            for (String w : allWeaknesses) {
                var obj = objectMapper.createObjectNode();
                obj.put("tag", w);
                obj.put("confidence", "medium");
                obj.put("source", "agent_report:" + reportId);
                obj.put("last_verified", LocalDateTime.now().toString());
                tagsArray.add(obj);
            }
            profile.setWeaknessTags(objectMapper.writeValueAsString(tagsArray));
            profile.setLastUpdated(LocalDateTime.now());
            userProfileMapper.updateById(profile);

            // 更新报告状态
            report.setStatus("synced");
            report.setSyncedAt(LocalDateTime.now());
            agentReportMapper.updateById(report);

            log.info("报告 {} 同步到用户画像成功", reportId);
        } catch (Exception e) {
            log.error("同步报告失败: {}", e.getMessage());
            throw new RuntimeException("同步失败", e);
        }

        return Map.of("synced", true, "weakness_tags_updated", true);
    }

    /**
     * 获取用户的待处理简报列表（status=pending）。
     */
    public List<AgentReport> getPendingReports(String userId) {
        return agentReportMapper.findByUserIdAndStatus(userId, "pending");
    }

    /**
     * 获取用户最近的简报列表。
     */
    public List<Map<String, Object>> getRecentReports(String userId, int limit) {
        return agentReportMapper.findRecentByUserId(userId, limit).stream().map(r -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("report_id", r.getReportId());
            map.put("agent_id", r.getAgentId());
            map.put("report_type", r.getReportType());
            map.put("tactical_suggestion", r.getTacticalSuggestion());
            map.put("status", r.getStatus());
            map.put("created_at", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
            return map;
        }).toList();
    }
}