package com.enterprise.rag.llm.embedding;

import java.util.List;

/**
 * Embedding 服务接口
 */
public interface EmbeddingService {

    /**
     * 批量生成向量
     */
    EmbeddingResponse embed(EmbeddingRequest request);

    /**
     * 单文本生成向量
     */
    default float[] embedSingle(String text) {
        EmbeddingRequest request = EmbeddingRequest.builder()
                .texts(List.of(text))
                .build();
        EmbeddingResponse response = embed(request);
        return response.getEmbeddings().get(0);
    }
}
