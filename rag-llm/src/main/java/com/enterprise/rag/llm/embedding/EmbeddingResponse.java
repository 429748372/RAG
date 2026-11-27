package com.enterprise.rag.llm.embedding;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Embedding 响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmbeddingResponse {

    private List<float[]> embeddings;

    private String model;

    private Integer promptTokens;

    private Integer totalTokens;

    private Long latencyMs;
}
