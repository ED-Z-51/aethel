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

    private final UserApiKeyMapper userApiKeyMapper;

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取用户的有效 API Key 和 URL。
     * 用户自定义 key 优先，未设置则使用服务端默认的 DeepSeek。
     */
    private ApiConfig resolveConfig(String userId) {
        if (userId != null) {
            UserApiKey userKey = userApiKeyMapper.findActiveByUserId(userId);
            if (userKey != null && userKey.getApiKey() != null && !userKey.getApiKey().isBlank()) {
                String url = userKey.getApiUrl();
                if (url == null || url.isBlank()) {
                    url = defaultApiUrl;
                }
                String model = userKey.getModel();
                if (model == null || model.isBlank()) {
                    model = "deepseek-chat";
                }
                log.debug("使用用户自定义 Key: provider={}, model={}", userKey.getProvider(), model);
                return new ApiConfig(userKey.getApiKey(), url, model);
            }
        }
        return new ApiConfig(defaultApiKey, defaultApiUrl, "deepseek-chat");
    }

    public String chat(String message) throws IOException {
        return chat(message, null);
    }

    public String chat(String message, String userId) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));
        ApiConfig config = resolveConfig(userId);
        return doChat(messages, config);
    }

    public String chatWithSystem(String systemPrompt, String userMessage) throws IOException {
        return chatWithSystem(systemPrompt, userMessage, null);
    }

    public String chatWithSystem(String systemPrompt, String userMessage, String userId) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));
        ApiConfig config = resolveConfig(userId);
        return doChat(messages, config);
    }

    public String chatWithHistory(List<Map<String, String>> messages) throws IOException {
        return chatWithHistory(messages, null);
    }

    public String chatWithHistory(List<Map<String, String>> messages, String userId) throws IOException {
        ApiConfig config = resolveConfig(userId);
        return doChat(messages, config);
    }

    private String doChat(List<Map<String, String>> messages, ApiConfig config) throws IOException {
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

    private record ApiConfig(String apiKey, String apiUrl, String model) {}

    public String chat(String message) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "user", "content", message));
        return doChat(messages);
    }

    public String chatWithSystem(String systemPrompt, String userMessage) throws IOException {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", userMessage));
        return doChat(messages);
    }

    public String chatWithHistory(List<Map<String, String>> messages) throws IOException {
        return doChat(messages);
    }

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

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String responseBody = response.body() != null ? response.body().string() : "null";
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
}