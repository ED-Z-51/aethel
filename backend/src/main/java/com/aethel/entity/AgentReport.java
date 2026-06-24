package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Agent 简报/报告实体
 *
 * <p>对应数据库 {@code agent_reports} 表，存储定制 Agent 生成的结构化能力报告。
 * 报告可同步到规划 Agent，更新用户画像。</p>
 *
 * @since 2026-06-06
 */
@Data
@TableName("agent_reports")
public class AgentReport {

    /** 报告唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String reportId;

    /** 来源 Agent ID */
    private String agentId;

    /** 所属用户 ID */
    private String userId;

    /** 报告类型：weekly_assessment / capability_change */
    private String reportType;

    /** 统计周期开始 */
    private LocalDate periodStart;

    /** 统计周期结束 */
    private LocalDate periodEnd;

    /** 能力变化（JSON） */
    private String capabilityChanges;

    /** 弱点标签（JSON） */
    private String weaknessTags;

    /** 关键指标（JSON） */
    private String keyMetrics;

    /** 策略建议 */
    private String tacticalSuggestion;

    /** 状态：new（新建，未讨论）/ in_info_package（已在信息包中）/ archived（被新报告取代） */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 同步时间 */
    private LocalDateTime syncedAt;
}