package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.dto.response.ChatResponse;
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

@Slf4j
@Tag(name = "规划Agent", description = "AI 规划助手相关接口")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentController {

    private final LLMService llmService;
    private final MemoryService memoryService;

    @Operation(summary = "AI 对话（v2.0 — 自动加载用户画像）")
    @PostMapping("/chat")
    public ApiResponse<ChatResponse> chat(@RequestBody ChatRequest request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();

            // 按日期分组会话（同一天的对话属于同一会话）
            String conversationId = "chat_" + userId + "_" + LocalDate.now();

            // 保存用户消息
            memoryService.saveMessage(userId, conversationId, "user", request.getMessage());

            // v2.0: 加载用户画像到 System Prompt，传入 userId 以使用用户自定义 API Key
            String systemPrompt = memoryService.assembleSystemPrompt(userId);
            String reply = llmService.chatWithSystem(userId, systemPrompt, request.getMessage());

            // 保存 AI 回复
            memoryService.saveMessage(userId, conversationId, "assistant", reply);

            // v2.0: 返回是否有画像，让前端可以判断是否展示冷启动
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
