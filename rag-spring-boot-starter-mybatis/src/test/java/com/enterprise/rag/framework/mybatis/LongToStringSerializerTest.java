package com.enterprise.rag.framework.mybatis;

import com.enterprise.rag.framework.mybatis.dataobject.BaseDO;
import com.enterprise.rag.framework.mybatis.jackson.LongToStringSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Long 转 String 序列化与 BaseDO 验证（不依赖数据库与 Spring 容器）。
 */
class LongToStringSerializerTest {

    /**
     * 测试用实体：含 Long ID 与继承 BaseDO 的审计字段
     */
    @lombok.Data
    @lombok.EqualsAndHashCode(callSuper = true)
    static class DemoEntity extends BaseDO {
        private Long id;
        private String name;
    }

    private ObjectMapper buildMapper() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule module = new SimpleModule();
        // 与 JacksonLongStringConfiguration 注册的是同一个序列化器
        module.addSerializer(Long.class, LongToStringSerializer.INSTANCE);
        module.addSerializer(Long.TYPE, LongToStringSerializer.INSTANCE);
        mapper.registerModule(module);
        return mapper;
    }

    @Test
    void longIdShouldSerializeAsString() throws Exception {
        ObjectMapper mapper = buildMapper();
        DemoEntity entity = new DemoEntity();
        // 超出 JS 安全整数范围（2^53-1）的雪花 ID
        long snowflakeId = 1895701234567890123L;
        entity.setId(snowflakeId);
        entity.setName("test");

        String json = mapper.writeValueAsString(entity);
        // Long 必须以字符串形式出现（带引号），否则前端会丢精度
        assertTrue(json.contains("\"id\":\"" + snowflakeId + "\""),
                "雪花 ID 应序列化为字符串，实际：" + json);
    }

    @Test
    void baseDoShouldContainAuditFields() {
        DemoEntity entity = new DemoEntity();
        entity.setCreator(0L);
        entity.setUpdater(0L);
        entity.setDeleted(0);
        assertEquals(0L, entity.getCreator());
        assertEquals(0, entity.getDeleted());
        assertTrue(BaseDO.class.isAssignableFrom(DemoEntity.class));
    }

    @Test
    void nullLongShouldSerializeAsNull() throws Exception {
        ObjectMapper mapper = buildMapper();
        DemoEntity entity = new DemoEntity();
        entity.setId(null);
        String json = mapper.writeValueAsString(entity);
        assertTrue(json.contains("\"id\":null"), "null Long 应输出 null，实际：" + json);
    }
}
