package com.enterprise.rag.llm.provider;

import com.enterprise.rag.llm.LlmProperties;

/**
 * OpenAI Provider
 */
public class OpenAiProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";

    public OpenAiProvider(LlmProperties.ProviderConfig config) {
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
