package com.enterprise.rag.llm.provider;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.llm.LlmProperties;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Ollama 本地大模型 Provider
 * - 聊天：使用 OpenAI 兼容接口 (/v1/chat/completions)
 * - 向量化：使用 Ollama 原生接口 (/api/embeddings)
 */
@Slf4j
public class OllamaProvider extends BaseOpenAiCompatibleProvider {

    private static final String DEFAULT_BASE_URL = "http://localhost:11434";

    public OllamaProvider(LlmProperties.ProviderConfig config) {
        super(config);
    }

    @Override
    protected String getChatEndpoint() {
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/v1/chat/completions";
    }

    @Override
    protected String getEmbeddingEndpoint() {
        String baseUrl = config.getBaseUrl() != null ? config.getBaseUrl() : DEFAULT_BASE_URL;
        return baseUrl + "/api/embeddings";
    }

    @Override
    protected String getApiKey() {
        // Ollama 不需要 API Key，但 Authorization header 还是要传（传什么都行）
        return "ollama";
    }

    /**
     * 重写 embedding 方法，适配 Ollama 原生 API 格式
     * 请求: {"model": "...", "prompt": "text"}
     * 响应: {"embedding": [...]}
     */
    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        long startTime = System.currentTimeMillis();
        try {
            String model = request.getModel() != null ? request.getModel() : config.getEmbeddingModel();
            List<float[]> embeddings = new ArrayList<>();

            // Ollama 原生 API 一次只支持一个 prompt，所以批量的话需要循环调用
            for (String text : request.getTexts()) {
                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("prompt", text);

                Request httpRequest = new Request.Builder()
                        .url(getEmbeddingEndpoint())
                        .header("Authorization", "Bearer " + getApiKey())
                        .header("Content-Type", "application/json")
                        .post(RequestBody.create(body.toJSONString(), MediaType.parse("application/json")))
                        .build();

                try (Response response = httpClient.newCall(httpRequest).execute()) {
                    String responseBody = response.body() != null ? response.body().string() : "";
                    if (!response.isSuccessful()) {
                        log.error("Ollama embedding failed: code={}, body={}", response.code(), responseBody);
                        throw new BusinessException(1004, "Embedding 生成失败: " + response.message());
                    }
                    JSONObject json = JSON.parseObject(responseBody);
                    com.alibaba.fastjson2.JSONArray embeddingArr = json.getJSONArray("embedding");
                    float[] vec = new float[embeddingArr.size()];
                    for (int i = 0; i < embeddingArr.size(); i++) {
                        vec[i] = embeddingArr.getFloatValue(i);
                    }
                    embeddings.add(vec);
                }
            }

            return EmbeddingResponse.builder()
                    .embeddings(embeddings)
                    .model(model)
                    .latencyMs(System.currentTimeMillis() - startTime)
                    .build();
        } catch (IOException e) {
            log.error("Ollama embedding error: {}", e.getMessage(), e);
            throw new BusinessException(1004, "Embedding 生成失败: " + e.getMessage());
        }
    }
}
