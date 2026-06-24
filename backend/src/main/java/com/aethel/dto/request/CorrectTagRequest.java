package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户校正标签请求体
 *
 * <p>用户可校正 AI 对自身优势/弱点的判断。</p>
 *
 * @since 2026-06-06
 */
@Data
public class CorrectTagRequest {

    @NotBlank(message = "标签类型不能为空")
    private String tagType;         // "strength" 或 "weakness"

    @NotBlank(message = "标签名称不能为空")
    private String tagName;         // 原标签名

    private String correction;      // "confirm" 确认 / "reject" 不准确 / "update" 修改

    private String updatedTag;      // 修改后的新标签名（当 correction=update 时）

    private String reason;          // 用户填写的理由
}
