package com.aethel.service;

import com.aethel.dto.request.LoginRequest;
import com.aethel.dto.request.RegisterRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.User;
import com.aethel.mapper.UserMapper;
import com.aethel.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 用户认证业务逻辑
 *
 * <p>提供注册和登录服务：</p>
 * <ul>
 *   <li>注册：校验用户名唯一性，密码 BCrypt 加密后入库</li>
 *   <li>登录：校验密码，签发 JWT 令牌</li>
 * </ul>
 *
 * @author 人员A
 * @since 2026-06-04
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 用户注册。
     *
     * @param request 注册请求（用户名、密码、选填邮箱）
     * @return ApiResponse，成功返回用户 ID 和用户名
     */
    public ApiResponse<?> register(RegisterRequest request) {
        if (userMapper.findByUsername(request.getUsername()) != null) {
            return ApiResponse.error("用户名已存在");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());

        userMapper.insert(user);

        return ApiResponse.success("注册成功", Map.of(
            "user_id", user.getUserId(),
            "username", user.getUsername()
        ));
    }

    /**
     * 用户登录。
     *
     * @param request 登录请求（用户名、密码）
     * @return ApiResponse，成功返回 JWT Token 和用户信息
     */
    public ApiResponse<?> login(LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername());
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            return ApiResponse.unauthorized("用户名或密码错误");
        }

        String token = jwtUtil.generateToken(user.getUserId());

        return ApiResponse.success("登录成功", Map.of(
            "token", token,
            "user", Map.of(
                "user_id", user.getUserId(),
                "username", user.getUsername()
            )
        ));
    }
}