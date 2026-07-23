package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 手动新增任务请求体
 *
 * @since 2026-06-06
 */
@Data
public class CreateTaskRequest {

    @NotBlank(message = "阶段ID不能为空")
    private String phaseId;

    @NotBlank(message = "规划ID不能为空")
    private String planId;

    @NotBlank(message = "任务标题不能为空")
    private String title;

    /** @deprecated 改用 taskCategory */
    @Deprecated
    private String type;

    private String priority = "P1";

    private Integer estimatedMinutes;

    /** 任务分类：phase_goal / daily_recurring / milestone */
    private String taskCategory = "daily_recurring";

    /** 里程碑日期（当 taskCategory=milestone 时必填） */
    private String milestoneDate;

    /** 重复周期类型（v2.4）：daily/weekly/interval/odd_day/even_day/weekday/weekend/monthly/custom */
    private String repeatType;

    /** 重复周期配置（v2.4，JSON 格式） */
    private String repeatConfig;

    /** 有效起始日期（v2.4，该日期之前不展示该任务） */
    private String effectiveStartDate;
}