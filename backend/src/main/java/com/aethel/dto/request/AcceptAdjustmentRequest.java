package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 采纳调整建议请求体
 *
 * <p>用户确认采纳 AI 生成的规划调整建议。</p>
 *
 * @author 人员B
 * @since 2026-06-05
 */
@Data
public class AcceptAdjustmentRequest {

    @NotBlank(message = "调整建议ID不能为空")
    private String adjustmentId;
}
