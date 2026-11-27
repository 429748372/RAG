package com.enterprise.rag.vector.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 搜索结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResult {

    private String id;

    private Long kbId;

    private Long docId;

    private Integer chunkIndex;

    private String content;

    private String metadata;

    private Double score;

    /**
     * 父块ID（父子分块模式：子块检索到后，用父块内容回答）
     */
    private Long parentChunkId;
}
