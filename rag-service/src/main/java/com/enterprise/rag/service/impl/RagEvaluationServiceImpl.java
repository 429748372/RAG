package com.enterprise.rag.service.impl;

import com.alibaba.fastjson2.JSON;
import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import com.enterprise.rag.domain.vo.RagEvaluationResultVO;
import com.enterprise.rag.domain.vo.RagTestQuestionVO;
import com.enterprise.rag.domain.vo.SourceDocVO;
import com.enterprise.rag.llm.LlmProviderFactory;
import com.enterprise.rag.llm.chat.ChatRequest;
import com.enterprise.rag.llm.chat.ChatResponse;
import com.enterprise.rag.service.QaService;
import com.enterprise.rag.service.RagEvaluationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RAG 评估服务实现
 * 参考 RAG Prompt Engineering Skill 第九章：评估指标
 *
 * 支持两种评估方式：
 * 1. 自动评估（LLM as Judge）：用大模型评分回答质量
 * 2. 检索指标评估：基于标准文档计算召回率、精准率、MRR 等
 */
@Slf4j
@Service
public class RagEvaluationServiceImpl implements RagEvaluationService {

    @Resource
    private QaService qaService;

    @Resource
    private LlmProviderFactory llmProviderFactory;

    // 简单内存存储（生产环境建议用数据库）
    private final Map<Long, RagTestQuestionVO> testQuestionStore = new ConcurrentHashMap<>();
    private final Map<Long, RagEvaluationResultVO> evalResultStore = new ConcurrentHashMap<>();
    private long questionIdSeq = 1;
    private long evalIdSeq = 1;

    /**
     * LLM 评估 Prompt - 评估回答质量
     */
    private static final String EVALUATION_PROMPT = """
            请作为一个公正的评估者，评估以下 RAG 系统的回答质量。

            【用户问题】
            %s

            【标准/参考答案】
            %s

            【RAG 系统回答】
            %s

            【评分标准】
            请从以下 4 个维度打分，每项 0-1 分（保留 2 位小数）：

            1. 事实准确性（fact_accuracy）：回答中的事实是否与参考答案一致，有没有编造
            2. 完整性（completeness）：回答是否覆盖了参考答案的所有要点
            3. 相关性（relevance）：回答是否与问题相关，有没有答非所问
            4. 幻觉检测（has_hallucination）：回答中是否存在参考答案中没有的编造信息（true/false）

            请输出 JSON 格式，例如：
            {
              "fact_accuracy": 0.85,
              "completeness": 0.7,
              "relevance": 0.9,
              "has_hallucination": false,
              "reason": "回答基本正确，但缺少了第3点..."
            }

            只输出 JSON，不要其他内容。
            """;

    @Override
    public Long addTestQuestion(RagTestQuestionVO questionVO) {
        long id = questionIdSeq++;
        questionVO.setId(id);
        questionVO.setCreateTime(LocalDateTime.now());
        testQuestionStore.put(id, questionVO);
        log.info("添加测试题：id={}, question={}", id, questionVO.getQuestion());
        return id;
    }

    @Override
    public PageResult<RagTestQuestionVO> getTestQuestionPage(Long kbId, int pageNum, int pageSize) {
        List<RagTestQuestionVO> all = new ArrayList<>(testQuestionStore.values());
        if (kbId != null) {
            all.removeIf(q -> !kbId.equals(q.getKbId()));
        }
        all.sort((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()));

        int total = all.size();
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, total);
        List<RagTestQuestionVO> pageData = from >= total ? Collections.emptyList() : all.subList(from, to);

