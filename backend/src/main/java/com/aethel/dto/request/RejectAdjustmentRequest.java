package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 忽略调整建议请求体
 *
 * <p>用户选择忽略 AI 生成的调整建议。</p>
 *
 * @author 人员B
 * @since 2026-06-05
 */
@Data
public class RejectAdjustmentRequest {

    @NotBlank(message = "调整建议ID不能为空")
    private String adjustmentId;
}
