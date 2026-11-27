package com.enterprise.rag.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档实体
 */
@Data
@TableName("rag_document")
public class Document {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long kbId;

    private String title;

    private String fileName;

    private String fileType;

    private Long fileSize;

    private String filePath;

    private String fileUrl;

    private Integer chunkCount;

    private Integer status;

    private String errorMsg;

    private Long createdBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
