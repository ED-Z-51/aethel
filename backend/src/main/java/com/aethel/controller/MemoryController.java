package com.aethel.controller;

import com.aethel.dto.request.CorrectTagRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.UserProfile;
import com.aethel.service.MemoryService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * 记忆系统控制器
 *
 * <p>提供对话历史和用户画像的查询接口。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Tag(name = "记忆系统", description = "对话记忆和历史记录相关接口")
@RestController
@RequestMapping("/api/memory")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MemoryController {

    private final MemoryService memoryService;

    @Operation(summary = "获取最近对话")
    @GetMapping("/recent")
    public ApiResponse<?> getRecentConversations(
            @RequestParam(value = "limit", defaultValue = "10") int limit) {
        return ApiResponse.success(memoryService.getRecentConversations(limit));
    }

    @Operation(summary = "获取用户画像（v2.0）")
    @GetMapping("/profile")
    public ApiResponse<?> getUserProfile() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        UserProfile profile = memoryService.getUserProfile(userId);
        if (profile == null) {
            return ApiResponse.success(null);
        }
        return ApiResponse.success(profile);
    }

    @Operation(summary = "导出 Agent 信息包（v2.0）")
    @GetMapping("/info-package")
    public ApiResponse<?> exportInfoPackage() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        String infoPackage = memoryService.exportAgentInfoPackage(userId);
        if (infoPackage == null) {
            return ApiResponse.success(null);
        }
        return ApiResponse.success(infoPackage);
    }

    @Operation(summary = "校正标签（v2.0 Phase 2）", description = "用户确认/反驳/修改 Agent 的标签判断。")
    @PostMapping("/profile/tags/correct")
    public ApiResponse<?> correctTag(@Valid @RequestBody CorrectTagRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            UserProfile updated = memoryService.correctTag(userId, request);
            return ApiResponse.success("标签已更新", updated);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        } catch (RuntimeException e) {
            return ApiResponse.error(500, e.getMessage());
        }
    }
}