package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 手动更新任务请求体
 *
 * @since 2026-06-06
 */
@Data
public class UpdateTaskRequest {

    @NotBlank(message = "任务ID不能为空")
    private String taskId;

    private String title;

    /** @deprecated 改用 taskCategory */
    @Deprecated
    private String type;

    /** 任务分类：phase_goal / daily_recurring / milestone */
    private String taskCategory;

    private String priority;

    private Integer estimatedMinutes;

    private Boolean completed;

    /** 重复周期类型（v2.4）：daily/weekly/interval/odd_day/even_day/weekday/weekend/monthly/custom */
    private String repeatType;

    /** 重复周期配置（v2.4，JSON 格式） */
    private String repeatConfig;
}