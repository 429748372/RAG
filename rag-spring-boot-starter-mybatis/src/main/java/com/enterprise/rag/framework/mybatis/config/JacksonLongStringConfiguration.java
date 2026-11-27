package com.enterprise.rag.framework.mybatis.config;

import com.enterprise.rag.framework.mybatis.jackson.LongToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Jackson 定制配置。
 * <p>全局把 {@link Long} 与 long 基本类型序列化为字符串，
 * 从根源上解决雪花 ID 在前端 JS 的精度丢失问题，无需在每个字段上加注解。</p>
 */
@Configuration(proxyBeanMethods = false)
public class JacksonLongStringConfiguration {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer longToStringCustomizer() {
        return builder -> {
            builder.serializerByType(Long.class, LongToStringSerializer.INSTANCE);
            builder.serializerByType(Long.TYPE, LongToStringSerializer.INSTANCE);
        };
    }
}
