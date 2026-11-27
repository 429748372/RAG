package com.enterprise.rag.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档 VO
 */
@Data
public class DocumentVO {

    private Long id;

    private Long kbId;

    private String title;

    private String fileName;

    private String fileType;

    private Long fileSize;

    private Integer chunkCount;

    private Integer status;

    private String statusText;

    private String errorMsg;

    private LocalDateTime createTime;
}
