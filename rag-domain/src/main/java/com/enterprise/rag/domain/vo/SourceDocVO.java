package com.enterprise.rag.domain.vo;

import lombok.Data;

/**
 * 引用文档 VO
 */
@Data
public class SourceDocVO {

    private Long docId;

    private String docTitle;

    private Integer chunkIndex;

    private String content;

    private Double score;
}
