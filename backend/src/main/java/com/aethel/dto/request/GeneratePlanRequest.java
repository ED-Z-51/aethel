package com.aethel.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class GeneratePlanRequest {

    @NotBlank(message = "目标描述不能为空")
    private String goal;

    @Min(value = 1, message = "周期必须大于0周")
    private Integer durationWeeks;

    @Min(value = 1, message = "每日时间必须大于0小时")
    private Integer dailyHours;

    private String currentLevel;
}
