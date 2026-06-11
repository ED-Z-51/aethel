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

            // 使用前端传入的 conversationId，没有则按日生成
            String conversationId = request.getConversationId();
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = "chat_" + userId + "_" + LocalDate.now();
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
                    + "输出格式（严格 JSON，不要包含 markdown 代码块标记）：\n"
                    + "{\n"
                    + "  \"phases\": [\n"
                    + "    {\n"
                    + "      \"name\": \"阶段名称\",\n"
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

            return ApiResponse.success(Map.of(
                    "complete", false,
                    "message", "已补齐缺失维度，请确认",
                    "phases", objectMapper.treeToValue(filledPhases, List.class),
                    "phase_checks", phaseChecks
            ));

        } catch (Exception e) {
            log.error("检查规划草案失败", e);
            return ApiResponse.error("分类检查失败: " + e.getMessage());
        }
    }
}
