package com.enterprise.rag.llm.provider;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.llm.LlmProperties;
import com.enterprise.rag.llm.chat.ChatRequest;
import com.enterprise.rag.llm.chat.ChatResponse;
import com.enterprise.rag.llm.chat.ChatService;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import com.enterprise.rag.llm.embedding.EmbeddingService;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 基于 OpenAI 兼容协议的 LLM Provider 基类
 * 所有兼容 OpenAI API 的提供商都可以继承此类
 */
@Slf4j
public abstract class BaseOpenAiCompatibleProvider implements ChatService, EmbeddingService {

    protected final OkHttpClient httpClient;
    protected final LlmProperties.ProviderConfig config;

    protected BaseOpenAiCompatibleProvider(LlmProperties.ProviderConfig config) {
        this.config = config;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(config.getTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(config.getTimeout(), TimeUnit.MILLISECONDS)
                .writeTimeout(config.getTimeout(), TimeUnit.MILLISECONDS)
                .build();
    }

    protected abstract String getChatEndpoint();

    protected abstract String getEmbeddingEndpoint();

    protected abstract String getApiKey();

    @Override
    public ChatResponse chat(ChatRequest request) {
        long startTime = System.currentTimeMillis();
        try {
            JSONObject body = new JSONObject();
            body.put("model", request.getModel() != null ? request.getModel() : config.getChatModel());
            body.put("messages", request.getMessages());
            body.put("temperature", request.getTemperature() != null ? request.getTemperature() : config.getTemperature());
            if (request.getMaxTokens() != null) {
                body.put("max_tokens", request.getMaxTokens());
            }
            body.put("stream", false);

            Request httpRequest = new Request.Builder()
                    .url(getChatEndpoint())
                    .header("Authorization", "Bearer " + getApiKey())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(body.toJSONString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                String responseBody = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("LLM chat failed: code={}, body={}", response.code(), responseBody);
                    throw new BusinessException(1006, "LLM 调用失败: " + response.message());
                }
                JSONObject json = JSON.parseObject(responseBody);
                String content = json.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content");

                JSONObject usage = json.getJSONObject("usage");
                int promptTokens = usage != null ? usage.getIntValue("prompt_tokens", 0) : 0;
                int completionTokens = usage != null ? usage.getIntValue("completion_tokens", 0) : 0;
                int totalTokens = usage != null ? usage.getIntValue("total_tokens", 0) : 0;

                return ChatResponse.builder()
                        .content(content)
                        .model(json.getString("model"))
                        .promptTokens(promptTokens)
                        .completionTokens(completionTokens)
                        .totalTokens(totalTokens)
                        .latencyMs(System.currentTimeMillis() - startTime)
                        .build();
            }
        } catch (IOException e) {
            log.error("LLM chat error: {}", e.getMessage(), e);
            throw new BusinessException(1006, "LLM 调用失败: " + e.getMessage());
        }
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        long startTime = System.currentTimeMillis();
        try {
            JSONObject body = new JSONObject();
            body.put("model", request.getModel() != null ? request.getModel() : config.getEmbeddingModel());
            body.put("input", request.getTexts());

            Request httpRequest = new Request.Builder()
                    .url(getEmbeddingEndpoint())
                    .header("Authorization", "Bearer " + getApiKey())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(body.toJSONString(), MediaType.parse("application/json")))
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                String responseBody = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("LLM embedding failed: code={}, body={}", response.code(), responseBody);
                    throw new BusinessException(1004, "Embedding 生成失败: " + response.message());
                }
                JSONObject json = JSON.parseObject(responseBody);
                JSONArray data = json.getJSONArray("data");

                List<float[]> embeddings = new ArrayList<>();
                for (int i = 0; i < data.size(); i++) {
                    JSONArray embedding = data.getJSONObject(i).getJSONArray("embedding");
                    float[] vec = new float[embedding.size()];
                    for (int j = 0; j < embedding.size(); j++) {
                        vec[j] = embedding.getFloatValue(j);
                    }
                    embeddings.add(vec);
                }

                JSONObject usage = json.getJSONObject("usage");
                int promptTokens = usage != null ? usage.getIntValue("prompt_tokens", 0) : 0;
                int totalTokens = usage != null ? usage.getIntValue("total_tokens", 0) : 0;

                return EmbeddingResponse.builder()
                        .embeddings(embeddings)
                        .model(json.getString("model"))
                        .promptTokens(promptTokens)
                        .totalTokens(totalTokens)
                        .latencyMs(System.currentTimeMillis() - startTime)
                        .build();
            }
        } catch (IOException e) {
            log.error("LLM embedding error: {}", e.getMessage(), e);
            throw new BusinessException(1004, "Embedding 生成失败: " + e.getMessage());
        }
    }
}
