package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户画像实体
 *
 * <p>对应数据库 {@code user_profiles} 表，存储结构化的用户画像信息。
 * 每次 AI 对话开始时自动加载到 System Prompt，让 Agent 记住用户是谁。
 * 标签字段（strength_tags / weakness_tags）使用 JSON 格式存储置信度信息。</p>
 *
 * @since 2026-06-06
 */
@Data
@TableName("user_profiles")
public class UserProfile {

    /** 画像唯一标识（UUID） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String profileId;

    /** 所属用户 ID（唯一约束） */
    private String userId;

    // ── 用户画像核心 ──

    /** 终极目标描述 */
    private String goal;

    /** 目标院校 */
    private String targetSchool;

    /** 目标专业 */
    private String targetMajor;

    /** 考试科目（JSON 数组） */
    private String examSubjects;

    /** 个人背景 */
    private String background;

    /** 优势标签（JSON，含置信度） */
    private String strengthTags;

    /** 弱点标签（JSON，含置信度） */
    private String weaknessTags;

    // ── 动态状态 ──

    /** 当前阶段名称 */
    private String currentPhase;

    /** 每日可持续学习时长 */
    private BigDecimal dailyCapacity;

    /** 各科核心策略 */
    private String strategyNotes;

    /** 当前风险点（JSON 数组） */
    private String riskFactors;

    /** 信息包摘要（AI 叙事文本，v2.1） */
    private String summary;

    /** 最近 N 次变更记录（JSON） */
    private String changeLog;

    // ── 元信息 ──

    /** 版本号（v1.0 → v1.1 ...） */
    private String version;

    /** 最后更新时间 */
    private LocalDateTime lastUpdated;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
