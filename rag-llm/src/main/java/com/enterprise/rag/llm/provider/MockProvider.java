package com.enterprise.rag.llm.provider;

import com.enterprise.rag.llm.chat.ChatRequest;
import com.enterprise.rag.llm.chat.ChatResponse;
import com.enterprise.rag.llm.chat.ChatService;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import com.enterprise.rag.llm.embedding.EmbeddingService;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Mock LLM 提供商
 * 用于没有配置真实 API Key 时的测试和演示
 * Embedding 使用基于文本哈希的伪随机向量，保证相同文本生成相同向量
 */
@Slf4j
public class MockProvider implements ChatService, EmbeddingService {

    private final int defaultDimension;
    private final Random random = new Random(42); // 固定种子，每次启动结果一致

    public MockProvider(int dimension) {
        this.defaultDimension = dimension;
        log.info("Mock LLM provider initialized, dimension={}", dimension);
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        List<float[]> embeddings = new ArrayList<>();
        for (String text : request.getTexts()) {
            float[] vector = generateConsistentVector(text, defaultDimension);
            embeddings.add(vector);
        }
        return EmbeddingResponse.builder()
                .embeddings(embeddings)
                .model("mock-embedding")
                .build();
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        // Mock 聊天：返回一个简单的回复
        String mockReply = "【Mock模式】这是一个模拟回复。当前没有配置真实的LLM API Key，" +
                "请在 application.yml 中配置 DeepSeek/OpenAI 等提供商的 API Key 以使用真实对话功能。\n\n" +
                "你的问题是：" + request.getMessages().get(request.getMessages().size() - 1).getContent();
        return ChatResponse.builder()
                .content(mockReply)
                .model("mock-chat")
                .promptTokens(0)
                .completionTokens(0)
                .totalTokens(0)
                .build();
    }

    /**
     * 基于文本内容生成一致的向量（相同文本生成相同向量）
     * 使用文本的哈希值作为随机种子，保证一致性
     */
    private float[] generateConsistentVector(String text, int dimension) {
        float[] vector = new float[dimension];
        // 用文本的 hashCode 作为种子，保证相同文本生成相同向量
        int seed = text.hashCode();
        Random textRandom = new Random(seed);
        float norm = 0f;
        for (int i = 0; i < dimension; i++) {
            // 生成 -1 到 1 之间的随机值
            float v = textRandom.nextFloat() * 2 - 1;
            vector[i] = v;
            norm += v * v;
        }
        // 单位化
        norm = (float) Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < dimension; i++) {
                vector[i] /= norm;
            }
        }
        return vector;
    }
}
