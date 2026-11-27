package com.enterprise.rag.framework.security.core;

import com.enterprise.rag.framework.security.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT Token 服务（可注入 Bean，替代旧的静态 JwtUtil）。
 * <p>密钥与过期时间来自 {@link SecurityProperties}，算法与旧 JwtUtil 完全一致，
 * 因此历史已签发的 Token 在相同密钥下仍可解析。</p>
 */
@Slf4j
public class JwtTokenService {

    private static final String CLAIM_USER_ID = "userId";
    private static final String CLAIM_USERNAME = "username";

    private final SecurityProperties properties;
    private final SecretKey key;

    public JwtTokenService(SecurityProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成 Token
     */
    public String generateToken(Long userId, String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_USER_ID, userId);
        claims.put(CLAIM_USERNAME, username);
        Date now = new Date();
        return Jwts.builder()
                .claims(claims)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + properties.getExpireTime()))
                .signWith(key)
                .compact();
    }

    /**
     * 解析 Token，失败抛出 JwtException 子类
     */
    public Claims parseToken(String token) throws ExpiredJwtException, JwtException {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 校验 Token 是否有效
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            log.warn("Token 验证失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 从 Token 解析登录用户
     */
    public LoginUser getLoginUser(String token) {
        Claims claims = parseToken(token);
        Long userId = claims.get(CLAIM_USER_ID, Long.class);
        String username = claims.get(CLAIM_USERNAME, String.class);
        return new LoginUser(userId, username);
    }

    public long getExpireTime() {
        return properties.getExpireTime();
    }
}
