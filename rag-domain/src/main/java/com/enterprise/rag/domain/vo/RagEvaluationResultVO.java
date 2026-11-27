package com.enterprise.rag.domain.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * RAG 评估结果 VO
 * 参考 RAG Skill 第九章：评估指标
 */
@Data
public class RagEvaluationResultVO {

    private Long id;

    /**
     * 知识库ID
     */
    private Long kbId;

    /**
     * 评估名称
     */
    private String evalName;

    // ========== 检索质量指标 ==========

    /**
     * 召回率（Recall）：相关文档被检索到的比例
     */
    private Double recallRate;

    /**
     * 精准率（Precision）：检索到的文档中相关的比例
     */
    private Double precisionRate;

    /**
     * MRR（平均倒数排名）：第一个相关文档的排名倒数平均值
     */
    private Double mrr;

    /**
     * 命中率（TopK 命中了至少一个相关文档的比例）
     */
    private Double hitRate;

    // ========== 回答质量指标 ==========

    /**
     * 事实准确性：答案中事实与原文一致的比例（0-1）
     */
    private Double factAccuracy;

    /**
     * 完整性：答案涵盖所需信息的程度（0-1）
     */
    private Double completeness;

    /**
     * 相关性：答案与问题的相关程度（0-1）
     */
    private Double relevance;

    /**
     * 幻觉率：答案中编造信息的比例（0-1，越低越好）
     */
    private Double hallucinationRate;

    // ========== 用户体验指标 ==========

    /**
     * 平均响应时间（毫秒）
     */
    private Long avgLatencyMs;

    /**
     * 平均 token 消耗
     */
    private Integer avgTokens;

    // ========== 综合评分 ==========

    /**
     * 综合得分（0-100）
     */
    private Double overallScore;

    /**
     * 测试题总数
     */
    private Integer totalQuestions;

    /**
     * 评估详情列表（单题评估时使用）
     */
    private List<SingleEvalResult> details;

    /**
     * 评估时间
     */
    private LocalDateTime evalTime;

    /**
     * 单题评估详情
     */
    @Data
    public static class SingleEvalResult {
        private Long questionId;
        private String question;
        private String answer;
        private String standardAnswer;

        // 检索指标
        private Double recall;
        private Double precision;
        private Integer firstRelevantRank;

        // 回答指标
        private Double factScore;
        private Double completenessScore;
        private Double relevanceScore;
        private Boolean hasHallucination;

        // 其他
        private Long latencyMs;
        private Integer tokens;
        private String errorMsg;
    }
}
