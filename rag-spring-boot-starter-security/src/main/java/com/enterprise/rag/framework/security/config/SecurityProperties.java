package com.enterprise.rag.framework.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 安全认证配置属性。
 * <p>前缀 {@code rag.security}，业务方在 application.yml 覆盖即可；
 * 密钥默认值与旧版 JwtUtil 保持一致，保证平滑迁移。</p>
 */
@Data
@ConfigurationProperties(prefix = "rag.security")
public class SecurityProperties {

    /**
     * 是否开启 starter 鉴权拦截器。默认开启；需要回退到旧 AuthInterceptor 时置 false。
     */
    private boolean enabled = true;

    /**
     * JWT 签名密钥（HMAC-SHA），至少 32 字节。默认与旧 JwtUtil 相同，生产环境必须覆盖。
     */
    private String secret = "enterprise-rag-framework-secret-key-2024-please-change-it";

    /**
     * Token 有效期（毫秒），默认 24 小时。
     */
    private long expireTime = 24 * 60 * 60 * 1000L;

    /**
     * Token 请求头名称。
     */
    private String header = "Authorization";

    /**
     * Token 前缀。
     */
    private String prefix = "Bearer ";

    /**
     * 无需鉴权即可访问的路径（Ant 风格）。
     */
    private List<String> permitAll = new ArrayList<>(Arrays.asList(
            "/api/login",
            "/api/register",
            "/static/**",
            "/",
            "/index.html",
            "/favicon.ico",
            "/error"
    ));
}
