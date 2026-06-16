package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.dto.response.ChatResponse;
import com.aethel.entity.ChatMessage;
import com.aethel.service.LLMService;
import com.aethel.service.MemoryService;
import com.aethel.service.PlanningService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.UUID;

@Slf4j
@Tag(name = "规划Agent", description = "AI 规划助手相关接口")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentController {

    private final LLMService llmService;
    private final MemoryService memoryService;
    private final PlanningService planningService;
    private final ObjectMapper objectMapper;

    @Operation(summary = "AI 对话（v2.1 — 带历史上下文 + 用户画像）")
    @PostMapping("/chat")
    public ApiResponse<ChatResponse> chat(@RequestBody ChatRequest request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();

            // 使用前端传入的 conversationId，没有则自动生成 UUID
            String conversationId = request.getConversationId();
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = UUID.randomUUID().toString();
            }

            // v2.1: 加载该会话的历史消息
            List<ChatMessage> history = memoryService.getConversationMessages(conversationId, userId);
            List<Map<String, String>> messages = new ArrayList<>();

            // 1) System Prompt（用户画像 + 规划 + 执行数据）
            String systemPrompt = memoryService.assembleSystemPrompt(userId);
            messages.add(Map.of("role", "system", "content", systemPrompt));

            // 2) 历史消息（保留上下文）
            for (ChatMessage msg : history) {
                messages.add(Map.of("role", msg.getRole(), "content", msg.getContent()));
            }

            // 3) 当前用户消息
            messages.add(Map.of("role", "user", "content", request.getMessage()));

            // 保存用户消息到数据库
            memoryService.saveMessage(userId, conversationId, "user", request.getMessage());

            // 调用 LLM（传完整消息列表）
            String reply = llmService.chatWithHistory(userId, messages);

            // 保存 AI 回复
            memoryService.saveMessage(userId, conversationId, "assistant", reply);

            // Fix 8: 自笔记 — 每5条消息+≥2h触发AI总结更新画像
            memoryService.maybeTriggerSelfNote(userId, conversationId);

            // 返回是否有画像供前端判断冷启动
            boolean hasProfile = memoryService.getUserProfile(userId) != null;
            ChatResponse data = new ChatResponse(reply, hasProfile,
                    hasProfile ? null : "COLD_START_NEEDED");
            return ApiResponse.success(data);
        } catch (IOException e) {
            log.error("AI 对话失败(IO异常): {}", e.getMessage());
            return ApiResponse.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("AI 对话失败(未知异常): {}", e.getMessage(), e);
            return ApiResponse.error(500, "AI 服务暂时不可用，请稍后再试");
        }
    }

    @Operation(summary = "从对话中提取规划草案", description = "基于当前对话历史和用户画像，让AI提取/生成一份规划草案（纯JSON，无标签）。用于前端「确认AI规划」按钮。")
    @PostMapping("/extract-plan")
    public ApiResponse<?> extractPlan(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            // 同时支持 snake_case 和 camelCase
            String conversationId = (String) request.get("conversation_id");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = (String) request.get("conversationId");
            }
            if (conversationId == null || conversationId.isBlank()) {
                return ApiResponse.error("conversation_id 不能为空");
            }

            // 1. 加载 private agent 的完整 System Prompt（用户画像 + 规划 + 执行数据 + 调整记录）
            String systemPrompt = memoryService.assembleSystemPrompt(userId);

            // 2. 读取该会话的历史消息
            List<ChatMessage> history = memoryService.getConversationMessages(conversationId, userId);
            StringBuilder conversationText = new StringBuilder();
            for (ChatMessage msg : history) {
                conversationText.append(msg.getRole()).append(": ").append(msg.getContent()).append("\n");
            }
            if (conversationText.isEmpty()) {
                return ApiResponse.error("对话历史为空，无法提取规划");
            }

            // 3. 构造提取指令：用 JSON 生成器角色，避免与私人 Agent 角色冲突
            String extractPrompt = "你是一个 JSON 生成器。根据以下对话历史，输出一个完整的规划草案 JSON。"
                    + "只输出 JSON，不要有任何其他文字。\n\n对话历史：\n" + conversationText
                    + "\n\nJSON 格式：{\"goal\":\"...\",\"duration_weeks\":数字,\"daily_hours\":数字,\"phases\":[{\"name\":\"...\",\"description\":\"...\",\"week_start\":1,\"week_end\":4,\"daily_hours\":数字,\"goals\":[{\"title\":\"...\",\"target\":\"...\"}],\"daily_tasks\":[{\"title\":\"...\",\"estimated_minutes\":30}],\"milestones\":[{\"date\":\"YYYY-MM-DD\",\"title\":\"...\"}]}]}"
                    + "（当前日期 " + java.time.LocalDate.now() + "，所有里程碑日期必须使用当前日期之后的日期）";

            // 4. 调用 LLM（纯 JSON 角色，不含私人 Agent 的 System Prompt）
            String llmReply = llmService.chatWithSystem(extractPrompt, "生成 JSON");

            // 5. 清理响应：移除可能的 markdown 代码块或多余字符
            String cleanJson = llmReply;
            if (cleanJson.contains("```")) {
                cleanJson = cleanJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
            }
            // 尝试找到第一个 { 和最后一个 }
            int braceStart = cleanJson.indexOf("{");
            int braceEnd = cleanJson.lastIndexOf("}");
            if (braceStart != -1 && braceEnd > braceStart) {
                cleanJson = cleanJson.substring(braceStart, braceEnd + 1);
            }

            // 6. 解析 JSON，失败则重试一次（用带用户画像的完整信息）
            Map<String, Object> planDraft = null;
            try {
                planDraft = objectMapper.readValue(cleanJson, LinkedHashMap.class);
            } catch (Exception e1) {
                log.warn("extract-plan 首次解析失败，重试一次: {}", e1.getMessage());
                // 重试：改用完整用户信息辅助提取
                String retryPrompt = systemPrompt + "\n\n"
                        + "【提取规划指令】\n"
                        + "请根据以上用户信息（画像+规划+执行数据）以及下面的对话历史，提取或生成一份完整的学习规划草案。\n\n"
                        + "规则：\n"
                        + "1. 如果对话中已明确规划内容，直接提取；如果还不明确，根据用户目标合理规划\n"
                        + "2. 每个阶段必须包含三类内容：goals（阶段目标）、daily_tasks（每日任务）、milestones（里程碑事件）\n"
                        + "3. 三个数组都不能为空\n\n"
                        + "【输出要求——严格遵循】\n"
                        + "只输出纯 JSON，不要加任何其他文字、不要加 markdown 代码块、不要加 [SAVE_PLAN] 或 [/SAVE_PLAN] 标签。\n"
                        + "JSON 格式：\n"
                        + "{\n"
                        + "  \"goal\": \"用户终极目标\",\n"
                        + "  \"duration_weeks\": 数字,\n"
                        + "  \"daily_hours\": 数字,\n"
                        + "  \"phases\": [\n"
                        + "    {\n"
                        + "      \"name\": \"阶段名称\",\n"
                        + "      \"description\": \"阶段描述\",\n"
                        + "      \"week_start\": 1,\n"
                        + "      \"week_end\": 4,\n"
                        + "      \"daily_hours\": 数字,\n"
                        + "      \"goals\": [{\"title\": \"科目\", \"target\": \"达成的程度\"}],\n"
                        + "      \"daily_tasks\": [{\"title\": \"具体任务\", \"estimated_minutes\": 30}],\n"
                        + "      \"milestones\": [{\"date\": \"YYYY-MM-DD\", \"title\": \"事件名\"}]\n"
                        + "    }\n"
                        + "  ]\n"
                        + "}\n\n"
                        + "【重要：当前日期为 " + java.time.LocalDate.now() + "，所有里程碑日期必须使用当前日期之后的日期】\n\n"
                        + "对话历史：\n" + conversationText;
                String retryReply = llmService.chatWithSystem(userId, retryPrompt, "请根据以上信息生成规划草案");
                String retryClean = retryReply;
                if (retryClean.contains("```")) {
                    retryClean = retryClean.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                }
                int rs = retryClean.indexOf("{");
                int re = retryClean.lastIndexOf("}");
                if (rs != -1 && re > rs) {
                    retryClean = retryClean.substring(rs, re + 1);
                }
                try {
                    planDraft = objectMapper.readValue(retryClean, LinkedHashMap.class);
                } catch (Exception e2) {
                    log.error("extract-plan 重试解析也失败: {}", e2.getMessage());
                    return ApiResponse.error("AI 生成的规划格式有误，请稍后再试或重新描述目标");
                }
            }

            // 7. 确保 phases 不为空
            if (planDraft != null) {
                List<?> phases = (List<?>) planDraft.getOrDefault("phases", List.of());
                if (phases.isEmpty()) {
                    return ApiResponse.error("AI 未能生成有效的规划内容，请重新描述目标");
                }
            }

            return ApiResponse.success(planDraft);

        } catch (Exception e) {
            log.error("extract-plan 失败: {}", e.getMessage(), e);
            return ApiResponse.error("提取规划失败: " + e.getMessage());
        }
    }

    @Operation(summary = "检查规划草案分类（不保存）", description = "检查AI输出的规划是否覆盖三类，补齐缺失维度，返回给用户确认后再保存。")
    @PostMapping("/check-draft")
    public ApiResponse<?> checkDraft(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> phases = (List<Map<String, Object>>) request.get("phases");
            if (phases == null || phases.isEmpty()) {
                return ApiResponse.error("phases 不能为空");
            }

            // 检查每个阶段是否有三段结构
            boolean allComplete = true;
            List<Map<String, Object>> phaseChecks = new ArrayList<>();
            for (Map<String, Object> phase : phases) {
                Map<String, Object> check = new LinkedHashMap<>();
                check.put("name", phase.get("name"));
                List<?> goals = (List<?>) phase.getOrDefault("goals", List.of());
                List<?> daily = (List<?>) phase.getOrDefault("daily_tasks", List.of());
                List<?> ms = (List<?>) phase.getOrDefault("milestones", List.of());
                check.put("has_goals", !goals.isEmpty());
                check.put("has_daily_tasks", !daily.isEmpty());
                check.put("has_milestones", !ms.isEmpty());
                if (goals.isEmpty() || daily.isEmpty() || ms.isEmpty()) {
                    allComplete = false;
                }
                phaseChecks.add(check);
            }

            if (allComplete) {
                // 三类齐全 → 直接返回，前端可立即保存
                return ApiResponse.success(Map.of(
                        "complete", true,
                        "message", "三类齐全，可直接保存",
                        "phases", phases,
                        "phase_checks", phaseChecks
                ));
            }

            // 有缺失维度 → 调用 AI 补齐
            String prompt = "你是一个学习规划分类助手。以下规划内容缺少部分维度，请补充完整。\n\n"
                    + "维度说明：\n"
                    + "  - phase_goal：阶段目标（该阶段结束时要达到的程度）\n"
                    + "  - daily_recurring：每日重复执行的具体任务\n"
                    + "  - milestone：有具体日期的重要事件\n\n"
                    + "规则：\n"
                    + "1. 保留每个阶段原有的 description、week_start、week_end 字段不变\n"
                    + "2. 只补充缺失的 goals、daily_tasks、milestones 内容\n"
                    + "3. 如果某个维度已有内容，不要重复添加\n\n"
                    + "输出格式（严格 JSON，不要包含 markdown 代码块标记）：\n"
                    + "{\n"
                    + "  \"phases\": [\n"
                    + "    {\n"
                    + "      \"name\": \"阶段名称\",\n"
                    + "      \"description\": \"阶段描述\",\n"
                    + "      \"week_start\": 1,\n"
                    + "      \"week_end\": 4,\n"
                    + "      \"goals\": [{\"title\": \"科目\", \"target\": \"达成的程度\"}],\n"
                    + "      \"daily_tasks\": [{\"title\": \"任务\", \"estimated_minutes\": 数字}],\n"
                    + "      \"milestones\": [{\"date\": \"YYYY-MM-DD\", \"title\": \"事件\"}]\n"
                    + "    }\n"
                    + "  ]\n"
                    + "}";

            String jsonStr = objectMapper.writeValueAsString(phases);
            String userMsg = "请检查并补齐以下规划内容，确保每个阶段都有 goals、daily_tasks、milestones 三个维度：\n" + jsonStr;

            String llmResponse = llmService.chatWithSystem(userId, prompt, userMsg);
            String cleanJson = llmResponse.contains("```")
                    ? llmResponse.replaceAll("(?s)```(?:json)?\\s*", "").trim()
                    : llmResponse;

            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(cleanJson);
            com.fasterxml.jackson.databind.JsonNode filledPhases = root.get("phases");

            // 合并：只将 AI 补齐的分类内容写回原始 phases，保留原有字段
            List<Map<String, Object>> mergedPhases = new ArrayList<>();
            if (filledPhases != null && filledPhases.isArray()) {
                for (int i = 0; i < filledPhases.size() && i < phases.size(); i++) {
                    Map<String, Object> original = phases.get(i);
                    com.fasterxml.jackson.databind.JsonNode filled = filledPhases.get(i);
                    Map<String, Object> merged = new LinkedHashMap<>(original);
                    // 仅替换原本缺失的分类，已有内容保持不动
                    Map<String, Object> check = i < phaseChecks.size() ? phaseChecks.get(i) : Map.of();
                    if (Boolean.FALSE.equals(check.get("has_goals")) && filled.has("goals"))
                        merged.put("goals", objectMapper.treeToValue(filled.get("goals"), List.class));
                    if (Boolean.FALSE.equals(check.get("has_daily_tasks")) && filled.has("daily_tasks"))
                        merged.put("daily_tasks", objectMapper.treeToValue(filled.get("daily_tasks"), List.class));
                    if (Boolean.FALSE.equals(check.get("has_milestones")) && filled.has("milestones"))
                        merged.put("milestones", objectMapper.treeToValue(filled.get("milestones"), List.class));
                    mergedPhases.add(merged);
                }
            }

            return ApiResponse.success(Map.of(
                    "complete", false,
                    "message", "已补齐缺失维度，请确认",
                    "phases", mergedPhases.isEmpty() ? objectMapper.treeToValue(filledPhases, List.class) : mergedPhases,
                    "phase_checks", phaseChecks
            ));

        } catch (Exception e) {
            log.error("检查规划草案失败", e);
            return ApiResponse.error("分类检查失败: " + e.getMessage());
        }
    }

    @Operation(summary = "总结日报", description = "AI 聚合今日数据生成日报 + 调整询问。首批实现的核心闭环端点。")
    @PostMapping("/daily-review")
    public ApiResponse<?> dailyReview() {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String userKey = "dr_" + userId;

            // 防止重复点击（多次点击只触发一次 LLM）
            if (dailyReviewLocks.containsKey(userKey) && dailyReviewLocks.get(userKey)) {
                return ApiResponse.error("正在生成日报，请稍候");
            }
            dailyReviewLocks.put(userKey, true);

            try {
                // 1. 组装完整 prompt（System Prompt + 今日数据 + 日报指令）
                String reviewPrompt = memoryService.assembleDailyReviewPrompt(userId);

                // 2. 调 LLM（200s 超时，跟 chat 端点一致）
                String llmReply = llmService.chatWithSystem(userId, reviewPrompt,
                        "请生成今日日报总结");

                // 3. 解析 LLM 响应
                String cleanReply = llmReply;
                // 提取 ===DAILY_REPORT_JSON=== 包裹的 JSON
                String reportJson = null;
                int jsonStart = llmReply.indexOf("===DAILY_REPORT_JSON===");
                if (jsonStart != -1) {
                    int contentStart = jsonStart + "===DAILY_REPORT_JSON===".length();
                    int jsonEnd = llmReply.indexOf("===/DAILY_REPORT_JSON===", contentStart);
                    if (jsonEnd == -1) jsonEnd = llmReply.length();
                    reportJson = llmReply.substring(contentStart, jsonEnd).trim();
                    // 去掉日报 JSON 部分，只保留自然语言日报文本
                    cleanReply = llmReply.substring(0, jsonStart).trim();
                }

                // 提取 [SAVE_PLAN] 规划（分支 B 需要调整时 AI 输出的调整方案）
                String planJson = null;
                int spStart = llmReply.indexOf("[SAVE_PLAN]");
                if (spStart != -1) {
                    int closeTag = llmReply.indexOf("[/SAVE_PLAN]", spStart);
                    int contentStart = spStart + "[SAVE_PLAN]".length();
                    if (closeTag != -1) {
                        planJson = llmReply.substring(contentStart, closeTag).trim();
                    } else {
                        int braceStart = llmReply.indexOf("{", contentStart);
                        int braceEnd = llmReply.lastIndexOf("}");
                        if (braceStart != -1 && braceEnd > braceStart) {
                            planJson = llmReply.substring(braceStart, braceEnd + 1).trim();
                        }
                    }
                    // 从回复中移除 [SAVE_PLAN] 部分（前端已有卡片展示逻辑）
                    cleanReply = llmReply.substring(0, spStart).trim();
                }

                // 4. 解析 JSON
                Map<String, Object> jsonData = new LinkedHashMap<>();
                if (reportJson != null) {
                    // 清理可能的 markdown 代码块
                    if (reportJson.contains("```")) {
                        reportJson = reportJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                    }
                    // 只取第一个 { 到最后一个 }
                    int bs = reportJson.indexOf("{");
                    int be = reportJson.lastIndexOf("}");
                    if (bs != -1 && be > bs) {
                        reportJson = reportJson.substring(bs, be + 1);
                    }
                    try {
                        jsonData = objectMapper.readValue(reportJson, LinkedHashMap.class);
                    } catch (Exception e) {
                        log.warn("解析日报JSON失败: {}", e.getMessage());
                        jsonData = new LinkedHashMap<>();
                        jsonData.put("date", LocalDate.now().toString());
                    }
                }

                // 5. 检测是否需要询问调整
                boolean adjustmentAsked = false;
                if (jsonData.containsKey("adjustment_asked")) {
                    Object adj = jsonData.get("adjustment_asked");
                    adjustmentAsked = adj instanceof Boolean ? (Boolean) adj : "true".equals(String.valueOf(adj));
                }

                // 6. 存储日报上下文（供 process 端点使用）
                boolean hasReportSuggestions = false;
                String reportSuggestionSummary = "";
                if (jsonData.containsKey("has_report_suggestions")) {
                    Object hrs = jsonData.get("has_report_suggestions");
                    hasReportSuggestions = hrs instanceof Boolean ? (Boolean) hrs : "true".equals(String.valueOf(hrs));
                }
                if (jsonData.containsKey("report_suggestion_summary")) {
                    reportSuggestionSummary = String.valueOf(jsonData.getOrDefault("report_suggestion_summary", ""));
                }
                Map<String, Object> context = new LinkedHashMap<>();
                context.put("has_report_suggestions", hasReportSuggestions);
                context.put("report_suggestion_summary", reportSuggestionSummary);
                context.put("daily_reply", cleanReply);
                context.put("daily_json", jsonData);
                context.put("adjustment_asked", adjustmentAsked);
                dailyReviewContexts.put(userId, context);

                // 7. 返回给前端
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("reply", cleanReply);
                result.put("json_data", jsonData);
                result.put("has_report", true);

                // 如果有规划调整方案，一并返回
                if (planJson != null && !planJson.isBlank()) {
                    try {
                        String normalized = planJson.replace("\n", "").replaceAll("\\s+", " ")
                                .replaceAll(",\\s*([}\\]])", "$1");
                        Object planDraft = objectMapper.readValue(normalized, Object.class);
                        result.put("plan_draft", planDraft);
                    } catch (Exception e) {
                        log.warn("解析日报 SAVE_PLAN 失败: {}", e.getMessage());
                        result.put("plan_draft_raw", planJson);
                    }
                }

                // 不需要调整时，告诉前端跳过询问面板
                if (!adjustmentAsked) {
                    result.put("auto_finalize", true);
                }

                return ApiResponse.success(result);

            } finally {
                dailyReviewLocks.put(userKey, false);
            }

        } catch (IOException e) {
            log.error("daily-review LLM调用失败: {}", e.getMessage());
            // 降级：返回原始聚合数据
            Map<String, Object> fallback = memoryService.buildFallbackDailyReport(
                    SecurityContextHolder.getContext().getAuthentication().getName());
            return ApiResponse.success(Map.of(
                    "reply", "AI 洞察暂时不可用，以下为今日数据概览：",
                    "json_data", fallback,
                    "has_report", true,
                    "fallback", true
            ));
        } catch (Exception e) {
            log.error("daily-review 失败: {}", e.getMessage(), e);
            return ApiResponse.error("生成日报失败: " + e.getMessage());
        }
    }

    @Operation(summary = "处理用户对日报调整询问的回复", description = "完整决策树：用户回复后走对应分支（A-1/A-2/B-1-a/B-1-b/B-2-a/B-2-b），返回 action 和可选的调整方案。")
    @PostMapping("/daily-review/process")
    public ApiResponse<?> processDailyReview(@RequestBody Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            // 同时支持 snake_case 和 camelCase
            String userResponse = (String) request.getOrDefault("user_response", "");
            if (userResponse.isBlank()) {
                userResponse = (String) request.getOrDefault("userResponse", "");
            }
            if (userResponse.isBlank()) {
                return ApiResponse.error("user_response 不能为空");
            }

            // 获取之前存储的日报上下文
            Map<String, Object> context = dailyReviewContexts.getOrDefault(userId, Map.of());
            boolean hasReportSuggestions = (boolean) context.getOrDefault("has_report_suggestions", false);
            String reportSuggestionSummary = (String) context.getOrDefault("report_suggestion_summary", "");

            // 1. 组装决策树 prompt
            String processPrompt = memoryService.assembleDailyProcessPrompt(
                    userId, userResponse, hasReportSuggestions, reportSuggestionSummary);

            // 2. 调 LLM（200s 超时）
            String llmReply = llmService.chatWithSystem(userId, processPrompt,
                    "请根据用户回复走对应决策树分支");

            // 3. 解析结果
            String cleanReply = llmReply;

            // 提取 [SAVE_PLAN] 规划（如果有）
            String planJson = null;
            int spStart = llmReply.indexOf("[SAVE_PLAN]");
            if (spStart != -1) {
                int closeTag = llmReply.indexOf("[/SAVE_PLAN]", spStart);
                int contentStart = spStart + "[SAVE_PLAN]".length();
                if (closeTag != -1) {
                    planJson = llmReply.substring(contentStart, closeTag).trim();
                } else {
                    // 无结束标签
                    int braceStart = llmReply.indexOf("{", contentStart);
                    int braceEnd = llmReply.lastIndexOf("}");
                    if (braceStart != -1 && braceEnd > braceStart) {
                        planJson = llmReply.substring(braceStart, braceEnd + 1).trim();
                    }
                }
                // 从回复中移除 [SAVE_PLAN] 部分（前端已有卡片展示逻辑）
                cleanReply = llmReply.substring(0, spStart).trim();
            }

            // 提取 ===PROCESS_RESULT===
            String action = "finalize";
            String reasoning = "";
            int prStart = llmReply.indexOf("===PROCESS_RESULT===");
            if (prStart != -1) {
                int contentStart = prStart + "===PROCESS_RESULT===".length();
                int prEnd = llmReply.indexOf("===/PROCESS_RESULT===", contentStart);
                if (prEnd == -1) prEnd = llmReply.length();
                String prJson = llmReply.substring(contentStart, prEnd).trim();
                if (prJson.contains("```")) {
                    prJson = prJson.replaceAll("(?s)```(?:json)?\\s*", "").trim();
                }
                int bs = prJson.indexOf("{");
                int be = prJson.lastIndexOf("}");
                if (bs != -1 && be > bs) {
                    prJson = prJson.substring(bs, be + 1);
                }
                try {
                    Map<String, Object> prData = objectMapper.readValue(prJson, LinkedHashMap.class);
                    action = (String) prData.getOrDefault("action", "finalize");
                    reasoning = (String) prData.getOrDefault("reasoning", "");
                } catch (Exception e) {
                    log.warn("解析 PROCESS_RESULT 失败: {}", e.getMessage());
                }
                // 从回复中移除 PROCESS_RESULT 标签
                cleanReply = cleanReply.replaceAll("===PROCESS_RESULT===[\\s\\S]*?===/PROCESS_RESULT===", "").trim();
            }

            // 4. 构建返回
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("reply", cleanReply);
            result.put("action", action); // finalize / show_plan / user_adjust
            result.put("reasoning", reasoning);
            result.put("has_report_suggestions", hasReportSuggestions);

            // 如果有规划草案，解析并返回
            if (planJson != null && !planJson.isBlank()) {
                try {
                    String normalized = planJson.replace("\n", "").replaceAll("\\s+", " ")
                            .replaceAll(",\\s*([}\\]])", "$1");
                    Object planDraft = objectMapper.readValue(normalized, Object.class);
                    result.put("plan_draft", planDraft);
                } catch (Exception e) {
                    log.warn("解析 decision tree SAVE_PLAN 失败: {}", e.getMessage());
                    // 返回原始 JSON 文本，前端可以尝试解析
                    result.put("plan_draft_raw", planJson);
                }
            }

            return ApiResponse.success(result);

        } catch (IOException e) {
            log.error("daily-review/process LLM调用失败: {}", e.getMessage());
            return ApiResponse.error("AI 处理失败，请重试或直接确认日报: " + e.getMessage());
        } catch (Exception e) {
            log.error("daily-review/process 失败: {}", e.getMessage(), e);
            return ApiResponse.error("处理回复失败: " + e.getMessage());
        }
    }

    @Operation(summary = "日报完成确认", description = "用户确认日报后，执行 ⑧⑨⑩：保存日报 + 更新信息包 + 清除Agent报告")
    @PostMapping("/daily-review/finalize")
    public ApiResponse<?> finalizeDailyReview(@RequestBody(required = false) Map<String, Object> request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            LocalDate today = LocalDate.now();

            // 从请求中获取日报数据
            String reply = (String) request.getOrDefault("reply", "");
            @SuppressWarnings("unchecked")
            Map<String, Object> jsonData = (Map<String, Object>) request.getOrDefault("json_data", Map.of());

            String aiInsight = (String) jsonData.getOrDefault("ai_insight", reply);
            if (aiInsight == null || aiInsight.isBlank()) aiInsight = reply;

            String adjustmentSummary = (String) request.getOrDefault("adjustment_summary", "");

            // 防止重复 finalize
            if (memoryService.hasDailyReportToday(userId)) {
                return ApiResponse.success(Map.of("already_finalized", true, "message", "今日日报已保存"));
            }

            // ⑧ 保存日报到 daily_reports 表
            String contentJson = objectMapper.writeValueAsString(Map.of(
                    "reply", reply,
                    "json_data", jsonData
            ));
            memoryService.saveDailyReport(userId, today, contentJson, aiInsight, adjustmentSummary);

            // ⑨ 更新信息包（user_profiles）：取日报 JSON 中的 profile_updates
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> profileUpdates = (java.util.Map<String, Object>)
                    jsonData.getOrDefault("profile_updates", new java.util.LinkedHashMap<>());
            memoryService.updateProfileFromDailyReport(userId, aiInsight, profileUpdates);

            // ⑩ 清除已同步的 Agent 报告
            memoryService.clearSyncedAgentReports(userId);

            log.info("用户 {} 日报 finalize 完成（⑧⑨⑩）", userId);

            return ApiResponse.success(Map.of(
                    "saved", true,
                    "report_date", today.toString(),
                    "message", "日报已保存"
            ));

        } catch (Exception e) {
            log.error("finalize 日报失败: {}", e.getMessage(), e);
            return ApiResponse.error("保存日报失败: " + e.getMessage());
        }
    }

    /** 防重复点击锁：daily-review 锁 Map */
    private final java.util.concurrent.ConcurrentMap<String, Boolean> dailyReviewLocks =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 日报上下文存储：供 process 端点获取 daily-review 生成的上下文 */
    private final java.util.concurrent.ConcurrentMap<String, Map<String, Object>> dailyReviewContexts =
            new java.util.concurrent.ConcurrentHashMap<>();
}
