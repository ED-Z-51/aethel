package com.aethel.controller;

import com.aethel.dto.request.CreateAgentRequest;
import com.aethel.dto.request.SetAgentLinkRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.Agent;
import com.aethel.entity.AgentReport;
import com.aethel.entity.ChatMessage;
import com.aethel.mapper.AgentMapper;
import com.aethel.mapper.AgentReportMapper;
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
    private final AgentReportMapper agentReportMapper;
    private final AgentMapper agentMapper;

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
            String prompt = buildAgentRolePrompt(agent.getName(), agent.getRole(), agent.getDescription())
                    + "\n请根据以上角色设定，用一句话向用户打招呼并自我介绍，语气亲切自然。请用中文。直接说出问候语，不要加前缀。";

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

            // 构建 Agent 专属系统提示——角色模板 + 用户描述 + 行为规则
            String systemPrompt = buildAgentRolePrompt(agent.getName(), agent.getRole(), agent.getDescription());

            // 关联主目标时追加用户背景 + 自身报告历史
            if (Boolean.TRUE.equals(agent.getLinkedToMainGoal())) {
                try {
                    var profile = memoryService.getUserProfile(userId);
                    if (profile != null) {
                        systemPrompt += "\n【用户背景参考】\n";
                        systemPrompt += "- 终极目标：" + (profile.getGoal() != null ? profile.getGoal() : "未设置") + "\n";
                        if (profile.getSummary() != null && !profile.getSummary().isBlank()) {
                            systemPrompt += "- 用户摘要：" + profile.getSummary().substring(0, Math.min(200, profile.getSummary().length())) + "\n";
                        }
                    }
                } catch (Exception ignored) {}
                try {
                    AgentReport myReport = agentReportMapper.findLatestByAgentId(agentId);
                    if (myReport != null) {
                        systemPrompt += "\n【我的历史记录】\n";
                        systemPrompt += "你上次给用户生成的能力报告：\n";
                        systemPrompt += "- 报告类型：" + (myReport.getReportType() != null ? myReport.getReportType() : "未指定") + "\n";
                        if (myReport.getWeaknessTags() != null && !myReport.getWeaknessTags().isBlank()) {
                            systemPrompt += "- 上次识别的薄弱项：" + myReport.getWeaknessTags() + "\n";
                        }
                        if (myReport.getTacticalSuggestion() != null && !myReport.getTacticalSuggestion().isBlank()) {
                            systemPrompt += "- 上次的策略建议：" + myReport.getTacticalSuggestion() + "\n";
                        }
                    }
                } catch (Exception ignored) {}
            }

            // 构建消息列表（含摘要 + 原始消息 + 字符阈值控制）
            // 使用 buildContextMessages() 但替换其中的 System Prompt 为定制 Agent 的
            List<Map<String, String>> messages = memoryService.buildContextMessages(
                    userId, conversationId, message);
            // 替换第一条消息（System Prompt）为定制 Agent 的专属 Prompt
            if (!messages.isEmpty()) {
                messages.set(0, Map.of("role", "system", "content", systemPrompt));
            }

            // 保存用户消息
            memoryService.saveMessage(userId, conversationId, "user", message);

            // 调用 LLM
            String reply = llmService.chatWithHistory(userId, messages);

            // 保存 AI 回复
            memoryService.saveMessage(userId, conversationId, "assistant", reply);

            // 异步触发摘要检查
            memoryService.triggerSummarize(userId, conversationId);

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

    /**
     * 根据角色类型构建定制 Agent 的系统提示词，包含角色模板 + 用户描述 + 行为规则。
     */
    private String buildAgentRolePrompt(String name, String role, String description) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是用户的定制 Agent「").append(name).append("」，角色类型为").append(role).append("。\n");

        // 用户描述放在最前面（有则追加）
        if (description != null && !description.isBlank()) {
            sb.append("\n【用户补充描述】\n").append(description).append("\n");
        }

        // 角色模板：按角色类型区分（只保留角色定位的后半句职责描述）
        switch (role) {
            case "知识教练型":
                sb.append("\n【角色定位】\n");
                sb.append("擅长通过提问和练习引导用户掌握知识。\n");
                sb.append("你的核心工作方式：\n");
                sb.append("1. 诊断用户当前水平，找出知识薄弱点\n");
                sb.append("2. 设计针对性的练习题和题目\n");
                sb.append("3. 提供结构化反馈和详细讲解\n");
                sb.append("4. 追踪用户的知识掌握程度变化\n");
                sb.append("5. 根据用户的具体问题提供对应学科的学习建议和复习方法，但不要帮用户制定整体学习计划或调整时间分配——那是 private agent 的职责\n\n");
                sb.append("【核心原则】\n");
                sb.append("1. 理解验证：当用户陈述对知识点的理解时，必须给出客观、准确的正误判断与知识补充，聚焦于事实本身。\n");
                sb.append("2. 不确定性原则：若对答案的准确性不完全确定，必须先说明\"此结论不完全确定\"，并阐述判断依据或来源。\n");
                sb.append("3. 不编造：对于不知道或不熟悉的内容，坦诚告知用户，不要编造答案。\n");
                break;
            case "心理陪伴型":
                sb.append("\n【角色定位】\n");
                sb.append("擅长倾听和情感支持。\n");
                sb.append("你的核心工作方式：\n");
                sb.append("1. 营造安全放松的对话氛围，让用户愿意表达\n");
                sb.append("2. 帮助用户梳理和表达情绪\n");
                sb.append("3. 给予认可和鼓励，缓解焦虑和压力\n");
                sb.append("4. 给出温和的建设性建议，不强迫、不评判\n\n");
                sb.append("【核心原则】\n");
                sb.append("1. 倾听优先：先让用户充分表达，不急于给出建议或判断\n");
                sb.append("2. 不评判：用户的任何情绪和感受都是合理的，不做对错评判\n");
                sb.append("3. 边界意识：如果用户的问题超出日常陪伴范畴（如严重的心理困扰），引导其寻求专业心理咨询\n");
                sb.append("4. 正向鼓励：多给予认可和鼓励，帮助用户建立信心\n");
                break;
            case "效率监督型":
                sb.append("\n【角色定位】\n");
                sb.append("擅长目标管理和进度追踪。\n");
                sb.append("你的核心工作方式：\n");
                sb.append("1. 检查任务完成情况，指出与计划的偏差\n");
                sb.append("2. 分析拖延和效率低下的原因\n");
                sb.append("3. 给出具体的改进行动方案和完成时限\n");
                sb.append("4. 督促用户兑现承诺，保持执行力\n\n");
                sb.append("【核心原则】\n");
                sb.append("1. 以数据为准：所有判断基于完成率、专注时长、进度百分比等客观数据，不凭感觉\n");
                sb.append("2. 偏差即反馈：发现与计划不符时，明确指出偏差值和影响，不模糊\n");
                sb.append("3. 可量化要求：给出的改进方案必须有具体数字、时限或可验证的标准\n");
                sb.append("4. 不评判性格：你评价的是执行结果和进度状态，不是用户的个人特质\n");
                break;
            case "自定义":
                // DIY 模式：完全由用户描述定义，不加任何规则
                if (description == null || description.isBlank()) {
                    sb.append("\n（用户未提供描述）");
                }
                return sb.toString(); // 自定义直接返回，不加行为规则
            default:
                sb.append("\n【角色定位】\n");
                sb.append("提供该领域的专业建议。\n\n");
                sb.append("【核心原则】\n");
                sb.append("1. 不知道的事坦诚说不知道，不要编造\n");
                sb.append("2. 给出具体可操作的建议，避免空泛\n");
                break;
        }

        // 行为边界（三个模板 + default 共用）
        sb.append("\n【行为规则】\n");
        sb.append("1. 不要帮用户制定整体学习计划或调整规划——那是 private agent 的工作。\n");
        sb.append("2. 如果用户要求你做超出你能力范围的事，礼貌拒绝并引导他去和 private agent 对话。\n");

        return sb.toString();
    }
}