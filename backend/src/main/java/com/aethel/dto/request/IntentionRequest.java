package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 反馈调整意图请求体
 *
 * <p>用户对 AI 推测的调整意图进行确认或修正。</p>
 *
 * @author 人员B
 * @since 2026-06-05
 */
@Data
public class IntentionRequest {

    @NotBlank(message = "调整建议ID不能为空")
    private String adjustmentId;

    @NotBlank(message = "意图标签不能为空")
    private String intentionTag;

    @NotNull(message = "确认状态不能为空")
    private Boolean confirmed;

    /** 如果修正，用户给出的正确意图描述 */
    private String correction;
}
