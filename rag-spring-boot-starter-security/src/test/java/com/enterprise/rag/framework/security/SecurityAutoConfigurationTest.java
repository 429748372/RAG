package com.enterprise.rag.framework.security;

import com.enterprise.rag.framework.security.config.SecurityProperties;
import com.enterprise.rag.framework.security.core.JwtTokenService;
import com.enterprise.rag.framework.security.core.TokenAuthenticationInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * security starter 自动装配集成测试：
 * 验证 Bean 注册、配置绑定、开关关闭、自定义退让。
 */
class SecurityAutoConfigurationTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    com.enterprise.rag.framework.security.config.RagSecurityAutoConfiguration.class));

    @Test
    void defaultBeansRegistered() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(SecurityProperties.class);
            assertThat(context).hasSingleBean(JwtTokenService.class);
            assertThat(context).hasSingleBean(TokenAuthenticationInterceptor.class);
            // 默认放行路径包含登录接口
            SecurityProperties props = context.getBean(SecurityProperties.class);
            assertThat(props.getPermitAll()).contains("/api/login");
            assertThat(props.getHeader()).isEqualTo("Authorization");
            assertThat(props.getPrefix()).isEqualTo("Bearer ");
        });
    }

    @Test
    void propertiesBoundFromYaml() {
        contextRunner
                .withPropertyValues(
                        "rag.security.expire-time=60000",
                        "rag.security.header=X-Token",
                        "rag.security.permit-all[0]=/public/**"
                )
                .run(context -> {
                    SecurityProperties props = context.getBean(SecurityProperties.class);
                    assertThat(props.getExpireTime()).isEqualTo(60000L);
                    assertThat(props.getHeader()).isEqualTo("X-Token");
                    assertThat(props.getPermitAll()).contains("/public/**");
                });
    }

    @Test
    void disabledByProperty() {
        contextRunner
                .withPropertyValues("rag.security.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(JwtTokenService.class);
                    assertThat(context).doesNotHaveBean(TokenAuthenticationInterceptor.class);
                });
    }

    @Test
    void customTokenServiceBackOff() {
        JwtTokenService custom = new JwtTokenService(new SecurityProperties());
        contextRunner
                .withBean(JwtTokenService.class, () -> custom)
                .run(context -> assertThat(context.getBean(JwtTokenService.class)).isSameAs(custom));
    }
}
