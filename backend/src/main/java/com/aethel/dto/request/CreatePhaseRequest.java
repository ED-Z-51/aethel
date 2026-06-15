package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 手动新增阶段请求体
 *
 * <p>用户手动编辑规划时新增阶段。所有手动改动自动记录到 adjustments 表。</p>
 *
 * @since 2026-06-06
 */
@Data
public class CreatePhaseRequest {

    @NotBlank(message = "规划ID不能为空")
    private String planId;

    @NotBlank(message = "阶段名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "起始周数不能为空")
    private Integer weekStart;

    @NotNull(message = "结束周数不能为空")
    private Integer weekEnd;

    private LocalDate startDate;

    private LocalDate endDate;

    /** 本阶段每日可用小时数（NULL 表示沿用规划的全局默认值） */
    private java.math.BigDecimal dailyHours;
}