package com.aethel.service;

import com.aethel.entity.ChatMessage;
import com.aethel.mapper.ChatMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 记忆系统业务逻辑
 *
 * <p>提供对话记录的持久化和查询功能，用于恢复对话上下文和分析用户行为模式。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryService {

    private final ChatMessageMapper chatMessageMapper;

    /**
     * 保存一条对话消息。
     *
     * @param userId         用户 ID
     * @param conversationId 会话 ID
     * @param role           角色（user / assistant）
     * @param content        消息内容
     * @return 保存后的消息实体
     */
    public ChatMessage saveMessage(String userId, String conversationId, String role, String content) {
        ChatMessage msg = new ChatMessage();
        msg.setUserId(userId);
        msg.setConversationId(conversationId);
        msg.setRole(role);
        msg.setContent(content);
        msg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(msg);
        return msg;
    }

    /**
     * 获取用户最近的对话历史。
     *
     * @param limit 返回的会话数量
     * @return 包含 conversations 列表和 total 计数的 Map
     */
    public Map<String, Object> getRecentConversations(int limit) {
        String userId = getCurrentUserId();
        List<String> convIds = chatMessageMapper.findRecentConversations(userId, limit);

        List<Map<String, Object>> conversations = new ArrayList<>();
        for (String convId : convIds) {
            List<ChatMessage> messages = chatMessageMapper.findByConversationId(convId);
            if (messages.isEmpty()) continue;

            List<Map<String, String>> msgList = new ArrayList<>();
            for (ChatMessage msg : messages) {
                Map<String, String> m = new LinkedHashMap<>();
                m.put("role", msg.getRole());
                m.put("content", msg.getContent());
                msgList.add(m);
            }

            Map<String, Object> conv = new LinkedHashMap<>();
            conv.put("conversation_id", convId);
            conv.put("created_at", messages.get(0).getCreatedAt().toString());
            conv.put("messages", msgList);
            conversations.add(conv);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conversations", conversations);
        result.put("total", conversations.size());
        return result;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}