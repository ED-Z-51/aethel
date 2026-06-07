package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.dto.response.ChatResponse;
import com.aethel.entity.ChatMessage;
import com.aethel.service.LLMService;
import com.aethel.service.MemoryService;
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

            // 返回是否有画像供前端判断冷启动
            boolean hasProfile = memoryService.getUserProfile(userId) != null;
            ChatResponse data = new ChatResponse(reply, hasProfile,
                    hasProfile ? null : "COLD_START_NEEDED");
            return ApiResponse.success(data);
        } catch (IOException e) {
            log.error("AI 对话失败: {}", e.getMessage());
            return ApiResponse.error(400, e.getMessage());
        }
    }
}
