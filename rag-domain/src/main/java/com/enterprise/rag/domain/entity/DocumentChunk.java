package com.enterprise.rag.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档片段实体
 */
@Data
@TableName("rag_document_chunk")
public class DocumentChunk {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long kbId;

    private Long docId;

    private Integer chunkIndex;

    private String content;

    private String vectorId;

    private Integer wordCount;

    private Integer tokenCount;

    private String metadata;

    /**
     * 块类型：0-子块（child，用于检索），1-父块（parent，用于回答）
     */
    private Integer chunkType;

    /**
     * 父块ID（子块关联的父块）
     */
    private Long parentChunkId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private Integer deleted;
}
