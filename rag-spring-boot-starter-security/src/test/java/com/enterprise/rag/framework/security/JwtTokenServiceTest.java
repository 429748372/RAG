package com.enterprise.rag.framework.security;

import com.enterprise.rag.framework.security.config.SecurityProperties;
import com.enterprise.rag.framework.security.core.JwtTokenService;
import com.enterprise.rag.framework.security.core.LoginUser;
import com.enterprise.rag.framework.security.core.SecurityContext;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JwtTokenService 与 SecurityContext 核心逻辑测试。
 */
class JwtTokenServiceTest {

    private JwtTokenService buildService(long expireMs, String secret) {
        SecurityProperties props = new SecurityProperties();
        props.setExpireTime(expireMs);
        if (secret != null) {
            props.setSecret(secret);
        }
        return new JwtTokenService(props);
    }

    @Test
    void testGenerateAndParse() {
        JwtTokenService service = buildService(60_000L, null);
        String token = service.generateToken(1234567890123456789L, "alice");

        assertTrue(service.validateToken(token));
        LoginUser user = service.getLoginUser(token);
        assertEquals(1234567890123456789L, user.getUserId());
        assertEquals("alice", user.getUsername());
    }

    @Test
    void testTamperedTokenInvalid() {
        JwtTokenService service = buildService(60_000L, null);
        String token = service.generateToken(1L, "bob");
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertFalse(service.validateToken(tampered));
    }

    @Test
    void testExpiredToken() {
        // 过期时间设为负数，签发即过期
        JwtTokenService service = buildService(-1000L, null);
        String token = service.generateToken(1L, "carol");
        assertFalse(service.validateToken(token));
        assertThrows(ExpiredJwtException.class, () -> service.parseToken(token));
    }

    @Test
    void testDifferentSecretCannotParse() {
        JwtTokenService issuer = buildService(60_000L,
                "0123456789abcdef0123456789abcdef-secret-A");
        JwtTokenService verifier = buildService(60_000L,
                "fedcba9876543210fedcba9876543210-secret-B");
        String token = issuer.generateToken(7L, "dave");
        assertFalse(verifier.validateToken(token));
    }

    @Test
    void testSecurityContextThreadLocal() {
        assertNull(SecurityContext.getLoginUser());
        SecurityContext.setLoginUser(new LoginUser(99L, "erin"));
        assertEquals(99L, SecurityContext.getUserId());
        assertEquals("erin", SecurityContext.getUsername());
        SecurityContext.clear();
        assertNull(SecurityContext.getLoginUser());
        assertNull(SecurityContext.getUserId());
    }

    @AfterEach
    void tearDown() {
        SecurityContext.clear();
    }
}
