package com.enterprise.rag.vector.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 向量文档
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VectorDocument {

    private String id;

    private Long kbId;

    private Long docId;

    private Integer chunkIndex;

    private float[] vector;

    private String content;

    private String metadata;

    /**
     * 父块ID（父子分块模式下，子块检索到后，用父块内容回答）
     */
    private Long parentChunkId;
}
