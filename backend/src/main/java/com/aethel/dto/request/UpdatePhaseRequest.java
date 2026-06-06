package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;

/**
 * 手动更新阶段请求体
 *
 * @since 2026-06-06
 */
@Data
public class UpdatePhaseRequest {

    @NotBlank(message = "阶段ID不能为空")
    private String phaseId;

    private String name;

    private String description;

    private Integer weekStart;

    private Integer weekEnd;

    private LocalDate startDate;

    private LocalDate endDate;
}