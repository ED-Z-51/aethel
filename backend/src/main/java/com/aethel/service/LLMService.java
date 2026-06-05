package com.aethel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class LLMService {

    @Value("${deepseek.api.key}")
    private String apiKey;

    @Value("${deepseek.api.url}")
    private String apiUrl;

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 发送对话消息到 DeepSeek API，返回 AI 回复内容
     *
     * @param message 用户消息
     * @return AI 回复文本
     * @throws IOException API 调用失败时抛出
     */
    public String chat(String message) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));

        return doChat(messages);
    }

    /**
     * 发送带系统提示词的对话消息
     *
     * @param systemPrompt 系统提示词
     * @param userMessage  用户消息
     * @return AI 回复文本
     * @throws IOException API 调用失败时抛出
     */
    public String chatWithSystem(String systemPrompt, String userMessage) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));

        return doChat(messages);
    }

    /**
     * 发送多轮对话消息
     *
     * @param messages 消息列表（支持 system/user/assistant 角色）
     * @return AI 回复文本
     * @throws IOException API 调用失败时抛出
     */
    public String chatWithHistory(List<Map<String, String>> messages) throws IOException {
        return doChat(messages);
    }

    /**
     * 通用的 DeepSeek API 调用方法
     */
    private String doChat(List<Map<String, String>> messages) throws IOException {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "deepseek-chat");
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2048);

        String jsonBody = objectMapper.writeValueAsString(requestBody);

        RequestBody body = RequestBody.create(
                MediaType.parse("application/json"),
                jsonBody
        );

        Request request = new Request.Builder()
                .url(apiUrl)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        log.debug("DeepSeek API 请求: model=deepseek-chat, messages={}", messages.size());

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String responseBody = response.body() != null ? response.body().string() : "null";
                log.error("DeepSeek API 调用失败: status={}, body={}", response.code(), responseBody);
                throw new IOException("DeepSeek API 调用失败: HTTP " + response.code());
            }

            String responseBody = response.body() != null ? response.body().string() : "";
            JsonNode jsonNode = objectMapper.readTree(responseBody);

            String content = jsonNode.path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asText();

            log.debug("DeepSeek API 响应成功: content_length={}", content.length());
            return content;
        }
    }
}