package com.aethel.service;

import com.aethel.entity.Agent;
import com.aethel.entity.AgentReport;
import com.aethel.entity.ChatMessage;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
import com.aethel.mapper.ChatMessageMapper;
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
    private final ChatMessageMapper chatMessageMapper;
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
    public AgentReport generateReport(String agentId, String userId, String reportType) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) throw new IllegalArgumentException("Agent 不存在");

        // 从数据库查询该 Agent 最近的对话记录（作为评估依据）
        String agentConvPrefix = "agent_" + agentId + "_";
        List<ChatMessage> recentMessages = chatMessageMapper.findByConversationPrefix(agentConvPrefix, userId, 30);
        StringBuilder conversationLog = new StringBuilder();
        for (ChatMessage msg : recentMessages) {
            String role = "user".equals(msg.getRole()) ? "用户" : agent.getName();
            conversationLog.append(role).append("：").append(msg.getContent()).append("\n");
        }

        if (conversationLog.length() == 0) {
            throw new RuntimeException("暂无与该 Agent 的对话记录，无法生成能力评估报告");
        }

        // 以 Agent 本人的身份评估用户（不是"学习评估助手"，而是 agent 自己）
        String desc = (agent.getDescription() != null && !agent.getDescription().isBlank())
                ? "你的专长定位：" + agent.getDescription() + "。" : "";
        String systemPrompt = String.format("""
                你是「%s」，身份是%s。%s

                请以你自己的专业眼光，基于你与用户的真实对话记录，评估用户在你专业领域内的能力表现。
                注意：
                1. 只评估属于你专业领域的技能
                2. 如果对话不足以评估某项能力，标注"数据不足"
                3. 诚恳直接，不要过度夸奖或贬低
                4. 输出严格的 JSON 格式，不要包含其他文字：

                {
                    "capability_changes": [
                        {"skill": "技能名", "trend": "improving/declining/stable", "accuracy": 0-1之间的数字}
                    ],
                    "weakness_tags": ["用户的具体弱点"],
                    "key_metrics": {"accuracy": 0-1, "avg_time": 平均用时(分钟)},
                    "tactical_suggestion": "针对用户能力短板的具体改进建议"
                }
                """, agent.getName(), agent.getRole(), desc);

        String userMessage = String.format("""
                以下是你与用户的对话记录，请评估用户在「%s」方面的能力表现：

                %s
                """, agent.getRole(), conversationLog.toString());

        try {
            String llmResponse = llmService.chatWithSystem(userId, systemPrompt, userMessage);
            String json = llmResponse;
            if (json.contains("```")) {
                json = json.replaceAll("(?s)```(?:json)?\\s*", "").trim();
            }

            // 尝试提取 JSON 对象（从第一个 { 到最后一个 }）
            int braceStart = json.indexOf("{");
            int braceEnd = json.lastIndexOf("}");
            if (braceStart != -1 && braceEnd > braceStart) {
                json = json.substring(braceStart, braceEnd + 1);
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
            report.setStatus("new");
            report.setCreatedAt(LocalDateTime.now());

            // 该 Agent 旧 in_info_package 报告 → archived
            try {
                AgentReport oldLatest = agentReportMapper.findLatestByAgentId(agentId);
                if (oldLatest != null && !oldLatest.getReportId().equals(report.getReportId())
                        && "in_info_package".equals(oldLatest.getStatus())) {
                    oldLatest.setStatus("archived");
                    oldLatest.setSyncedAt(LocalDateTime.now());
                    agentReportMapper.updateById(oldLatest);
                    log.info("Agent {} 旧报告 {} 已存档", agentId, oldLatest.getReportId());
                }
            } catch (Exception e) {
                log.warn("归档旧报告失败: {}", e.getMessage());
            }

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

            // 更新报告状态（手动设为 in_info_package，覆盖自笔记流程）
            report.setStatus("in_info_package");
            report.setSyncedAt(LocalDateTime.now());
            agentReportMapper.updateById(report);

            log.info("报告 {} 手动同步到信息包成功", reportId);
        } catch (Exception e) {
            log.error("同步报告失败: {}", e.getMessage());
            throw new RuntimeException("同步失败", e);
        }

        return Map.of("synced", true, "weakness_tags_updated", true);
    }

    /**
     * 自动同步所有待处理的简报到用户画像（Fix 12）。
     * <p>查找所有 status=new 的简报，逐条合并 weakness_tags 到 user_profiles，
     * 并将 tactical_suggestion 追加到 strategy_notes 中。</p>
     *
     * @param userId 用户 ID
     * @return 同步的简报数量
     */
    @Transactional
    public int syncToProfile(String userId) {
        List<AgentReport> pendingReports = agentReportMapper.findByUserIdAndStatus(userId, "new");
        if (pendingReports.isEmpty()) {
            log.info("用户 {} 无待处理的 Agent 报告", userId);
            return 0;
        }

        UserProfile profile = userProfileMapper.findByUserId(userId);
        if (profile == null) {
            log.warn("用户 {} 无画像，跳过 Agent 报告同步", userId);
            return 0;
        }

        int syncedCount = 0;
        try {
            // 收集所有待处理报告的弱点标签和建议
            Set<String> allWeaknessTags = new LinkedHashSet<>();
            StringBuilder suggestionsBuilder = new StringBuilder();

            // 先读取现有的 weakness_tags
            if (profile.getWeaknessTags() != null && !profile.getWeaknessTags().isBlank()) {
                var existingTags = objectMapper.readTree(profile.getWeaknessTags());
                if (existingTags.isArray()) {
                    existingTags.forEach(t -> {
                        if (t.has("tag")) allWeaknessTags.add(t.get("tag").asText());
                        else allWeaknessTags.add(t.asText());
                    });
                }
            }

            for (AgentReport report : pendingReports) {
                // 合并弱点标签
                if (report.getWeaknessTags() != null && !report.getWeaknessTags().isBlank()) {
                    var newTags = objectMapper.readTree(report.getWeaknessTags());
                    if (newTags.isArray()) {
                        newTags.forEach(t -> {
                            String tagText = t.isTextual() ? t.asText()
                                    : t.has("tag") ? t.get("tag").asText() : t.asText();
                            allWeaknessTags.add(tagText);
                        });
                    }
                }

                // 收集策略建议
                if (report.getTacticalSuggestion() != null && !report.getTacticalSuggestion().isBlank()) {
                    String agentName = agentMapper.selectById(report.getAgentId()) != null
                            ? agentMapper.selectById(report.getAgentId()).getName() : "定制Agent";
                    suggestionsBuilder.append("【").append(agentName).append("建议】")
                            .append(report.getTacticalSuggestion()).append("\n");
                }

                // 标记为已进入信息包
                report.setStatus("in_info_package");
                report.setSyncedAt(LocalDateTime.now());
                agentReportMapper.updateById(report);
                syncedCount++;
            }

            // 写入合并后的 weakness_tags
            var tagsArray = objectMapper.createArrayNode();
            for (String tag : allWeaknessTags) {
                var obj = objectMapper.createObjectNode();
                obj.put("tag", tag);
                obj.put("confidence", "medium");
                obj.put("source", "agent_report");
                obj.put("last_verified", LocalDateTime.now().toString());
                tagsArray.add(obj);
            }
            profile.setWeaknessTags(objectMapper.writeValueAsString(tagsArray));

            // 追加策略建议
            String suggestions = suggestionsBuilder.toString().trim();
            if (!suggestions.isEmpty()) {
                String existingNotes = profile.getStrategyNotes();
                if (existingNotes != null && !existingNotes.isBlank()) {
                    profile.setStrategyNotes(existingNotes + "\n" + suggestions);
                } else {
                    profile.setStrategyNotes(suggestions);
                }
            }

            profile.setLastUpdated(LocalDateTime.now());
            userProfileMapper.updateById(profile);

            log.info("用户 {} Agent 报告同步完成：{} 条报告已合并", userId, syncedCount);
        } catch (Exception e) {
            log.error("同步 Agent 报告到用户画像失败: {}", e.getMessage());
            throw new RuntimeException("Agent 报告同步失败", e);
        }

        return syncedCount;
    }

    /**
     * 获取用户的新建简报列表（status=new）。
     */
    public List<AgentReport> getPendingReports(String userId) {
        return agentReportMapper.findByUserIdAndStatus(userId, "new");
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

    public void deleteReport(String reportId, String userId) {
        AgentReport report = agentReportMapper.selectById(reportId);
        if (report == null) throw new IllegalArgumentException("报告不存在");
        if (!report.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");
        agentReportMapper.deleteById(reportId);
    }

    /**
     * 检查 Agent 是否存在且返回 Agent 信息（供Controller验证关联状态）。
     */
    public Agent checkAgentLinked(String agentId, String userId) {
        Agent agent = agentMapper.selectById(agentId);
        if (agent == null) throw new IllegalArgumentException("Agent 不存在");
        if (!agent.getUserId().equals(userId)) throw new IllegalArgumentException("无权操作");
        return agent;
    }

    public List<Map<String, Object>> getAllReportsWithAgentInfo(String userId, int limit) {
        List<AgentReport> reports = agentReportMapper.findRecentByUserId(userId, limit);
        List<Map<String, Object>> result = new ArrayList<>();
        for (AgentReport r : reports) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("report_id", r.getReportId());
            item.put("agent_id", r.getAgentId());
            item.put("report_type", r.getReportType());
            item.put("period_start", r.getPeriodStart());
            item.put("period_end", r.getPeriodEnd());
            item.put("weakness_tags", r.getWeaknessTags());
            item.put("tactical_suggestion", r.getTacticalSuggestion());
            item.put("status", r.getStatus());
            item.put("created_at", r.getCreatedAt());
            Agent agent = agentMapper.selectById(r.getAgentId());
            item.put("agent_name", agent != null ? agent.getName() : "未知");
            item.put("agent_role", agent != null ? agent.getRole() : "未知");
            result.add(item);
        }
        return result;
    }
}
