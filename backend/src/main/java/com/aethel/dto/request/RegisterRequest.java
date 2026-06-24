package com.aethel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户注册请求体
 *
 * <p>包含用户名、密码（选填邮箱），所有字段经过 Validation 校验。</p>
 *
 * @author 人员A
 * @since 2026-06-04
 */
@Data
public class RegisterRequest {
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 20, message = "用户名长度必须在3-20字符之间")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度必须在6-20字符之间")
    private String password;

    /** 邮箱（选填） */
    private String email;
}