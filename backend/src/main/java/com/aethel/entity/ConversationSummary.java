package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对话摘要实体
 *
 * <p>对应数据库 {@code conversation_summaries} 表。
 * 存储滑动窗口摘要系统的细粒度摘要和归档摘要。
 * 用于长对话的上下文压缩，防止 429 错误。</p>
 *
 * @since 2026-07-20
 */
@Data
@TableName("conversation_summaries")
public class ConversationSummary {

    /** 摘要唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String summaryId;

    /** 所属会话 ID */
    private String conversationId;

    /** 所属用户 ID */
    private String userId;

    /** 摘要内容 */
    private String summaryText;

    /** 覆盖的起始轮次（1-based） */
    private Integer startRound;

    /** 覆盖的结束轮次 */
    private Integer endRound;

    /** 摘要级别：1=细粒度, 2=归档 */
    private Integer summaryLevel;

    /** 覆盖的消息数 */
    private Integer messageCount;

    /** 原始消息字符数估算 */
    private Integer tokenEstimate;

    /** 创建时间 */
    private LocalDateTime createdAt;
}