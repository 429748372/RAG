package com.enterprise.rag.framework.security.config;

import com.enterprise.rag.framework.security.core.JwtTokenService;
import com.enterprise.rag.framework.security.core.TokenAuthenticationInterceptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 安全认证自动装配入口（仿芋道 yudao-spring-boot-starter-security）。
 * <p>引入本 starter 即自动获得 JWT Token 服务与鉴权拦截器；
 * 通过 {@code rag.security.enabled=false} 可整体关闭以便回退旧实现。</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SecurityProperties.class)
@ConditionalOnProperty(prefix = "rag.security", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RagSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtTokenService jwtTokenService(SecurityProperties properties) {
        return new JwtTokenService(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public TokenAuthenticationInterceptor tokenAuthenticationInterceptor(SecurityProperties properties,
                                                                         JwtTokenService jwtTokenService) {
        return new TokenAuthenticationInterceptor(properties, jwtTokenService);
    }

    @Bean
    public WebMvcConfigurer ragSecurityWebMvcConfigurer(TokenAuthenticationInterceptor interceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor).addPathPatterns("/**");
            }
        };
    }
}
