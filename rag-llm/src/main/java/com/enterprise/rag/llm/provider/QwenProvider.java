package com.enterprise.rag.llm.provider;

import com.enterprise.rag.llm.LlmProperties;

/**
 * 通义千问 Provider (阿里云 DashScope)
 */
public class QwenProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    public QwenProvider(LlmProperties.ProviderConfig config) {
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
