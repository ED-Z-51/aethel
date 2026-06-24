package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对话消息实体
 *
 * <p>对应数据库 {@code chat_messages} 表，存储用户与 AI 的对话记录。
 * 用于记忆系统恢复上下文和分析调整模式。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("chat_messages")
public class ChatMessage {

    /** 消息唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String messageId;

    /** 所属用户 ID */
    private String userId;

    /** 会话分组 ID（同一轮对话共享） */
    private String conversationId;

    /** 角色：user / assistant */
    private String role;

    /** 消息内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createdAt;
}