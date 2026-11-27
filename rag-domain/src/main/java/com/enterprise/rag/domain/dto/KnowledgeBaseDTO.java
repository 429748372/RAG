package com.enterprise.rag.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 知识库 DTO
 */
@Data
public class KnowledgeBaseDTO {

    private Long id;

    @NotBlank(message = "知识库名称不能为空")
    private String name;

    private String description;

    private String vectorStoreType = "milvus";

    private String embeddingProvider = "ollama";

    private String embeddingModel = "nomic-embed-text";

    private Integer embeddingDimension = 768;

    private Integer chunkSize = 500;

    private Integer chunkOverlap = 50;

    /**
     * 是否启用父子分块：0-不启用，1-启用
     */
    private Integer enableParentChild = 0;

    /**
     * 父块大小
     */
    private Integer parentChunkSize = 1500;

    /**
     * 子块大小
     */
    private Integer childChunkSize = 300;
}
