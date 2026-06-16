package com.aethel.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class GeneratePlanRequest {

    @NotBlank(message = "目标描述不能为空")
    private String goal;

    @Min(value = 1, message = "周期必须大于0周")
    private Integer durationWeeks;

    @DecimalMin(value = "0.1", message = "每日时间必须大于0小时")
    private Double dailyHours;

    private String currentLevel;

    /** v2.1: 来自对话确认的完整规划数据（含 phases/tasks），非空时跳过 LLM 直接保存 */
    private List<Map<String, Object>> phases;
}
