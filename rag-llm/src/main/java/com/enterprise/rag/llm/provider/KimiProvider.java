package com.enterprise.rag.llm.provider;

import com.enterprise.rag.llm.LlmProperties;

/**
 * Kimi Provider (月之暗面 Moonshot)
 */
public class KimiProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "https://api.moonshot.cn/v1";

    public KimiProvider(LlmProperties.ProviderConfig config) {
        super(config);
    }

    @Override
    protected String getChatEndpoint() {
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/chat/completions";
    }

    @Override
    protected String getEmbeddingEndpoint() {
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/embeddings";
    }

    @Override
    protected String getApiKey() {
        return config.getApiKey();
    }
}
