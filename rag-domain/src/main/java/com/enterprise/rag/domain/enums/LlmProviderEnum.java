package com.enterprise.rag.domain.enums;

import lombok.Getter;

/**
 * LLM 提供商枚举
 */
@Getter
public enum LlmProviderEnum {

    OPENAI("openai", "OpenAI"),
    QWEN("qwen", "通义千问"),
    KIMI("kimi", "Kimi"),
    DEEPSEEK("deepseek", "DeepSeek"),
    CLAUDE("claude", "Claude"),
    ;

    private final String code;
    private final String desc;

    LlmProviderEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
