package com.aethel.controller;

import com.aethel.dto.request.CreateAgentRequest;
import com.aethel.dto.request.SetAgentLinkRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.Agent;
import com.aethel.entity.ChatMessage;
import com.aethel.service.AgentService;
import com.aethel.service.LLMService;
import com.aethel.service.MemoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.*;

@Slf4j
@Tag(name = "定制Agent", description = "自定义 Agent CRUD 操作 + 对话")
@RestController
@RequestMapping("/api/agents")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AgentManageController {

    private final AgentService agentService;
    private final LLMService llmService;
    private final MemoryService memoryService;

    @Operation(summary = "获取 Agent 列表")
    @GetMapping
    public ApiResponse<?> list() {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        return ApiResponse.success(java.util.Map.of("agents", agentService.listByUserId(userId)));
    }

    @Operation(summary = "创建 Agent")
    @PostMapping
    public ApiResponse<?> create(@Valid @RequestBody CreateAgentRequest request) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            var agent = agentService.create(userId, request.getName(), request.getRole(),
                    request.getDescription(), request.isLinkedToMainGoal());
            return ApiResponse.success("创建成功", agent);
        } catch (Exception e) {
            log.error("创建 Agent 失败: {}", e.getMessage(), e);
            return ApiResponse.error(500, "创建失败: " + e.getMessage());
        }
    }

    @Operation(summary = "设置关联状态")
    @PatchMapping("/{agentId}/link")
    public ApiResponse<?> setLinkStatus(@PathVariable String agentId,
                                        @Valid @RequestBody SetAgentLinkRequest request) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        var result = agentService.setLinkStatus(agentId, userId, request.isLinkedToMainGoal());
        return ApiResponse.success("关联状态已更新", result);
    }

    @Operation(summary = "更新 Agent", description = "更新名称、描述、关联状态")
    @PutMapping("/{agentId}")
    public ApiResponse<?> update(@PathVariable String agentId, @RequestBody Map<String, Object> body) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String name = (String) body.get("name");
            String description = (String) body.get("description");
            Boolean linked = body.containsKey("linked_to_main_goal")
                    ? Boolean.parseBoolean(body.get("linked_to_main_goal").toString()) : null;
            var agent = agentService.update(agentId, userId, name, description, linked);
            return ApiResponse.success("更新成功", agent);
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @Operation(summary = "删除 Agent")
    @DeleteMapping("/{agentId}")
    public ApiResponse<?> delete(@PathVariable String agentId) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            agentService.deleteById(agentId, userId);
            return ApiResponse.success("已删除");
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(400, e.getMessage());
        }
    }

    @Operation(summary = "获取 Agent 问候语", description = "根据 Agent 角色设定生成首次问候，不保存对话记录")
    @GetMapping("/{agentId}/greeting")
    public ApiResponse<?> greeting(@PathVariable String agentId) {
        String userId = SecurityContextHolder.getContext().getAuthentication().getName();
        Agent agent = agentService.getById(agentId, userId);
        if (agent == null) return ApiResponse.error(404, "Agent 不存在");

        try {
            String prompt = "你是用户的定制 Agent「" + agent.getName() + "」，角色类型为" + agent.getRole() + "。\n";
            if (agent.getDescription() != null && !agent.getDescription().isBlank()) {
                prompt += "你的定位和专长：" + agent.getDescription() + "\n";
            }
            prompt += "请根据以上角色设定，用一句话向用户打招呼并自我介绍，语气亲切自然。请用中文。直接说出问候语，不要加前缀。";

            String reply = llmService.chatWithSystem(userId, prompt, "请向我问好。");
            return ApiResponse.success(Map.of("reply", reply));
        } catch (Exception e) {
            log.error("生成问候语失败: {}", e.getMessage());
            // 降级：用模板生成问候语，不依赖 LLM
            return ApiResponse.success(Map.of("reply", "你好！我是" + agent.getName() + "，有什么我可以帮助你的吗？"));
        }
    }

    @Operation(summary = "与定制 Agent 对话", description = "与指定定制 Agent 对话，使用 Agent 的角色定义作为系统提示")
    @PostMapping("/{agentId}/chat")
    public ApiResponse<?> chat(@PathVariable String agentId, @RequestBody Map<String, Object> body) {
        try {
            String userId = SecurityContextHolder.getContext().getAuthentication().getName();
            String message = (String) body.get("message");
            if (message == null || message.isBlank()) {
                return ApiResponse.error(400, "消息不能为空");
            }

            // 获取 Agent 信息
            Agent agent = agentService.getById(agentId, userId);
            if (agent == null) {
                return ApiResponse.error(404, "Agent 不存在");
            }

            // 使用前端传入的 conversationId，没有则按 agent+日期生成
            String conversationId = (String) body.get("conversation_id");
            if (conversationId == null || conversationId.isBlank()) {
                conversationId = "agent_" + agentId + "_" + userId + "_" + java.time.LocalDate.now();
            }

            // 加载该会话的历史消息
            List<ChatMessage> history = memoryService.getConversationMessages(conversationId, userId);
            List<Map<String, String>> messages = new ArrayList<>();

            // 构建 Agent 专属系统提示
            StringBuilder sb = new StringBuilder();
            sb.append("你是用户的定制 Agent「").append(agent.getName())
              .append("」，角色类型为").append(agent.getRole()).append("。\n");

            // 用户自定义描述 → 注入 System Prompt，真正定制 Agent 行为
            if (agent.getDescription() != null && !agent.getDescription().isBlank()) {
                sb.append("你的定位和专长：").append(agent.getDescription()).append("\n");
            } else {
                sb.append("请以").append(agent.getRole()).append("的身份与用户对话，提供专业的建议和帮助。\n");
            }

            if (Boolean.TRUE.equals(agent.getLinkedToMainGoal())) {
                sb.append("你已关联用户的主目标，可参考以下用户画像信息来提供个性化建议：\n");
                String profilePrompt = memoryService.assembleSystemPrompt(userId);
                sb.append(profilePrompt);
            } else {
                sb.append("（未关联主目标，仅作为独立助手进行对话）");
            }

            String systemPrompt = sb.toString();

            messages.add(Map.of("role", "system", "content", systemPrompt));

            // 历史消息
            for (ChatMessage msg : history) {
                messages.add(Map.of("role", msg.getRole(), "content", msg.getContent()));
            }

            // 当前消息
            messages.add(Map.of("role", "user", "content", message));

            // 保存用户消息
            memoryService.saveMessage(userId, conversationId, "user", message);

            // 调用 LLM
            String reply = llmService.chatWithHistory(userId, messages);

            // 保存 AI 回复
            memoryService.saveMessage(userId, conversationId, "assistant", reply);

            return ApiResponse.success(Map.of(
                    "reply", reply,
                    "conversation_id", conversationId,
                    "agent_name", agent.getName(),
                    "agent_role", agent.getRole(),
                    "agent_description", agent.getDescription() != null ? agent.getDescription() : ""
            ));

        } catch (IOException e) {
            log.error("Agent 对话失败(IO异常): {}", e.getMessage());
            return ApiResponse.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("Agent 对话失败(未知异常): {}", e.getMessage(), e);
            return ApiResponse.error(500, "AI 服务暂时不可用，请稍后再试");
        }
    }
}