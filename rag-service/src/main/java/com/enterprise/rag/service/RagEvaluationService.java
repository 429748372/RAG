package com.enterprise.rag.service;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.domain.vo.RagEvaluationResultVO;
import com.enterprise.rag.domain.vo.RagTestQuestionVO;

import java.util.List;

/**
 * RAG 评估服务
 * 参考 RAG Prompt Engineering Skill 第九章：评估指标
 *
 * 评估维度：
 * - 检索质量：召回率、精准率、MRR
 * - 回答质量：事实准确性、完整性、相关性、幻觉率
 * - 用户体验：响应时间、一次解决率
 */
public interface RagEvaluationService {

    /**
     * 添加测试题
     */
    Long addTestQuestion(RagTestQuestionVO questionVO);

    /**
     * 获取测试题列表
     */
    PageResult<RagTestQuestionVO> getTestQuestionPage(Long kbId, int pageNum, int pageSize);

    /**
     * 删除测试题
     */
    void deleteTestQuestion(Long id);

    /**
     * 运行单题评估
     */
    RagEvaluationResultVO evaluateQuestion(Long testQuestionId);

    /**
     * 批量运行评估（整个知识库的测试集）
     */
    RagEvaluationResultVO evaluateBatch(Long kbId, int limit);

    /**
     * 获取评估历史记录
     */
    PageResult<RagEvaluationResultVO> getEvaluationHistory(Long kbId, int pageNum, int pageSize);
}
