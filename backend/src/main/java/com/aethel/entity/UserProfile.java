/*
 * ============================================================================
 * UserProfile.java — 用户画像实体（分层记忆系统的数据核心）
 * ============================================================================
 *
 * 【答辩重点——数据结构层面】
 * user_profiles 表是"分层记忆系统"的第一层（核心画像层）：
 *   ① 结构化字段（goal/targetSchool/background 等）
 *      用于 System Prompt 直接引用，AI 明确知道"用户的目标是考研"
 *   ② 标签字段（strengthTags/weaknessTags）
 *      存储 JSON 数组，每个标签含置信度信息
 *   ③ 叙事文本（summary）
 *      AI 生成的信息包摘要，用自然语言描述用户完整情况
 *
 * 【标签的 JSON 结构】
 *   [
 *     {
 *       "tag": "英语长难句薄弱",
 *       "confidence": "high",        ← 高/中/低
 *       "reason": "12次交互后判断",  ← 置信度依据
 *       "source": "agent_testing",   ← 数据来源
 *       "last_verified": "2026-06-06"
 *     }
 *   ]
 *
 * 【维护入口（共 6 个）】
 *   ① syncProfileWithPlan()       — 规划确认时（Session 11）
 *   ② innerTriggerSelfNote()      — 对话自笔记（Session 8/21）
 *   ③ daily-review finalize       — 日报确认时（Session 35）
 *   ④ PUT /api/memory/profile     — 用户手动校正
 *   ⑤ 信息包导出/导入             — Profile 页面
 *   ⑥ 置信度校正弹窗              — Profile 页面
 * ============================================================================
 */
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
 * @author 人员A
 */
@Data
@TableName("user_profiles")
public class UserProfile {

    /** 画像唯一标识（UUID，自动生成） */
    @TableId(type = IdType.ASSIGN_UUID)
    private String profileId;

    /** 所属用户 ID（与 users 表一对一关联） */
    private String userId;

    // ── 用户画像核心字段（Part 2：用户画像与终极目标） ──

    /** 终极目标描述，如"2025年考研11408，目标350+" */
    private String goal;

    /** 目标院校名称，如"XX大学" */
    private String targetSchool;

    /** 目标专业名称，如"计算机科学与技术" */
    private String targetMajor;

    /** 个人背景描述，如"专升本，计算机专业，数学基础薄弱" */
    private String background;

    /*
     * 优势标签（JSON 数组，含置信度）
     * 示例: [{"tag":"执行力强","confidence":"high","reason":"...","source":"agent_testing"}]
     */
    private String strengthTags;

    /*
     * 弱点标签（JSON 数组，含置信度）
     * 示例: [{"tag":"推断题","confidence":"medium","reason":"...","source":"agent_report"}]
     */
    private String weaknessTags;

    // ── 动态状态字段（随规划和执行数据变化） ──

    /** 当前阶段名称，如"基础攻坚期"，来自 plan_phases.name */
    private String currentPhase;

    /** 每日可持续学习时长（小时），来自当前活跃阶段的 daily_hours */
    private BigDecimal dailyCapacity;

    /** 各科核心策略文本，聚合自 plan_phases.description */
    private String strategyNotes;

    /** 当前风险点（JSON 数组），如节假日风险/多科撞车 */
    private String riskFactors;

    /*
     * 信息包摘要（AI 叙事文本，v2.1 引入）
     * 覆盖：身份背景、目标、当前进度、执行策略、优势与进展、风险与调整
     * 由 LLM 自笔记或日报 finalize 时生成
     */
    private String summary;

    /** 日重置时间（默认 00:00），在此时间之前的工作计入前一天 */
    private java.time.LocalTime dailyResetTime;

    // ── 元信息字段 ──

    /** 版本号（v1.0 → v1.1 ... 每次更新递增） */
    private String version;

    /** 最后更新时间 */
    private LocalDateTime lastUpdated;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
