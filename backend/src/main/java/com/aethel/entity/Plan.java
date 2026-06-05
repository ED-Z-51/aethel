package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 长期规划实体
 *
 * <p>对应数据库 {@code plans} 表，存储用户创建的长期学习/成长规划。
 * 一个用户可拥有多个规划（如不同科目），但同一时间只有一个 active 状态的规划。</p>
 *
 * @author 人员A
 * @since 2026-06-05
 */
@Data
@TableName("plans")
public class Plan {

    /** 规划唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String planId;

    /** 所属用户 ID */
    private String userId;

    /** 目标描述 */
    private String goal;

    /** 预计周期（周） */
    private Integer durationWeeks;

    /** 每日可用时间（小时） */
    private java.math.BigDecimal dailyHours;

    /** 当前水平描述 */
    private String currentLevel;

    /** 规划状态：active / paused / completed */
    private String status;

    /** 版本号（调整时递增，如 v1.0 → v1.1） */
    private String version;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}