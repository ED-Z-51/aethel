package com.aethel.service;

import com.aethel.entity.UserApiKey;
import com.aethel.mapper.UserApiKeyMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class LLMService {

    @Value("${deepseek.api.key}")
    private String defaultApiKey;

    @Value("${deepseek.api.url}")
    private String defaultApiUrl;

    @Value("${deepseek.api.model:deepseek-chat}")
    private String defaultApiModel;

    private final UserApiKeyMapper userApiKeyMapper;

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(200, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取用户的自定义 API 配置（优先使用用户在设置页保存的 Key）
     */
    private ApiConfig resolveApiConfig(String userId) {
        // 先查用户自定义 API Key
        if (userId != null) {
            UserApiKey userKey = userApiKeyMapper.findActiveByUserId(userId);
            if (userKey != null && userKey.getApiKey() != null && !userKey.getApiKey().isBlank()) {
                String url = userKey.getApiUrl() != null && !userKey.getApiUrl().isBlank()
                        ? userKey.getApiUrl() : defaultApiUrl;
                String model = userKey.getModel() != null && !userKey.getModel().isBlank()
                        ? userKey.getModel() : defaultApiModel;
                log.info("使用用户自定义 API Key (model={})", model);
                return new ApiConfig(userKey.getApiKey(), url, model);
            }
        }
        // 回退到默认环境变量配置
        return new ApiConfig(defaultApiKey, defaultApiUrl, defaultApiModel);
    }

    public String chat(String message) throws IOException {
        return chat(null, message);
    }

    public String chat(String userId, String message) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));
        return doChat(messages, userId);
    }

    public String chatWithSystem(String systemPrompt, String userMessage) throws IOException {
        return chatWithSystem(null, systemPrompt, userMessage);
    }

    public String chatWithSystem(String userId, String systemPrompt, String userMessage) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));
        return doChat(messages, userId);
    }

    public String chatWithHistory(List<Map<String, String>> messages) throws IOException {
        return doChat(messages, null);
    }

    public String chatWithHistory(String userId, List<Map<String, String>> messages) throws IOException {
        return doChat(messages, userId);
    }

    private String doChat(List<Map<String, String>> messages, String userId) throws IOException {
        ApiConfig config = resolveApiConfig(userId);

        // 检查 API Key 是否为空
        if (config.apiKey == null || config.apiKey.isBlank()) {
            log.warn("DeepSeek API Key 未配置，请在环境变量 DEEPSEEK_API_KEY 或设置页中配置");
            throw new IOException("API Key 未配置，请在设置页中填入 DeepSeek API Key");
        }

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", config.model);
        requestBody.put("messages", messages);
        requestBody.put("temperature", 0.7);
        requestBody.put("max_tokens", 2048);

        String jsonBody = objectMapper.writeValueAsString(requestBody);

        RequestBody body = RequestBody.create(
                MediaType.parse("application/json"),
                jsonBody
        );

        Request request = new Request.Builder()
                .url(config.apiUrl)
                .addHeader("Authorization", "Bearer " + config.apiKey)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String responseBody = response.body() != null ? response.body().string() : "null";
                log.error("DeepSeek API call failed: HTTP {} body={}", response.code(), responseBody);
                throw new IOException("DeepSeek API call failed: HTTP " + response.code());
            }

            String responseBody = response.body() != null ? response.body().string() : "";
            JsonNode jsonNode = objectMapper.readTree(responseBody);

            return jsonNode.path("choices")
                    .path(0)
                    .path("message")
                    .path("content")
                    .asText();
        }
    }

    /** API 配置（Key、地址、模型名） */
    private record ApiConfig(String apiKey, String apiUrl, String model) {}
}