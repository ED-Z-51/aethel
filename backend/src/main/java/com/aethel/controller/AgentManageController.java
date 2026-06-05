package com.aethel.controller;

import com.aethel.dto.request.CreateAgentRequest;
import com.aethel.dto.request.SetAgentLinkRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.service.AgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@Slf4j
@Tag(name = "定制Agent", description = "自定义 Agent CRUD 操作")
@RestController
@RequestMapping("/api/agents")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentManageController {

    private final AgentService agentService;

    @Operation(summary = "获取 Agent 列表")
    @GetMapping
    public ApiResponse<?> list() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponse.success(java.util.Map.of("agents", agentService.listByUserId(userId)));
    }

    @Operation(summary = "创建 Agent")
    @PostMapping
    public ApiResponse<?> create(@Valid @RequestBody CreateAgentRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        var agent = agentService.create(userId, request.getName(), request.getRole(), request.isLinkedToMainGoal());
        return ApiResponse.success("创建成功", agent);
    }

    @Operation(summary = "设置关联状态")
    @PatchMapping("/{agentId}/link")
    public ApiResponse<?> setLinkStatus(@PathVariable String agentId,
                                        @Valid @RequestBody SetAgentLinkRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        var result = agentService.setLinkStatus(agentId, userId, request.isLinkedToMainGoal());
        return ApiResponse.success("关联状态已更新", result);
    }
}