package com.enterprise.rag.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 知识库实体
 */
@Data
@TableName("rag_knowledge_base")
public class KnowledgeBase {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String description;

    private String vectorStoreType;

    private String vectorIndexName;

    private String embeddingProvider;

    private String embeddingModel;

    private Integer embeddingDimension;

    private Integer chunkSize;

    private Integer chunkOverlap;

    /**
     * 是否启用父子分块
     */
    private Integer enableParentChild;

    /**
     * 父块大小（用于回答，保证上下文完整）
     */
    private Integer parentChunkSize;

    /**
     * 子块大小（用于检索，保证精准度）
     */
    private Integer childChunkSize;

    private Integer status;

    private Long createdBy;

    private Long updatedBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
