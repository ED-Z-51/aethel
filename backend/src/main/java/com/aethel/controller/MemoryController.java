package com.aethel.controller;

import com.aethel.dto.request.CorrectTagRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.UserProfile;
import com.aethel.service.MemoryService;
import jakarta.validation.Valid;
import java.util.Map;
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

    @Operation(summary = "更新用户画像（v2.0+）", description = "用户手动校正画像。只更新请求体中包含的字段，不包含的字段保持不变。")
    @PutMapping("/profile")
    public ApiResponse<?> updateUserProfile(@RequestBody java.util.Map<String, Object> body) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        try {
            UserProfile existing = memoryService.getUserProfile(userId);
            if (existing == null) {
                return ApiResponse.error("用户画像不存在，请先生成规划");
            }
            if (body.containsKey("goal")) existing.setGoal((String) body.get("goal"));
            if (body.containsKey("target_school")) existing.setTargetSchool((String) body.get("target_school"));
            if (body.containsKey("target_major")) existing.setTargetMajor((String) body.get("target_major"));
            if (body.containsKey("background")) existing.setBackground((String) body.get("background"));
            if (body.containsKey("strength_tags")) existing.setStrengthTags((String) body.get("strength_tags"));
            if (body.containsKey("weakness_tags")) existing.setWeaknessTags((String) body.get("weakness_tags"));
            if (body.containsKey("current_phase")) existing.setCurrentPhase((String) body.get("current_phase"));
            if (body.containsKey("daily_capacity") && body.get("daily_capacity") != null) {
                existing.setDailyCapacity(java.math.BigDecimal.valueOf(((Number) body.get("daily_capacity")).doubleValue()));
            }
            if (body.containsKey("strategy_notes")) existing.setStrategyNotes((String) body.get("strategy_notes"));
            if (body.containsKey("risk_factors")) existing.setRiskFactors((String) body.get("risk_factors"));
            if (body.containsKey("summary")) existing.setSummary((String) body.get("summary"));
            if (body.containsKey("daily_reset_time") && body.get("daily_reset_time") != null) {
                String timeStr = (String) body.get("daily_reset_time");
                if (!timeStr.isBlank()) {
                    existing.setDailyResetTime(java.time.LocalTime.parse(timeStr));
                }
            }
            memoryService.saveUserProfile(userId, existing);
            return ApiResponse.success("画像已更新", existing);
        } catch (Exception e) {
            return ApiResponse.error(500, "更新失败: " + e.getMessage());
        }
    }

    @Operation(summary = "导出 Agent 信息包（v2.0 Phase 4）")
    @GetMapping("/info-package")
    public ApiResponse<?> exportInfoPackage() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        var infoPackage = memoryService.exportAgentInfoPackageAsMap(userId);
        if (infoPackage == null) {
            return ApiResponse.success(null);
        }
        return ApiResponse.success(infoPackage);
    }

    @Operation(summary = "导入 Agent 信息包（v2.0 Phase 4）", description = "上传信息包 JSON 恢复用户画像。支持 info_package 为纯文本JSON字符串或嵌套JSON对象两种格式。")
    @PostMapping("/info-package/import")
    public ApiResponse<?> importInfoPackage(@RequestBody Map<String, Object> body) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        Object infoPackageObj = body.get("info_package");
        if (infoPackageObj == null) {
            return ApiResponse.error("info_package 不能为空");
        }
        try {
            String jsonContent;
            if (infoPackageObj instanceof String) {
                jsonContent = (String) infoPackageObj;
            } else {
                jsonContent = new com.fasterxml.jackson.databind.ObjectMapper()
                        .writeValueAsString(infoPackageObj);
            }
            var profile = memoryService.importAgentInfoPackage(userId, jsonContent);
            return ApiResponse.success("信息包导入成功", profile);
        } catch (RuntimeException e) {
            return ApiResponse.error(400, e.getMessage());
        } catch (Exception e) {
            return ApiResponse.error(400, "信息包格式解析失败: " + e.getMessage());
        }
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