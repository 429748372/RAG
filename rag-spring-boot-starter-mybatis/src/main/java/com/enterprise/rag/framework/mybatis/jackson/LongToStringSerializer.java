package com.enterprise.rag.framework.mybatis.jackson;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;

/**
 * Long → String 序列化器。
 * <p>雪花算法生成的 Long 型 ID 超过 JavaScript Number.MAX_SAFE_INTEGER（2^53-1）时，
 * 前端 JS 会丢失精度，导致回传 ID 与后端不一致。统一把 Long 序列化为字符串可彻底规避。
 * 仅影响 JSON 输出，Java 侧仍保持 Long 类型，数据库与运算不受影响。</p>
 */
public class LongToStringSerializer extends JsonSerializer<Long> {

    public static final LongToStringSerializer INSTANCE = new LongToStringSerializer();

    @Override
    public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
        } else {
            gen.writeString(value.toString());
        }
    }
}
