package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.UserApiKey;
import com.aethel.mapper.UserApiKeyMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@Tag(name = "API Key", description = "用户自定义大模型 API Key 管理")
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
@Slf4j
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
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String apiKey = body.get("api_key");
            String model = body.getOrDefault("model", "");
            String apiUrl = body.getOrDefault("api_url", "");

            if (apiKey == null || apiKey.isBlank()) {
                return ApiResponse.error("API Key 不能为空");
            }

            // 先查是否有活跃的Key（更新），再查是否有软删除的Key（复用）
            UserApiKey existing = userApiKeyMapper.findActiveByUserId(userId);
            boolean isReusingInactive = false;
            if (existing == null) {
                existing = userApiKeyMapper.findByUserId(userId);
                if (existing != null) {
                    isReusingInactive = true;
                }
            }
            if (existing != null) {
                existing.setApiKey(apiKey);
                existing.setModel(model.isBlank() ? null : model);
                existing.setApiUrl(apiUrl.isBlank() ? null : apiUrl);
                existing.setIsActive(true);
                existing.setUpdatedAt(LocalDateTime.now());
                if (isReusingInactive) {
                    existing.setCreatedAt(LocalDateTime.now());
                }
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
        } catch (Exception e) {
            log.error("保存 API Key 失败: {}", e.getMessage(), e);
            return ApiResponse.error("保存 API Key 失败: " + e.getMessage());
        }
    }

    @Operation(summary = "删除用户的 API Key（恢复默认 DeepSeek）")
    @DeleteMapping("/api-key")
    public ApiResponse<?> deleteApiKey() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        // 查找任何状态（active/inactive）的 Key，避免软删除后无法重新INSERT
        UserApiKey existing = userApiKeyMapper.findByUserId(userId);
        if (existing != null) {
            userApiKeyMapper.deleteById(existing.getKeyId());
        }
        return ApiResponse.success(Map.of("deleted", true));
    }
}