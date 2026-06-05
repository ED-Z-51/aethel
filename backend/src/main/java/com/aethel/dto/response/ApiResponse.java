package com.aethel.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 统一 API 响应格式
 *
 * <p>所有后端接口统一使用此格式返回：</p>
 * <pre>
 * {
 *   "code": 200,
 *   "message": "success",
 *   "data": { ... }
 * }
 * </pre>
 *
 * <p>通过静态工厂方法快速构建：</p>
 * <ul>
 *   <li>{@link #success(Object)} — 成功响应</li>
 *   <li>{@link #error(String)} — 业务错误（code=400）</li>
 *   <li>{@link #unauthorized(String)} — 未认证（code=401）</li>
 * </ul>
 *
 * @param <T> data 字段的类型
 * @author 人员B
 * @since 2026-06-04
 */
@Data
@AllArgsConstructor
public class ApiResponse<T> {
    private int code;
    private String message;
    private T data;

    /**
     * 成功响应（无自定义消息）。
     *
     * @param data 返回数据
     * @param <T>  数据类型
     * @return ApiResponse 实例，code=200, message="success"
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    /**
     * 成功响应（带自定义消息）。
     *
     * @param message 自定义成功消息
     * @param data    返回数据
     * @param <T>     数据类型
     * @return ApiResponse 实例，code=200
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(200, message, data);
    }

    /**
     * 错误响应（自定义状态码）。
     *
     * @param code    错误状态码（如 400, 404, 500）
     * @param message 错误描述
     * @param <T>     数据类型
     * @return ApiResponse 实例
     */
    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    /**
     * 错误响应（默认 400 状态码）。
     *
     * @param message 错误描述
     * @param <T>     数据类型
     * @return ApiResponse 实例，code=400
     */
    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(400, message, null);
    }

    /**
     * 未认证响应（默认 401 状态码）。
     *
     * @param message 错误描述
     * @param <T>     数据类型
     * @return ApiResponse 实例，code=401
     */
    public static <T> ApiResponse<T> unauthorized(String message) {
        return new ApiResponse<>(401, message, null);
    }
}