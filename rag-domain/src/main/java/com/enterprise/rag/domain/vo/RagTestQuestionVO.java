package com.enterprise.rag.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * RAG 测试题 VO
 */
@Data
public class RagTestQuestionVO {

    private Long id;

    /**
     * 知识库ID
     */
    private Long kbId;

    /**
     * 测试问题
     */
    private String question;

    /**
     * 标准/参考答案
     */
    private String standardAnswer;

    /**
     * 应该命中的文档ID列表（用于计算召回率）
     */
    private List<Long> expectedDocIds;

    /**
     * 问题类型：fact(事实性), summary(总结性), reasoning(推理类)
     */
    private String questionType;

    /**
     * 难度：easy, medium, hard
     */
    private String difficulty;

    /**
     * 备注
     */
    private String remark;

    private LocalDateTime createTime;
}
