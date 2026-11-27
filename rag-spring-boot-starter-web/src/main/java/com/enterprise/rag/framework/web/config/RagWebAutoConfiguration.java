package com.enterprise.rag.framework.web.config;

import com.enterprise.rag.framework.web.exception.GlobalExceptionHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Web 能力自动装配入口。
 * <p>业务模块引入本 starter 即自动获得全局异常处理；
 * 若业务方需要自定义处理器，可声明自己的 {@link GlobalExceptionHandler}，
 * 此处通过 {@link ConditionalOnMissingBean} 退让。</p>
 */
@Configuration(proxyBeanMethods = false)
public class RagWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }
}
