package com.aethel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 日报实体
 *
 * <p>对应数据库 {@code daily_reports} 表。
 * 存储每日 AI 总结报告，含执行详情、调整记录、AI洞察。
 * 每用户每天最多一份（UNIQUE KEY uk_user_date）。</p>
 *
 * @since 2026-06-13
 */
@Data
@TableName("daily_reports")
public class DailyReport {

    @TableId(type = IdType.ASSIGN_UUID)
    private String reportId;

    private String userId;

    private LocalDate reportDate;

    /** 日报完整内容（JSON） */
    private String content;

    /** AI 洞察文本 */
    private String aiInsight;

    /** 调整摘要 */
    private String adjustmentSummary;

    /** draft / final */
    private String status;

    private LocalDateTime createdAt;
}
