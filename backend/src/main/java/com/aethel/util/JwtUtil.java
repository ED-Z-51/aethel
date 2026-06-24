package com.aethel.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 令牌工具类
 *
 * <p>负责 JWT 令牌的生成、解析和验证。
 * 使用 HMAC-SHA256 算法签名，密钥和过期时间从 application.yml 读取。</p>
 *
 * @author 人员B
 * @since 2026-06-04
 */
@Component
public class JwtUtil {

    /** 签名密钥 */
    private final SecretKey key;
    /** 令牌过期时间（毫秒） */
    private final long expiration;

    public JwtUtil(@Value("${jwt.secret}") String secret,
                   @Value("${jwt.expiration}") long expiration) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }

    /**
     * 为用户生成 JWT 令牌。
     *
     * @param userId 用户唯一标识
     * @return JWT 字符串
     */
    public String generateToken(String userId) {
        return Jwts.builder()
                .subject(userId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key)
                .compact();
    }

    /**
     * 从 JWT 令牌中提取用户 ID。
     *
     * @param token JWT 字符串
     * @return 用户 ID
     */
    public String getUserIdFromToken(String token) {
        return getClaims(token).getSubject();
    }

    /**
     * 验证 JWT 令牌是否有效。
     *
     * @param token JWT 字符串
     * @return true 有效，false 无效或已过期
     */
    public boolean validateToken(String token) {
        try {
            getClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 解析 JWT 令牌获取 Claims。
     *
     * @param token JWT 字符串
     * @return Claims 载荷
     */
    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}