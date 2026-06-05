package com.aethel.controller;

import com.aethel.dto.response.ApiResponse;
import com.aethel.service.MemoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 记忆系统控制器
 *
 * <p>提供对话历史的查询接口，用于恢复对话上下文。</p>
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
}