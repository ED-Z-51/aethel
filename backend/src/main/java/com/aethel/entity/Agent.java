package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定制 Agent 实体
 *
 * <p>对应数据库 {@code agents} 表，存储用户创建的个性化 AI Agent。
 * Agent 可关联主规划，提供专项领域的辅助。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("agents")
public class Agent {

    /** Agent 唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String agentId;

    /** 所属用户 ID */
    private String userId;

    /** Agent 名称 */
    private String name;

    /** 角色类型：知识教练型 / 心理陪伴型 / 效率监督型 */
    private String role;

    /** 用户自定义描述（专长、定位、行为指令） */
    private String description;

    /** Agent 类型：planning / custom */
    private String type;

    /** 是否关联主规划 */
    private Boolean linkedToMainGoal;

    /** 状态：active / inactive */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;
}