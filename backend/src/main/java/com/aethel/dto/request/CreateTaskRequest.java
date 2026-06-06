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

    private String type = "daily";

    private String priority = "P1";

    private Integer estimatedMinutes;
}