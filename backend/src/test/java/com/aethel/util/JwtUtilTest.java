package com.aethel.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 令牌工具类单元测试
 */
class JwtUtilTest {

    private static final String SECRET = "aethel-secret-key-for-jwt-token-2026-06-04-for-test";
    private static final long EXPIRATION = 604800000L; // 7天

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, EXPIRATION);

    @Test
    @DisplayName("生成 Token → 应返回非空字符串，包含三段以点分隔")
    void generateToken_shouldReturnValidJwt() {
        String token = jwtUtil.generateToken("user-001");
        assertNotNull(token);
        assertFalse(token.isBlank());
        String[] parts = token.split("\\.");
        assertEquals(3, parts.length, "JWT 应由 header.payload.signature 三段组成");
    }

    @Test
    @DisplayName("从 Token 提取 userId → 应与生成时一致")
    void getUserIdFromToken_shouldReturnOriginalUserId() {
        String userId = "user-abc-123";
        String token = jwtUtil.generateToken(userId);
        String extracted = jwtUtil.getUserIdFromToken(token);
        assertEquals(userId, extracted);
    }

    @Test
    @DisplayName("验证有效 Token → 返回 true")
    void validateToken_validToken_shouldReturnTrue() {
        String token = jwtUtil.generateToken("user-001");
        assertTrue(jwtUtil.validateToken(token));
    }

    @Test
    @DisplayName("验证无效 Token → 返回 false")
    void validateToken_invalidToken_shouldReturnFalse() {
        assertFalse(jwtUtil.validateToken("invalid.jwt.token"));
        assertFalse(jwtUtil.validateToken(""));
        assertFalse(jwtUtil.validateToken("abc.def.ghi"));
    }

    @Test
    @DisplayName("不同用户 ID 生成不同 Token")
    void generateToken_differentUsers_shouldReturnDifferentTokens() {
        String token1 = jwtUtil.generateToken("user-a");
        String token2 = jwtUtil.generateToken("user-b");
        assertNotEquals(token1, token2);
    }
}