package com.aethel.controller;

import com.aethel.dto.request.ChatRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.dto.response.ChatResponse;
import com.aethel.service.LLMService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@Slf4j
@Tag(name = "规划Agent", description = "AI 规划助手相关接口")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentController {

    private final LLMService llmService;

    @Operation(summary = "AI 对话")
    @PostMapping("/chat")
    public ApiResponse<ChatResponse> chat(@RequestBody ChatRequest request) {
        try {
            String reply = llmService.chat(request.getMessage());
            ChatResponse data = new ChatResponse(reply, false, null);
            return ApiResponse.success(data);
        } catch (IOException e) {
            log.error("AI 对话失败: {}", e.getMessage());
            return ApiResponse.error("AI 服务暂时不可用，请稍后再试");
        }
    }
}