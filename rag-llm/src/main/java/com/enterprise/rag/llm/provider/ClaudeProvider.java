package com.enterprise.rag.llm.provider;

import com.enterprise.rag.llm.LlmProperties;

/**
 * Claude Provider (Anthropic)
 */
public class ClaudeProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "https://api.anthropic.com/v1";

    public ClaudeProvider(LlmProperties.ProviderConfig config) {
        super(config);
    }

    @Override
    protected String getChatEndpoint() {
        // Anthropic 官方 API 不是完全兼容 OpenAI，这里使用兼容端点或第三方代理
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/messages";
    }

    @Override
    protected String getEmbeddingEndpoint() {
        // Claude 暂无原生 embedding，可通过 base_url 指定兼容代理
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/embeddings";
    }

    @Override
    protected String getApiKey() {
        return config.getApiKey();
    }
}
