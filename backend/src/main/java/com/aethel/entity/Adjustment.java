package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 规划调整记录实体
 *
 * <p>对应数据库 {@code adjustments} 表，记录 AI 生成的规划调整建议及用户反馈。
 * 用于跟踪规划变更历史和分析调整模式。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("adjustments")
public class Adjustment {

    /** 调整记录唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String adjustmentId;

    /** 关联规划 ID */
    private String planId;

    /** 所属用户 ID */
    private String userId;

    /** 调整原因 */
    private String reason;

    /** 建议变更（JSON 数组） */
    private String suggestedChanges;

    /** AI 推理过程 */
    private String aiReasoning;

    /** 意图标签（时间压力 / 进度超前 / 目标调整 / 其他） */
    private String intentionTag;

    /** 用户是否确认意图 */
    private Boolean intentionConfirmed;

    /** 状态：pending / accepted / rejected */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}