package com.aethel.service;

import com.aethel.dto.request.LoginRequest;
import com.aethel.dto.request.RegisterRequest;
import com.aethel.dto.response.ApiResponse;
import com.aethel.entity.User;
import com.aethel.mapper.UserMapper;
import com.aethel.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 用户认证服务单元测试
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtUtil = new JwtUtil("test-secret-key-for-jwt-token-2026-06-04", 3600000L);
        authService = new AuthService(userMapper, passwordEncoder, jwtUtil);
    }

    // ==================== 注册 ====================

    @Test
    @DisplayName("注册成功 → 返回 code=200，含 user_id 和 username")
    void register_shouldSucceed() {
        when(userMapper.findByUsername("newuser")).thenReturn(null);
        when(userMapper.insert(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setUserId("generated-uuid");
            return 1;
        });

        RegisterRequest request = new RegisterRequest();
        request.setUsername("newuser");
        request.setPassword("pass123456");
        request.setEmail("test@test.com");

        ApiResponse<?> res = authService.register(request);
        assertEquals(200, res.getCode());
        assertNotNull(res.getData());
        assertTrue(res.getData() instanceof Map);
        @SuppressWarnings("unchecked")
        Map<String, String> data = (Map<String, String>) res.getData();
        assertEquals("generated-uuid", data.get("user_id"));
        assertEquals("newuser", data.get("username"));
    }

    @Test
    @DisplayName("注册时用户名重复 → 返回 code=400")
    void register_duplicateUsername_shouldReturnError() {
        when(userMapper.findByUsername("dupuser")).thenReturn(new User());

        RegisterRequest request = new RegisterRequest();
        request.setUsername("dupuser");

        ApiResponse<?> res = authService.register(request);
        assertEquals(400, res.getCode());
        assertEquals("用户名已存在", res.getMessage());
        verify(userMapper, never()).insert(any());
    }

    // ==================== 登录 ====================

    @Test
    @DisplayName("登录成功 → 返回 code=200，含 token 和 user")
    void login_shouldSucceed() {
        User user = new User();
        user.setUserId("user-001");
        user.setUsername("testuser");
        user.setPassword(passwordEncoder.encode("correct-pw"));

        when(userMapper.findByUsername("testuser")).thenReturn(user);

        LoginRequest request = new LoginRequest();
        request.setUsername("testuser");
        request.setPassword("correct-pw");

        ApiResponse<?> res = authService.login(request);
        assertEquals(200, res.getCode());
        assertNotNull(res.getData());
    }

    @Test
    @DisplayName("登录密码错误 → 返回 code=401")
    void login_wrongPassword_shouldReturnUnauthorized() {
        User user = new User();
        user.setUserId("user-001");
        user.setUsername("testuser");
        user.setPassword(passwordEncoder.encode("correct-pw"));

        when(userMapper.findByUsername("testuser")).thenReturn(user);

        LoginRequest request = new LoginRequest();
        request.setUsername("testuser");
        request.setPassword("wrong-pw");

        ApiResponse<?> res = authService.login(request);
        assertEquals(401, res.getCode());
        assertEquals("用户名或密码错误", res.getMessage());
    }

    @Test
    @DisplayName("登录用户不存在 → 返回 code=401")
    void login_userNotFound_shouldReturnUnauthorized() {
        when(userMapper.findByUsername("ghost")).thenReturn(null);

        LoginRequest request = new LoginRequest();
        request.setUsername("ghost");
        request.setPassword("any");

        ApiResponse<?> res = authService.login(request);
        assertEquals(401, res.getCode());
    }
}