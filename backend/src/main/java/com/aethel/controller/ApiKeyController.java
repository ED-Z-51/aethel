package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.UserApiKey;
import com.aethel.mapper.UserApiKeyMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@Tag(name = "API Key", description = "用户自定义大模型 API Key 管理")
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ApiKeyController {

    private final UserApiKeyMapper userApiKeyMapper;

    @Operation(summary = "获取用户的 API Key 配置")
    @GetMapping("/api-key")
    public ApiResponse<?> getApiKey() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        UserApiKey key = userApiKeyMapper.findActiveByUserId(userId);
        if (key == null) {
            return ApiResponse.success(Map.of("hasCustomKey", false, "provider", "deepseek"));
        }
        return ApiResponse.success(Map.of(
                "hasCustomKey", true,
                "provider", key.getProvider(),
                "model", key.getModel() != null ? key.getModel() : "",
                "api_url", key.getApiUrl() != null ? key.getApiUrl() : ""
        ));
    }

    @Operation(summary = "保存用户的 API Key")
    @PostMapping("/api-key")
    public ApiResponse<?> saveApiKey(@RequestBody Map<String, String> body) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        String apiKey = body.get("api_key");
        String model = body.getOrDefault("model", "");
        String apiUrl = body.getOrDefault("api_url", "");

        if (apiKey == null || apiKey.isBlank()) {
            return ApiResponse.error("API Key 不能为空");
        }

        UserApiKey existing = userApiKeyMapper.findActiveByUserId(userId);
        if (existing != null) {
            existing.setApiKey(apiKey);
            existing.setModel(model.isBlank() ? null : model);
            existing.setApiUrl(apiUrl.isBlank() ? null : apiUrl);
            existing.setUpdatedAt(LocalDateTime.now());
            userApiKeyMapper.updateById(existing);
        } else {
            UserApiKey newKey = new UserApiKey();
            newKey.setUserId(userId);
            newKey.setProvider("custom");
            newKey.setApiKey(apiKey);
            newKey.setModel(model.isBlank() ? null : model);
            newKey.setApiUrl(apiUrl.isBlank() ? null : apiUrl);
            newKey.setIsActive(true);
            newKey.setCreatedAt(LocalDateTime.now());
            newKey.setUpdatedAt(LocalDateTime.now());
            userApiKeyMapper.insert(newKey);
        }

        return ApiResponse.success(Map.of("saved", true));
    }

    @Operation(summary = "删除用户的 API Key（恢复默认 DeepSeek）")
    @DeleteMapping("/api-key")
    public ApiResponse<?> deleteApiKey() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        UserApiKey existing = userApiKeyMapper.findActiveByUserId(userId);
        if (existing != null) {
            existing.setIsActive(false);
            existing.setUpdatedAt(LocalDateTime.now());
            userApiKeyMapper.updateById(existing);
        }
        return ApiResponse.success(Map.of("deleted", true));
    }
}