package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 请求调整规划请求体
 *
 * <p>用户请求 AI 对当前规划进行调整，需提供规划 ID 和调整原因。</p>
 *
 * @author 人员B
 * @since 2026-06-05
 */
@Data
public class AdjustRequest {

    @NotBlank(message = "规划ID不能为空")
    private String planId;

    @NotBlank(message = "调整原因不能为空")
    private String reason;
}
