/*
 * ============================================================================
 * InfoPackageUpdateService.java — 信息包完整更新服务
 * ============================================================================
 *
 * 【功能定位】
 * 负责用户信息包（user_profiles）的完整更新流程，包含：
 *   ① 读取最近对话 + 当前画像 + Agent 新报告
 *   ② 调 LLM 生成完整信息包（不是增量，是完整替换）
 *   ③ LLM 审查（review）生成的 info package
 *   ④ 审查通过后保存到 user_profiles
 *   ⑤ 将被纳入信息包的 Agent 报告状态改为 in_info_package
 *
 * 【答辩要点——需求层面】
 * 早期版本是"增量更新"——自笔记只更新有变化的字段。
 * 但这样有个问题：AI 只看到最近几轮对话，可能遗漏之前的上下文。
 *
 * Session 28 改为"完整替换"策略：
 *   每次触发更新时，调 LLM 根据最近对话 + 当前完整画像 + Agent 报告，
 *   重新生成一份完整的信息包，生成后再让 LLM 审查一次，
 *   确保信息包不丢失旧内容、不引入错误内容。
 *
 * 【触发入口】
 *   ① self-note 机制（MemoryService.maybeTriggerSelfNote）
 *   ② 日报 finalize（AgentController.finalizeDailyReview）
 *   ③ 有 Agent 新报告时强制触发
 *
 * 【数据流】
 *   updateFullInfoPackage(userId, conversationId, basePrompt)
 *     ├── collectRecentDialog() — 读取最近对话（当前会话+前后各最多5条）
 *     ├── 读 user_profiles 当前值 → 作为"旧信息包"
 *     ├── 查 Agent 新报告（status='new'且linked）
 *     ├── 调 LLM 生成完整信息包 prompt：
 *     │     "你是...请根据最近对话和当前画像，生成一份完整的信息包..."
 *     ├── reviewInfoPackage() — 第二次 LLM 调用审查
 *     │     检查：是否丢失了旧信息包的重要内容？
 *     │     是否有虚构内容？
 *     ├── saveFullInfoPackage() — 保存
 *     └── promoteIncludedReports() — new→in_info_package
 * ============================================================================
 */
package com.aethel.service;

