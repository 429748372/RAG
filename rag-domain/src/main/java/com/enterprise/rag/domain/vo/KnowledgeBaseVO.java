package com.enterprise.rag.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 知识库 VO
 */
@Data
public class KnowledgeBaseVO {

    private Long id;

    private String name;

    private String description;

    private String vectorStoreType;

    private String embeddingProvider;

    private String embeddingModel;

    private Integer documentCount;

    private Integer chunkCount;

    private Integer status;

    private LocalDateTime createTime;
}