        return PageResult.of(pageData, (long) total, pageNum, pageSize);
    }

    @Override
    public void deleteTestQuestion(Long id) {
        testQuestionStore.remove(id);
        log.info("删除测试题：id={}", id);
    }

    @Override
    public RagEvaluationResultVO evaluateQuestion(Long testQuestionId) {
        RagTestQuestionVO question = testQuestionStore.get(testQuestionId);
        if (question == null) {
            throw new RuntimeException("测试题不存在");
        }

        long startTime = System.currentTimeMillis();

        // 1. 调用 QA 接口获取回答
        QaRequestDTO dto = new QaRequestDTO();
        dto.setKbId(question.getKbId());
        dto.setQuestion(question.getQuestion());
        dto.setTopK(5);
        dto.setScoreThreshold(0.5);

        QaAnswerVO answer = qaService.ask(dto, 1L);

        // 2. 计算检索指标
        RagEvaluationResultVO.SingleEvalResult detail = calcRetrievalMetrics(question, answer);
        detail.setQuestionId(question.getId());
        detail.setQuestion(question.getQuestion());
        detail.setAnswer(answer.getAnswer());
        detail.setStandardAnswer(question.getStandardAnswer());
        detail.setLatencyMs(answer.getLatencyMs());
        detail.setTokens(answer.getPromptTokens() + answer.getCompletionTokens());

        // 3. LLM 评估回答质量
        evaluateAnswerQuality(question, answer, detail);

        // 4. 组装结果
        RagEvaluationResultVO result = new RagEvaluationResultVO();
        result.setId(evalIdSeq++);
        result.setKbId(question.getKbId());
        result.setEvalName("单题评估-" + question.getQuestion().substring(0, Math.min(20, question.getQuestion().length())));
        result.setTotalQuestions(1);
        result.setRecallRate(detail.getRecall());
        result.setPrecisionRate(detail.getPrecision());
        result.setFactAccuracy(detail.getFactScore());
        result.setCompleteness(detail.getCompletenessScore());
        result.setRelevance(detail.getRelevanceScore());
        result.setHallucinationRate(detail.getHasHallucination() ? 1.0 : 0.0);
        result.setAvgLatencyMs(detail.getLatencyMs());
        result.setAvgTokens(detail.getTokens());
        result.setDetails(Collections.singletonList(detail));
        result.setEvalTime(LocalDateTime.now());

        // 计算综合得分
        result.setOverallScore(calcOverallScore(result));

        evalResultStore.put(result.getId(), result);
        log.info("单题评估完成：id={}, score={}, cost={}ms",
                result.getId(), result.getOverallScore(), System.currentTimeMillis() - startTime);
        return result;
    }

    @Override
    public RagEvaluationResultVO evaluateBatch(Long kbId, int limit) {
        List<RagTestQuestionVO> questions = new ArrayList<>(testQuestionStore.values());
        if (kbId != null) {
            questions.removeIf(q -> !kbId.equals(q.getKbId()));
        }
        if (limit > 0 && questions.size() > limit) {
            questions = questions.subList(0, limit);
        }

        log.info("开始批量评估：kbId={}, 题数={}", kbId, questions.size());

        List<RagEvaluationResultVO.SingleEvalResult> details = new ArrayList<>();
        double totalRecall = 0, totalPrecision = 0, totalFact = 0, totalCompleteness = 0, totalRelevance = 0;
        int hallucinationCount = 0;
        long totalLatency = 0;
        int totalTokens = 0;
        int successCount = 0;

        for (RagTestQuestionVO q : questions) {
            try {
                QaRequestDTO dto = new QaRequestDTO();
                dto.setKbId(q.getKbId());
                dto.setQuestion(q.getQuestion());
                dto.setTopK(5);
                dto.setScoreThreshold(0.5);

                QaAnswerVO answer = qaService.ask(dto, 1L);

                RagEvaluationResultVO.SingleEvalResult detail = calcRetrievalMetrics(q, answer);
                detail.setQuestionId(q.getId());
                detail.setQuestion(q.getQuestion());
                detail.setAnswer(answer.getAnswer());
                detail.setStandardAnswer(q.getStandardAnswer());
                detail.setLatencyMs(answer.getLatencyMs());
                detail.setTokens(answer.getPromptTokens() + answer.getCompletionTokens());

                evaluateAnswerQuality(q, answer, detail);

                details.add(detail);

                if (detail.getRecall() != null) totalRecall += detail.getRecall();
                if (detail.getPrecision() != null) totalPrecision += detail.getPrecision();
                if (detail.getFactScore() != null) totalFact += detail.getFactScore();
                if (detail.getCompletenessScore() != null) totalCompleteness += detail.getCompletenessScore();
                if (detail.getRelevanceScore() != null) totalRelevance += detail.getRelevanceScore();
                if (Boolean.TRUE.equals(detail.getHasHallucination())) hallucinationCount++;
                totalLatency += answer.getLatencyMs();
                totalTokens += answer.getPromptTokens() + answer.getCompletionTokens();
                successCount++;

            } catch (Exception e) {
                log.error("评估题目失败：question={}, error={}", q.getQuestion(), e.getMessage());
                RagEvaluationResultVO.SingleEvalResult err = new RagEvaluationResultVO.SingleEvalResult();
                err.setQuestionId(q.getId());
                err.setQuestion(q.getQuestion());
                err.setErrorMsg(e.getMessage());
                details.add(err);
            }
        }

        // 计算平均值
        RagEvaluationResultVO result = new RagEvaluationResultVO();
        result.setId(evalIdSeq++);
        result.setKbId(kbId);
        result.setEvalName("批量评估-" + LocalDateTime.now().toString().substring(0, 16));
        result.setTotalQuestions(successCount);
        result.setDetails(details);

        if (successCount > 0) {
            result.setRecallRate(round2(totalRecall / successCount));
            result.setPrecisionRate(round2(totalPrecision / successCount));
            result.setFactAccuracy(round2(totalFact / successCount));
            result.setCompleteness(round2(totalCompleteness / successCount));
            result.setRelevance(round2(totalRelevance / successCount));
            result.setHallucinationRate(round2((double) hallucinationCount / successCount));
            result.setAvgLatencyMs(totalLatency / successCount);
            result.setAvgTokens(totalTokens / successCount);
        }

        result.setOverallScore(calcOverallScore(result));
        result.setEvalTime(LocalDateTime.now());

        evalResultStore.put(result.getId(), result);
        log.info("批量评估完成：总题数={}, 成功={}, 综合得分={}",
                questions.size(), successCount, result.getOverallScore());
        return result;
    }

    @Override
    public PageResult<RagEvaluationResultVO> getEvaluationHistory(Long kbId, int pageNum, int pageSize) {
        List<RagEvaluationResultVO> all = new ArrayList<>(evalResultStore.values());
        if (kbId != null) {
            all.removeIf(r -> !kbId.equals(r.getKbId()));
        }
        all.sort((a, b) -> b.getEvalTime().compareTo(a.getEvalTime()));

        int total = all.size();
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, total);
        List<RagEvaluationResultVO> pageData = from >= total ? Collections.emptyList() : all.subList(from, to);

        return PageResult.of(pageData, (long) total, pageNum, pageSize);
    }

    // ==================== 内部方法 ====================

    /**
     * 计算检索指标：召回率、精准率、首个相关文档排名
     */
    private RagEvaluationResultVO.SingleEvalResult calcRetrievalMetrics(
            RagTestQuestionVO question, QaAnswerVO answer) {

        RagEvaluationResultVO.SingleEvalResult detail = new RagEvaluationResultVO.SingleEvalResult();

        List<Long> expectedIds = question.getExpectedDocIds();
        if (expectedIds == null || expectedIds.isEmpty()) {
            return detail; // 没有标注标准答案，无法计算
        }

        List<SourceDocVO> sources = answer.getSourceDocs();
        if (sources == null || sources.isEmpty()) {
            detail.setRecall(0.0);
            detail.setPrecision(0.0);
            detail.setFirstRelevantRank(-1);
            return detail;
        }

        // 计算命中的文档
        Set<Long> expectedSet = new HashSet<>(expectedIds);
        int hitCount = 0;
        int firstHitRank = -1;

        for (int i = 0; i < sources.size(); i++) {
            Long docId = sources.get(i).getDocId();
            if (expectedSet.contains(docId)) {
                hitCount++;
                if (firstHitRank == -1) {
                    firstHitRank = i + 1;
                }
            }
        }

        // 召回率 = 命中的相关文档数 / 总相关文档数
        double recall = (double) hitCount / expectedIds.size();
        // 精准率 = 命中的相关文档数 / 检索出的文档总数
        double precision = (double) hitCount / sources.size();

        detail.setRecall(round2(recall));
        detail.setPrecision(round2(precision));
        detail.setFirstRelevantRank(firstHitRank);

        return detail;
    }

    /**
     * LLM 评估回答质量
     */
    private void evaluateAnswerQuality(RagTestQuestionVO question, QaAnswerVO answer,
                                       RagEvaluationResultVO.SingleEvalResult detail) {
        try {
            String prompt = String.format(EVALUATION_PROMPT,
                    question.getQuestion(),
                    question.getStandardAnswer(),
                    answer.getAnswer());

            ChatRequest request = ChatRequest.builder()
                    .messages(List.of(
                            ChatRequest.ChatMessage.builder().role("user").content(prompt).build()
                    ))
                    .temperature(0.1)
                    .maxTokens(500)
                    .build();

            ChatResponse response = llmProviderFactory.getDefaultChatService().chat(request);
            String content = response.getContent().trim();

            // 解析 JSON
            try {
                int jsonStart = content.indexOf("{");
                int jsonEnd = content.lastIndexOf("}");
                if (jsonStart >= 0 && jsonEnd > jsonStart) {
                    content = content.substring(jsonStart, jsonEnd + 1);
                }

                com.alibaba.fastjson2.JSONObject obj = com.alibaba.fastjson2.JSONObject.parseObject(content);
                detail.setFactScore(obj.getDoubleValue("fact_accuracy"));
                detail.setCompletenessScore(obj.getDoubleValue("completeness"));
                detail.setRelevanceScore(obj.getDoubleValue("relevance"));
                detail.setHasHallucination(obj.getBooleanValue("has_hallucination"));
            } catch (Exception e) {
                log.warn("解析评估结果失败：{}, content={}", e.getMessage(), content);
            }
        } catch (Exception e) {
            log.warn("LLM 评估失败：{}", e.getMessage());
        }
    }

    /**
     * 计算综合得分（百分制）
     * 权重：事实准确性 30% + 完整性 20% + 相关性 20% + 召回率 15% + 精准率 10% - 幻觉率*5%
     */
    private double calcOverallScore(RagEvaluationResultVO result) {
        double score = 0;
        double weight = 0;

        if (result.getFactAccuracy() != null) {
            score += result.getFactAccuracy() * 30;
            weight += 30;
        }
        if (result.getCompleteness() != null) {
            score += result.getCompleteness() * 20;
            weight += 20;
        }
        if (result.getRelevance() != null) {
            score += result.getRelevance() * 20;
            weight += 20;
        }
        if (result.getRecallRate() != null) {
            score += result.getRecallRate() * 15;
            weight += 15;
        }
        if (result.getPrecisionRate() != null) {
            score += result.getPrecisionRate() * 10;
            weight += 10;
        }
        // 幻觉率惩罚
        if (result.getHallucinationRate() != null) {
            score -= result.getHallucinationRate() * 20;
        }

        if (weight > 0) {
            return round2(score / weight * 100);
        }
        return 0.0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
