package com.enterprise.rag.domain.vo;

import lombok.Data;
import java.util.List;

/**
 * 问答返回 VO
 */
@Data
public class QaAnswerVO {

    private String answer;

    private List<SourceDocVO> sourceDocs;

    private Integer promptTokens;

    private Integer completionTokens;

    private Long latencyMs;
}
