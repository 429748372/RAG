package com.enterprise.rag.llm;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * LLM 配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "rag.llm")
public class LlmProperties {

    private String defaultProvider = "openai";

    private String defaultChatModel = "gpt-3.5-turbo";

    private String defaultEmbeddingModel = "text-embedding-ada-002";

    private Integer defaultDimension = 1536;

    private Map<String, ProviderConfig> providers = new HashMap<>();

    @Data
    public static class ProviderConfig {
        private String apiKey;
        private String baseUrl;
        private String chatModel;
        private String embeddingModel;
        private Integer embeddingDimension;
        private Double temperature = 0.7;
        private Integer maxTokens = 2048;
        private Long timeout = 60000L;
    }
}