import com.aethel.entity.AgentReport;
import com.aethel.entity.ChatMessage;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
import com.aethel.mapper.ChatMessageMapper;
import com.aethel.mapper.UserProfileMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class InfoPackageUpdateService {

    private final ChatMessageMapper chatMessageMapper;
    private final AgentMapper agentMapper;
    private final AgentReportMapper agentReportMapper;
    private final LLMService llmService;
    private final UserProfileMapper userProfileMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public boolean updateFullInfoPackage(String userId, String conversationId, String basePrompt) {
        try {
            String recentDialog = collectRecentDialog(userId, conversationId);
            if (recentDialog.isBlank()) {
                log.info("info package update continues without persisted recent dialog, user={}", userId);
                recentDialog = "No recent persisted dialog for this trigger. Use the explicit trigger context above.";
            }

            UserProfile profile = userProfileMapper.findByUserId(userId);
            String oldInfoPackage = profile != null && profile.getSummary() != null ? profile.getSummary() : "";
            List<AgentReport> newReports = findNewLinkedAgentReports(userId);
            String systemPrompt = basePrompt
                    + buildUpdateSkillPrompt(oldInfoPackage, recentDialog, newReports);

            for (int attempt = 1; attempt <= 2; attempt++) {
                String userMessage = attempt == 1
                        ? "Generate the complete updated user info package from the context above."
                        : "The previous package failed review. Fill the gaps and regenerate the complete updated package.";
                String response = llmService.chatWithSystem(userId, systemPrompt, userMessage);
                String generated = extractBetween(response, "===INFO_PACKAGE===", "===/INFO_PACKAGE===");
                if (generated.isBlank()) {
                    generated = stripMarkdownFence(response).trim();
                }
                String reviewContext = basePrompt + "\n\n[Recent dialog]\n" + recentDialog;
                if (!generated.isBlank() && reviewInfoPackage(userId, oldInfoPackage, reviewContext, generated, newReports)) {
                    saveFullInfoPackage(userId, profile, generated);
                    promoteIncludedReports(newReports);
                    return true;
                }
            }
        } catch (Exception e) {
            log.warn("full info package update failed: {}", e.getMessage());
        }

        return false;
    }

    public boolean hasNewLinkedAgentReports(String userId) {
        return !findNewLinkedAgentReports(userId).isEmpty();
    }

    private String collectRecentDialog(String userId, String conversationId) {
        StringBuilder sb = new StringBuilder();
        Set<String> convIds = new LinkedHashSet<>();
        if (conversationId != null && !conversationId.isBlank()) {
            convIds.add(conversationId);
        }
        convIds.addAll(safeList(chatMessageMapper.findRecentConversations(userId, 3)));
        for (String cid : convIds) {
            List<ChatMessage> messages = safeList(chatMessageMapper.findByConversationId(cid, userId));
            for (ChatMessage message : messages) {
                sb.append("user".equals(message.getRole()) ? "用户" : "AI")
                        .append(": ")
                        .append(message.getContent() != null ? message.getContent() : "")
                        .append("\n");
            }
        }
        return sb.toString();
    }

    private List<AgentReport> findNewLinkedAgentReports(String userId) {
        List<AgentReport> reports = new ArrayList<>();
        try {
            for (var agent : safeList(agentMapper.findLinkedByUserId(userId))) {
                AgentReport report = agentReportMapper.findLatestByAgentIdAndStatus(agent.getAgentId(), "new");
                if (report != null) {
                    reports.add(report);
                }
            }
        } catch (Exception e) {
            log.warn("load new agent reports failed: {}", e.getMessage());
        }
        return reports;
    }

    private String buildUpdateSkillPrompt(String oldInfoPackage, String recentDialog, List<AgentReport> newReports) {
        StringBuilder reportSb = new StringBuilder();
        for (AgentReport report : newReports) {
            var agent = agentMapper.selectById(report.getAgentId());
            reportSb.append("- Agent: ")
                    .append(agent != null && agent.getName() != null ? agent.getName() : report.getAgentId())
                    .append("\n  report_id: ").append(report.getReportId())
                    .append("\n  capability_changes: ").append(nullToEmpty(report.getCapabilityChanges()))
                    .append("\n  weakness_tags: ").append(nullToEmpty(report.getWeaknessTags()))
                    .append("\n  key_metrics: ").append(nullToEmpty(report.getKeyMetrics()))
                    .append("\n  tactical_suggestion: ").append(nullToEmpty(report.getTacticalSuggestion()))
                    .append("\n");
        }

        return """

                === 更新信息包 Skill ===
                你现在需要维护用户的唯一档案。请基于旧信息包、最近对话、当前规划、执行数据、变更记录以及本次可纳入的新 Agent 报告，
                生成一份完整的新版用户最新状态信息包，而不是增量片段。

                【旧信息包】
                %s

                【本次可纳入的新 Agent 报告】
                %s

                【最近对话】
                %s

                【要求】
                这份信息包将作为用户的唯一档案，在新对话或切换模型时传递给新的AI。新AI只能通过这份信息包了解用户，
                因此它必须足够详细和完整。旧信息包中仍然成立的信息必须保留；最近对话或新报告修正了旧信息时，用新信息覆盖旧信息。

                【必须覆盖以下维度，但不限于这些】
                1. 用户身份背景：用户是谁，起点如何
                2. 终极目标：想达成什么，时间线/截止时间
                3. 当前进度：已完成的部分，当前处于什么阶段
                4. 执行策略：整体安排，时间分配
                5. 优势与进展：哪些方面进展顺利
                6. 风险与挑战：哪些方面薄弱或滞后
                7. 调整历史（如有）：做过什么调整，原因
                8. 协作偏好：用户希望 AI 如何帮助自己
                9. 近期关键变化：最近确认发生变化的状态
                10. 每个定制 Agent 的最新报告：只纳入上方“本次可纳入的新 Agent 报告”，并用它替换旧信息包中同 Agent 的旧报告结论

                【格式要求】
                自然段落叙事，用流畅的叙述文写作，让一个完全不了解用户的AI读完就能无缝接手。
                不要输出 JSON，不要输出解释，不要输出任何额外元数据。
                请用以下边界包裹正文：
                ===INFO_PACKAGE===
                完整新版信息包正文
                ===/INFO_PACKAGE===
                """.formatted(
                oldInfoPackage == null || oldInfoPackage.isBlank() ? "暂无旧信息包" : oldInfoPackage,
                reportSb.isEmpty() ? "无" : reportSb.toString(),
                recentDialog
        );
    }

    private boolean reviewInfoPackage(String userId, String oldInfoPackage, String recentDialog, String newInfoPackage,
                                      List<AgentReport> newReports) {
        try {
            String reviewPrompt = """
                    你是用户信息包审查助手。请根据旧信息包、最近对话、当前系统上下文和本次新生成的信息包，
                    判断新信息包是否足够完整、是否保留旧信息包中仍然成立的重要事实、是否用最近确认的新信息覆盖了旧信息。

                    审查标准：
                    1. 必须覆盖身份背景、终极目标、当前进度、执行策略、优势与进展、风险与挑战、调整历史、协作偏好、近期关键变化。
                    2. 如果存在本次新 Agent 报告，新信息包必须纳入这些报告，并替换旧信息包中同 Agent 的旧报告结论。
                    3. 不能只输出一两句话，不能只是最近对话摘要，不能丢失旧信息包中仍然有效的关键背景。
                    4. 如果信息不足但旧信息包已有内容，应保留旧内容并说明当前状态未确认，而不是删除。

                    【旧信息包】
                    %s

                    【最近对话】
                    %s

                    【本次新 Agent 报告数量】
                    %d

                    【新信息包】
                    %s

                    只输出以下 JSON，不要 markdown：
                    {
                      "complete": true/false,
                      "issues": ["如果不完整，列出缺失或冲突点"]
                    }
                    """.formatted(
                    oldInfoPackage == null || oldInfoPackage.isBlank() ? "暂无旧信息包" : oldInfoPackage,
                    recentDialog,
                    newReports.size(),
                    newInfoPackage
            );
            String response = llmService.chatWithSystem(userId, reviewPrompt, "请审查新信息包是否完整");
            String json = stripMarkdownFence(response).trim();
            int start = json.indexOf("{");
            int end = json.lastIndexOf("}");
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }
            JsonNode root = objectMapper.readTree(json);
            boolean complete = root.has("complete") && root.get("complete").asBoolean(false);
            if (!complete) {
                log.warn("info package review failed: {}", root.has("issues") ? root.get("issues").toString() : "unknown");
            }
            return complete;
        } catch (Exception e) {
            log.warn("info package review failed: {}", e.getMessage());
            return false;
        }
    }

    private void saveFullInfoPackage(String userId, UserProfile profile, String infoPackage) {
        LocalDateTime now = LocalDateTime.now();
        if (profile == null) {
            profile = new UserProfile();
            profile.setUserId(userId);
            profile.setCreatedAt(now);
            profile.setVersion("v1.0");
        }
        profile.setSummary(infoPackage.trim());
        profile.setLastUpdated(now);
        profile.setVersion(incrementVersion(profile.getVersion() != null ? profile.getVersion() : "v1.0"));
        if (profile.getProfileId() != null) {
            userProfileMapper.updateById(profile);
        } else {
            userProfileMapper.insert(profile);
        }
    }

    private void promoteIncludedReports(List<AgentReport> reports) {
        LocalDateTime now = LocalDateTime.now();
        for (AgentReport report : reports) {
            try {
                agentReportMapper.archiveInInfoPackageByAgentIdExcept(report.getAgentId(), report.getReportId());
                report.setStatus("in_info_package");
                report.setSyncedAt(now);
                agentReportMapper.updateById(report);
            } catch (Exception e) {
                log.warn("promote agent report failed, reportId={}: {}", report.getReportId(), e.getMessage());
            }
        }
    }

    private String extractBetween(String text, String startMarker, String endMarker) {
        if (text == null) {
            return "";
        }
        int start = text.indexOf(startMarker);
        if (start < 0) {
            return "";
        }
        start += startMarker.length();
        int end = text.indexOf(endMarker, start);
        if (end < 0) {
            return text.substring(start).trim();
        }
        return text.substring(start, end).trim();
    }

    private String stripMarkdownFence(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("(?s)```(?:json)?\\s*", "").replace("```", "").trim();
    }

    private String incrementVersion(String version) {
        try {
            String[] parts = version.split("\\.");
            int major = Integer.parseInt(parts[0].substring(1));
            int minor = Integer.parseInt(parts[1]);
            return String.format("v%d.%d", major, minor + 1);
        } catch (Exception e) {
            return "v1.1";
        }
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}
