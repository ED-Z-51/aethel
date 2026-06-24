/*
 * ============================================================================
 * LLMService.java — 大模型 API 调用服务
 * ============================================================================
 *
 * 【功能定位】
 * 封装所有对大模型 API 的调用（目前使用 DeepSeek，但架构上可切换任意模型）：
 *   ① chatWithSystem() — 带 System Prompt 的对话
 *   ② chatWithHistory() — 带完整消息列表的对话
 *   ③ resolveApiConfig() — API Key 解析（用户自定义 → 环境变量）
 *
 * 【答辩要点——多模型切换】
 * 用户可在前端设置页配置自己的 API Key、API 地址、模型名。
 * resolveApiConfig() 的查询优先级：
 *   ① user_api_keys 表（用户自定义配置）→ 优先使用
 *   ② 环境变量/application.yml → 兜底
 * 这样每个用户可以用不同的模型（DeepSeek/GPT/Claude），互不影响。
 *
 * 【技术细节】
 * - 使用 OkHttp 发送 HTTP POST 请求到 OpenAI 兼容接口
 * - 超时配置：connect 30s / read 120s / write 30s
 * - readTimeout 从 60s→120s（Session 11 修复，解决网络不稳定时的误报）
 * ============================================================================
 */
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

    // application.yml 中的默认配置（环境变量回退）
    @Value("${deepseek.api.key}")
    private String defaultApiKey;

    @Value("${deepseek.api.url}")
    private String defaultApiUrl;

    @Value("${deepseek.api.model:deepseek-chat}")
    private String defaultApiModel;

    private final UserApiKeyMapper userApiKeyMapper;

    // OkHttp 客户端：120s 读超时（足够处理长文本回复）
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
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