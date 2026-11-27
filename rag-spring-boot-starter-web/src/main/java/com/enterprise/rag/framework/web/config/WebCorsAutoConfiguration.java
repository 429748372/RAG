package com.enterprise.rag.framework.web.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * 跨域配置（仿芋道 yudao-spring-boot-starter-web 的 CORS 自动装配）。
 * <p>默认放开常用方法与头；生产环境可通过配置类覆盖本 Bean
 * （{@link ConditionalOnMissingBean} 保证用户自定义优先）。</p>
 */
@Configuration(proxyBeanMethods = false)
public class WebCorsAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "ragCorsFilter")
    public CorsFilter ragCorsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        // 允许所有来源（携带 Cookie 的场景需改为具体域名并 setAllowCredentials(true)）
        config.addAllowedOriginPattern("*");
        config.addAllowedHeader("*");
        config.addAllowedMethod("*");
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}
