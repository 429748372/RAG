package com.enterprise.rag.service.impl;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.common.utils.IdGenerator;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.entity.Document;
import com.enterprise.rag.domain.entity.DocumentChunk;
import com.enterprise.rag.domain.entity.KnowledgeBase;
import com.enterprise.rag.domain.entity.QaRecord;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import com.enterprise.rag.domain.vo.SourceDocVO;
import com.enterprise.rag.llm.LlmProviderFactory;
import com.enterprise.rag.llm.chat.ChatRequest;
import com.enterprise.rag.llm.chat.ChatResponse;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import com.enterprise.rag.mapper.DocumentChunkMapper;
import com.enterprise.rag.mapper.DocumentMapper;
import com.enterprise.rag.mapper.KnowledgeBaseMapper;
import com.enterprise.rag.mapper.QaRecordMapper;
import com.enterprise.rag.service.QaService;
import com.enterprise.rag.vector.VectorStoreFactory;
import com.enterprise.rag.vector.model.SearchResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 问答服务实现（增强版）
 * 包含：查询重写、多轮对话摘要、引用标注、追问澄清、空检索兜底
 */
@Slf4j
@Service
public class QaServiceImpl implements QaService {

    @Value("${rag.llm.default-provider:openai}")
    private String defaultProvider;

    @Resource
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Resource
    private DocumentMapper documentMapper;

    @Resource
    private DocumentChunkMapper documentChunkMapper;

    @Resource
    private QaRecordMapper qaRecordMapper;

    @Resource
    private LlmProviderFactory llmProviderFactory;

    @Resource
    private VectorStoreFactory vectorStoreFactory;

    // ==================== 系统提示词模板 ====================

    /**
     * 专业版系统提示词 - 企业知识库问答助手
     * 参考 RAG Prompt Engineering Skill 最佳实践
     */
    private static final String SYSTEM_PROMPT = """
            你是「企业智能知识库」助手，基于内部知识库为用户提供专业、准确的问答服务。

            ## 角色设定
            - 你是公司内部知识库的专业查询助手
            - 你的回答必须严格基于知识库内容，保证准确性
            - 回答风格：专业、严谨、客观、条理清晰

            ## 回答规范

            ### 必须遵守 ✅
            1. 只回答知识库中有明确依据的问题，绝不编造
            2. 每个关键事实后面必须标注来源编号，如"根据规定[1]"
            3. 答案结构清晰，使用 Markdown 格式
            4. 专业术语使用准确，与文档保持一致
            5. 涉及数字、日期、人名时必须与原文完全一致
            6. 先给出 1-2 句核心结论，再分点详细说明

            ### 严格禁止 ❌
            1. 严禁编造知识库中没有的信息
            2. 严禁用自己的知识补充或推断
            3. 严禁给出不确定的建议或猜测
            4. 严禁泄露知识库以外的任何信息

            ### 特殊情况处理
            - 资料不足时：明确告知"知识库中暂无相关信息"，并给出建议
            - 多份资料不一致时：指出差异，并列展示不同说法
            - 问题不明确时：主动提出 1-2 个澄清问题

            ### 输出格式
            回答结构：
            1. 核心结论（1-2 句话）
            2. 详细说明（分点，每点标注来源）
            3. 参考来源（末尾列出所有引用的文档）

            示例：
            > 根据知识库，年假的计算方式如下：
            >
            > 1. 工作满 1 年不满 10 年的，年假 5 天[1]
            > 2. 工作满 10 年不满 20 年的，年假 10 天[1]
            > 3. 工作满 20 年的，年假 15 天[2]
            >
            > 参考来源：
            > [1] 《员工考勤管理制度》第三章第5条
            > [2] 《人力资源手册》第2.3节
            """;

    /**
     * 查询重写 Prompt - 将用户问题重写为适合向量检索的关键词
     */
    private static final String QUERY_REWRITE_PROMPT = """
            请将用户的问题重写为适合向量检索的关键词查询。

            要求：
            1. 提取核心关键词和实体
            2. 补充同义词、缩写、专业术语
            3. 输出 3 个不同角度的查询，用换行分隔
            4. 每个查询不超过 30 个字
            5. 只输出查询内容，不要其他解释

            用户问题：%s

            重写后的查询：
            """;

    /**
     * 对话历史摘要 Prompt
     */
    private static final String HISTORY_SUMMARY_PROMPT = """
            请将以下对话历史摘要为 3-5 个关键点，用于后续对话的上下文。

            要求：
            1. 保留用户的核心需求和意图
            2. 保留已经确认的重要信息
            3. 保留尚未解决的问题
            4. 忽略寒暄和重复内容
            5. 用简洁的中文描述，每点不超过 20 字

            对话历史：
            %s

            摘要：
            """;

    /**
     * 追问澄清 Prompt
     */
    private static final String CLARIFY_PROMPT = """
            用户的问题不够明确，请根据知识库主题，提出 2-3 个澄清性的问题，帮助用户缩小范围。

            要求：
            1. 问题要具体，有引导性
            2. 语气友好，不要像审问
            3. 不超过 3 个问题
            4. 用中文输出，每个问题一行

            用户原始问题：%s
            知识库主题：%s

            澄清问题：
            """;

    /**
     * 重排序（Rerank）Prompt
     * 对检索结果进行相关性打分排序
     */
    private static final String RERANK_PROMPT = """
            请判断以下文档片段与用户问题的相关性，按相关性从高到低排序。

            评分标准：
            - 5分：直接回答了问题，包含完整答案
            - 4分：包含部分答案，需要结合其他信息
            - 3分：主题相关，但不直接回答问题
            - 2分：只有关键词匹配，内容不相关
            - 1分：完全不相关

            用户问题：%s

            文档列表：
            %s

            请输出 JSON 格式，包含 doc_id 和 score，例如：
            [{"doc_id":"1","score":5},{"doc_id":"2","score":3}]
            只输出 JSON，不要其他内容。
            """;

    /**
     * HyDE 假设性文档生成 Prompt
     * 生成假设性答案用于向量检索，比问题更接近文档分布
     * 参考 RAG Skill 第二章：HyDE 假设性问题生成
     */
    private static final String HYDE_PROMPT = """
            请根据问题，生成一段假设性的参考答案，用于文档检索。

            要求：
            1. 回答长度 100-200 字
            2. 包含可能出现的专业术语
            3. 内容要合理，符合常识
            4. 不需要完全准确，只是用于检索匹配
            5. 用中文输出

            问题：%s

            假设性答案：
            """;

    /**
     * 空检索/资料不足时的标准回答
     */
    private static final String NO_INFO_ANSWER = """
            抱歉，我暂时无法回答这个问题。

            可能的原因：
            1. 知识库中暂无相关内容
            2. 问题的表述方式与资料不同，您可以尝试换一种问法
            3. 问题涉及的内容不在知识库范围内

            建议：
            - 检查关键词是否正确
            - 尝试使用更通用的词汇
            - 联系管理员补充相关资料

            您还有其他问题吗？
            """;

    // ==================== 核心问答方法 ====================

    @Override
    public QaAnswerVO ask(QaRequestDTO dto, Long userId) {
        long startTime = System.currentTimeMillis();

        log.info("问答请求：kbId={}, question={}", dto.getKbId(), dto.getQuestion());
        KnowledgeBase kb = knowledgeBaseMapper.selectById(dto.getKbId());
        if (kb == null) {
            log.warn("知识库不存在：kbId={}", dto.getKbId());
            throw new BusinessException(1001, "知识库不存在");
        }

        // 1. 多轮对话：获取历史摘要
        String historySummary = "";
        if (dto.getSessionId() != null && !dto.getSessionId().isEmpty()) {
            historySummary = buildHistorySummary(dto.getSessionId(), userId);
            log.debug("对话历史摘要：{}", historySummary);
        }

        // 2. 查询重写（Query Rewriting）+ HyDE 假设性答案
        List<String> queries = rewriteQuery(dto.getQuestion());
        queries.add(0, dto.getQuestion()); // 原始问题放在第一个

        // HyDE：生成假设性答案，用答案做检索（比问题更接近文档分布）
        String hydeAnswer = generateHydeAnswer(dto.getQuestion());
        if (hydeAnswer != null && !hydeAnswer.isEmpty()) {
            queries.add(hydeAnswer);
            log.debug("HyDE 假设性答案：{}", hydeAnswer);
        }

        // 3. 多路向量检索 + 结果合并去重
        List<SearchResult> allResults = new ArrayList<>();
        Set<String> seenChunks = new HashSet<>();
        int topK = dto.getTopK() != null ? dto.getTopK() : 5;
        double threshold = dto.getScoreThreshold() != null ? dto.getScoreThreshold() : 0.5;

        for (String query : queries) {
            EmbeddingResponse embeddingResp = llmProviderFactory.getEmbeddingService(kb.getEmbeddingProvider())
                    .embed(EmbeddingRequest.builder()
                            .model(kb.getEmbeddingModel())
                            .texts(List.of(query))
                            .build());
            float[] queryVector = embeddingResp.getEmbeddings().get(0);

            List<SearchResult> searchResults = vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                    .search(kb.getVectorIndexName(), queryVector, topK, threshold);

            // 去重：同一个 chunk 只保留第一次出现（分数最高的）
            for (SearchResult result : searchResults) {
                String key = result.getDocId() + "_" + result.getChunkIndex();
                if (!seenChunks.contains(key)) {
                    seenChunks.add(key);
                    allResults.add(result);
                }
            }
        }

        // 按分数从高到低排序，取 TopK（先取多一点，留给重排序用）
        allResults.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
        int rerankCount = Math.min(allResults.size(), Math.min(topK * 2, 10)); // 最多取 topK*2 个做重排
        if (allResults.size() > rerankCount) {
            allResults = allResults.subList(0, rerankCount);
        }

        // 4.5 LLM 重排序（Rerank）- 对候选结果进行精准排序
        if (allResults.size() > 2) { // 至少 3 个结果才值得重排
            try {
                allResults = rerankResults(dto.getQuestion(), allResults);
                log.debug("重排序完成，原始结果数：{}，重排序后：{}", rerankCount, allResults.size());
            } catch (Exception e) {
                log.warn("重排序失败，使用原始排序：{}", e.getMessage());
            }
        }

        // 最终取 TopK
        if (allResults.size() > topK) {
            allResults = allResults.subList(0, topK);
        }

        // 5. 空检索兜底：没有相关文档时，直接返回标准回答
        if (allResults.isEmpty()) {
            log.info("未检索到相关文档，返回标准回答");
            return buildNoInfoAnswer(dto.getQuestion(), kb, userId, startTime);
        }

        // 6. 构建引用文档和上下文（支持父子分块：子块检索，父块回答）
        List<SourceDocVO> sourceDocs = new ArrayList<>();
        StringBuilder contextBuilder = new StringBuilder();
        Set<Long> usedParentIds = new HashSet<>(); // 去重：同一个父块只使用一次

        for (int i = 0; i < allResults.size(); i++) {
            SearchResult result = allResults.get(i);
            Document doc = documentMapper.selectById(result.getDocId());

            // 父子分块处理：如果是子块，查找对应的父块内容用于回答
            String answerContent = result.getContent();
            boolean isParentChild = false;

            if (result.getParentChunkId() != null && result.getParentChunkId() > 0) {
                // 这是子块，查找父块
                if (usedParentIds.contains(result.getParentChunkId())) {
                    continue; // 同一个父块已经加过了，跳过
                }
                DocumentChunk parentChunk = documentChunkMapper.selectById(result.getParentChunkId());
                if (parentChunk != null) {
                    answerContent = parentChunk.getContent();
                    isParentChild = true;
                    usedParentIds.add(result.getParentChunkId());
                }
            }

            SourceDocVO vo = new SourceDocVO();
            vo.setDocId(result.getDocId());
            vo.setDocTitle(doc != null ? doc.getTitle() : "未知文档");
            vo.setChunkIndex(result.getChunkIndex());
            vo.setContent(answerContent);
            vo.setScore(result.getScore());
            sourceDocs.add(vo);

            contextBuilder.append("[资料").append(i + 1).append("] ")
                    .append("《").append(doc != null ? doc.getTitle() : "未知文档").append("》")
                    .append(isParentChild ? "（完整段落）" : "")
                    .append("\n")
                    .append(answerContent)
                    .append("\n\n");
        }

        // 6. 构建 Prompt 并调用 LLM
        String userPrompt = buildUserPrompt(dto.getQuestion(), contextBuilder.toString(), historySummary);

        ChatRequest chatRequest = ChatRequest.builder()
                .messages(List.of(
                        ChatRequest.ChatMessage.builder().role("system").content(SYSTEM_PROMPT).build(),
                        ChatRequest.ChatMessage.builder().role("user").content(userPrompt).build()
                ))
                .build();

        ChatResponse chatResp = llmProviderFactory.getDefaultChatService().chat(chatRequest);

        // 7. 保存问答记录
        QaRecord record = new QaRecord();
        record.setId(IdGenerator.nextId());
        record.setKbId(dto.getKbId());
        record.setUserId(userId);
        record.setQuestion(dto.getQuestion());
        record.setAnswer(chatResp.getContent());
        record.setModel(chatResp.getModel());
        record.setPromptTokens(chatResp.getPromptTokens());
        record.setCompletionTokens(chatResp.getCompletionTokens());
        record.setTotalTokens(chatResp.getTotalTokens());
        record.setSourceDocs(JSON.toJSONString(sourceDocs));
        record.setLatencyMs(System.currentTimeMillis() - startTime);
        record.setSessionId(dto.getSessionId());
        qaRecordMapper.insert(record);

        // 8. 返回结果
        QaAnswerVO vo = new QaAnswerVO();
        vo.setAnswer(chatResp.getContent());
        vo.setSourceDocs(sourceDocs);
        vo.setPromptTokens(chatResp.getPromptTokens());
        vo.setCompletionTokens(chatResp.getCompletionTokens());
        vo.setLatencyMs(System.currentTimeMillis() - startTime);

        log.info("QA completed: kbId={}, tokens={}, latency={}ms, sources={}",
                dto.getKbId(), chatResp.getTotalTokens(), vo.getLatencyMs(), sourceDocs.size());
        return vo;
    }

    // ==================== 增强功能方法 ====================

    /**
     * 查询重写：将用户问题重写为多个检索关键词
     */
    private List<String> rewriteQuery(String question) {
        try {
            String prompt = String.format(QUERY_REWRITE_PROMPT, question);
            ChatRequest request = ChatRequest.builder()
                    .messages(List.of(
                            ChatRequest.ChatMessage.builder().role("user").content(prompt).build()
                    ))
                    .temperature(0.1)
                    .maxTokens(200)
                    .build();

            ChatResponse response = llmProviderFactory.getDefaultChatService().chat(request);
            String content = response.getContent().trim();

            // 按行分割，过滤空行
            List<String> queries = Arrays.stream(content.split("\n"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .limit(3)
                    .collect(Collectors.toList());

            log.debug("查询重写结果：{}", queries);
            return queries;
        } catch (Exception e) {
            log.warn("查询重写失败，使用原始问题：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * HyDE：生成假设性答案用于向量检索
     * 参考 RAG Skill 第二章：HyDE 假设性文档嵌入
     * 原理：用答案做检索比用问题更接近文档分布，提升召回率
     */
    private String generateHydeAnswer(String question) {
        try {
            String prompt = String.format(HYDE_PROMPT, question);
            ChatRequest request = ChatRequest.builder()
                    .messages(List.of(
                            ChatRequest.ChatMessage.builder().role("user").content(prompt).build()
                    ))
                    .temperature(0.7) // HyDE 用较高温度，生成更多样化的假设
                    .maxTokens(300)
                    .build();

            ChatResponse response = llmProviderFactory.getDefaultChatService().chat(request);
            return response.getContent().trim();
        } catch (Exception e) {
            log.warn("HyDE 生成失败，跳过：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 构建对话历史摘要
     */
    private String buildHistorySummary(String sessionId, Long userId) {
        try {
            // 获取最近 10 条对话记录
            LambdaQueryWrapper<QaRecord> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(QaRecord::getSessionId, sessionId)
                    .eq(QaRecord::getDeleted, 0)
                    .orderByDesc(QaRecord::getCreateTime)
                    .last("LIMIT 10");
            if (userId != null) {
                wrapper.eq(QaRecord::getUserId, userId);
            }
            List<QaRecord> records = qaRecordMapper.selectList(wrapper);

            if (records.isEmpty()) {
                return "";
            }

            // 反转顺序（从旧到新）
            Collections.reverse(records);

            // 构建对话历史文本
            StringBuilder historyBuilder = new StringBuilder();
            for (QaRecord r : records) {
                historyBuilder.append("用户：").append(r.getQuestion()).append("\n");
                historyBuilder.append("助手：").append(r.getAnswer()).append("\n\n");
            }

            // 如果历史很短，直接返回
            if (historyBuilder.length() < 500) {
                return "对话历史：\n" + historyBuilder;
            }

            // 历史较长时，用 LLM 摘要
            String prompt = String.format(HISTORY_SUMMARY_PROMPT, historyBuilder);
            ChatRequest request = ChatRequest.builder()
                    .messages(List.of(
                            ChatRequest.ChatMessage.builder().role("user").content(prompt).build()
                    ))
                    .temperature(0.1)
                    .maxTokens(300)
                    .build();

            ChatResponse response = llmProviderFactory.getDefaultChatService().chat(request);
            return "对话历史摘要：\n" + response.getContent().trim();

        } catch (Exception e) {
            log.warn("构建对话历史摘要失败：{}", e.getMessage());
            return "";
        }
    }

    /**
     * 构建空检索的回答（直接返回，不调用 LLM）
     */
    private QaAnswerVO buildNoInfoAnswer(String question, KnowledgeBase kb, Long userId, long startTime) {
        QaRecord record = new QaRecord();
        record.setId(IdGenerator.nextId());
        record.setKbId(kb.getId());
        record.setUserId(userId);
        record.setQuestion(question);
        record.setAnswer(NO_INFO_ANSWER);
        record.setModel("system-fallback");
        record.setPromptTokens(0);
        record.setCompletionTokens(NO_INFO_ANSWER.length());
        record.setTotalTokens(NO_INFO_ANSWER.length());
        record.setSourceDocs("[]");
        record.setLatencyMs(System.currentTimeMillis() - startTime);
        record.setSessionId(null);
        qaRecordMapper.insert(record);

        QaAnswerVO vo = new QaAnswerVO();
        vo.setAnswer(NO_INFO_ANSWER);
        vo.setSourceDocs(new ArrayList<>());
        vo.setPromptTokens(0);
        vo.setCompletionTokens(NO_INFO_ANSWER.length());
        vo.setLatencyMs(System.currentTimeMillis() - startTime);
        return vo;
    }

    /**
     * 构建用户 Prompt（包含对话历史 + 参考资料 + 问题）
     */
    private String buildUserPrompt(String question, String context, String historySummary) {
        StringBuilder sb = new StringBuilder();

        // 1. 对话历史摘要（多轮对话上下文）
        if (historySummary != null && !historySummary.isEmpty()) {
            sb.append("【对话历史】\n");
            sb.append(historySummary);
            sb.append("\n\n");
        }

        // 2. 参考资料
        sb.append("【参考资料】\n");
        sb.append(context);
        sb.append("\n");

        // 3. 用户问题
        sb.append("【用户问题】\n");
        sb.append(question);
        sb.append("\n\n");
        sb.append("请根据以上参考资料回答用户问题。如果资料不足以回答，请明确说明。");

        return sb.toString();
    }

    /**
     * LLM 重排序（Rerank）
     * 对向量检索的候选结果进行精准的相关性打分排序
     * 参考 RAG Skill 第二章：重排序阶段 Prompt
     */
    private List<SearchResult> rerankResults(String question, List<SearchResult> candidates) {
        if (candidates == null || candidates.size() <= 2) {
            return candidates;
        }

        // 构建文档列表文本
        StringBuilder docsBuilder = new StringBuilder();
        for (int i = 0; i < candidates.size(); i++) {
            SearchResult r = candidates.get(i);
            String contentPreview = r.getContent();
            if (contentPreview.length() > 200) {
                contentPreview = contentPreview.substring(0, 200) + "...";
            }
            docsBuilder.append("文档").append(i + 1).append("（ID: ").append(i).append("）：\n");
            docsBuilder.append(contentPreview).append("\n\n");
        }

        String prompt = String.format(RERANK_PROMPT, question, docsBuilder.toString());

        ChatRequest request = ChatRequest.builder()
                .messages(List.of(
                        ChatRequest.ChatMessage.builder().role("user").content(prompt).build()
                ))
                .temperature(0.1)
                .maxTokens(500)
                .build();

        ChatResponse response = llmProviderFactory.getDefaultChatService().chat(request);
        String content = response.getContent().trim();

        // 解析 JSON 结果
        try {
            // 尝试提取 JSON 数组（处理模型可能输出额外文字的情况）
            int jsonStart = content.indexOf("[");
            int jsonEnd = content.lastIndexOf("]");
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                content = content.substring(jsonStart, jsonEnd + 1);
            }

            com.alibaba.fastjson2.JSONArray arr = com.alibaba.fastjson2.JSONArray.parseArray(content);
            // 按分数排序，并过滤掉低分（小于 3 分的认为不相关）
            List<SearchResult> ranked = new ArrayList<>();
            for (int i = 0; i < arr.size(); i++) {
                com.alibaba.fastjson2.JSONObject obj = arr.getJSONObject(i);
                int docIdx = obj.getIntValue("doc_id");
                int score = obj.getIntValue("score");
                if (docIdx >= 0 && docIdx < candidates.size() && score >= 3) {
                    SearchResult r = candidates.get(docIdx);
                    r.setScore(score / 5.0); // 归一化到 0-1 范围
                    ranked.add(r);
                }
            }

            // 按分数从高到低排序
            ranked.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));

            // 如果重排序后结果太少，回退到原始结果
            if (ranked.isEmpty()) {
                return candidates;
            }

            return ranked;
        } catch (Exception e) {
            log.warn("解析重排序结果失败：{}, 原始内容：{}", e.getMessage(), content);
            return candidates;
        }
    }

    // ==================== 流式问答 ====================

    @Override
    public void askStream(QaRequestDTO dto, Long userId,
                          Consumer<String> onToken,
                          Consumer<QaAnswerVO> onComplete,
                          Consumer<Throwable> onError) {
        long startTime = System.currentTimeMillis();
        StringBuilder fullAnswer = new StringBuilder();

        try {
            log.info("流式问答请求：kbId={}, question={}", dto.getKbId(), dto.getQuestion());
            KnowledgeBase kb = knowledgeBaseMapper.selectById(dto.getKbId());
            if (kb == null) {
                throw new BusinessException(1001, "知识库不存在");
            }

            // 1. 对话历史摘要
            String historySummary = "";
            if (dto.getSessionId() != null && !dto.getSessionId().isEmpty()) {
                historySummary = buildHistorySummary(dto.getSessionId(), userId);
            }

            // 2. 查询重写 + HyDE
            List<String> queries = rewriteQuery(dto.getQuestion());
            queries.add(0, dto.getQuestion());
            String hydeAnswer = generateHydeAnswer(dto.getQuestion());
            if (hydeAnswer != null && !hydeAnswer.isEmpty()) {
                queries.add(hydeAnswer);
            }

            // 3. 多路检索 + 去重 + 重排序
            List<SearchResult> allResults = new ArrayList<>();
            Set<String> seenChunks = new HashSet<>();
            int topK = dto.getTopK() != null ? dto.getTopK() : 5;
            double threshold = dto.getScoreThreshold() != null ? dto.getScoreThreshold() : 0.5;

            for (String query : queries) {
                EmbeddingResponse embeddingResp = llmProviderFactory.getEmbeddingService(kb.getEmbeddingProvider())
                        .embed(EmbeddingRequest.builder()
                                .model(kb.getEmbeddingModel())
                                .texts(List.of(query))
                                .build());
                float[] queryVector = embeddingResp.getEmbeddings().get(0);
                List<SearchResult> searchResults = vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                        .search(kb.getVectorIndexName(), queryVector, topK, threshold);
                for (SearchResult result : searchResults) {
                    String key = result.getDocId() + "_" + result.getChunkIndex();
                    if (!seenChunks.contains(key)) {
                        seenChunks.add(key);
                        allResults.add(result);
                    }
                }
            }

            allResults.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
            int rerankCount = Math.min(allResults.size(), Math.min(topK * 2, 10));
            if (allResults.size() > rerankCount) {
                allResults = allResults.subList(0, rerankCount);
            }
            if (allResults.size() > 2) {
                try {
                    allResults = rerankResults(dto.getQuestion(), allResults);
                } catch (Exception e) {
                    log.warn("重排序失败：{}", e.getMessage());
                }
            }
            if (allResults.size() > topK) {
                allResults = allResults.subList(0, topK);
            }

            // 空检索兜底
            if (allResults.isEmpty()) {
                QaAnswerVO noInfo = buildNoInfoAnswer(dto.getQuestion(), kb, userId, startTime);
                onToken.accept(noInfo.getAnswer());
                onComplete.accept(noInfo);
                return;
            }

            // 4. 构建上下文（支持父子分块）
            List<SourceDocVO> sourceDocs = new ArrayList<>();
            StringBuilder contextBuilder = new StringBuilder();
            Set<Long> usedParentIds = new HashSet<>();

            for (int i = 0; i < allResults.size(); i++) {
                SearchResult result = allResults.get(i);
                Document doc = documentMapper.selectById(result.getDocId());

                String answerContent = result.getContent();
                boolean isParentChild = false;
                if (result.getParentChunkId() != null && result.getParentChunkId() > 0) {
                    if (usedParentIds.contains(result.getParentChunkId())) continue;
                    DocumentChunk parentChunk = documentChunkMapper.selectById(result.getParentChunkId());
                    if (parentChunk != null) {
                        answerContent = parentChunk.getContent();
                        isParentChild = true;
                        usedParentIds.add(result.getParentChunkId());
                    }
                }

                SourceDocVO vo = new SourceDocVO();
                vo.setDocId(result.getDocId());
                vo.setDocTitle(doc != null ? doc.getTitle() : "未知文档");
                vo.setChunkIndex(result.getChunkIndex());
                vo.setContent(answerContent);
                vo.setScore(result.getScore());
                sourceDocs.add(vo);

                contextBuilder.append("[资料").append(i + 1).append("] ")
                        .append("《").append(doc != null ? doc.getTitle() : "未知文档").append("》")
                        .append(isParentChild ? "（完整段落）" : "")
                        .append("\n")
                        .append(answerContent)
                        .append("\n\n");
            }

            // 5. 流式调用 LLM
            String userPrompt = buildUserPrompt(dto.getQuestion(), contextBuilder.toString(), historySummary);

            ChatRequest chatRequest = ChatRequest.builder()
                    .messages(List.of(
                            ChatRequest.ChatMessage.builder().role("system").content(SYSTEM_PROMPT).build(),
                            ChatRequest.ChatMessage.builder().role("user").content(userPrompt).build()
                    ))
                    .stream(true)
                    .build();

            final int[] promptTokens = {0};
            final int[] completionTokens = {0};
            final String[] modelName = {""};

            llmProviderFactory.getDefaultChatService().chatStream(chatRequest,
                    new com.enterprise.rag.llm.chat.ChatService.StreamCallback() {
                        @Override
                        public void onDelta(String delta) {
                            fullAnswer.append(delta);
                            onToken.accept(delta);
                        }

                        @Override
                        public void onComplete(ChatResponse response) {
                            // 保存记录
                            QaRecord record = new QaRecord();
                            record.setId(IdGenerator.nextId());
                            record.setKbId(dto.getKbId());
                            record.setUserId(userId);
                            record.setQuestion(dto.getQuestion());
                            record.setAnswer(fullAnswer.toString());
                            record.setModel(response.getModel() != null ? response.getModel() : "");
                            record.setPromptTokens(response.getPromptTokens());
                            record.setCompletionTokens(response.getCompletionTokens());
                            record.setTotalTokens(response.getTotalTokens());
                            record.setSourceDocs(JSON.toJSONString(sourceDocs));
                            record.setLatencyMs(System.currentTimeMillis() - startTime);
                            record.setSessionId(dto.getSessionId());
                            qaRecordMapper.insert(record);

                            QaAnswerVO vo = new QaAnswerVO();
                            vo.setAnswer(fullAnswer.toString());
                            vo.setSourceDocs(sourceDocs);
                            vo.setPromptTokens(response.getPromptTokens());
                            vo.setCompletionTokens(response.getCompletionTokens());
                            vo.setLatencyMs(System.currentTimeMillis() - startTime);

                            log.info("流式问答完成：kbId={}, tokens={}, latency={}ms",
                                    dto.getKbId(), response.getTotalTokens(), vo.getLatencyMs());
                            onComplete.accept(vo);
                        }

                        @Override
                        public void onError(Throwable e) {
                            log.error("流式问答失败：{}", e.getMessage(), e);
                            onError.accept(e);
                        }
                    });

        } catch (Exception e) {
            log.error("流式问答异常：{}", e.getMessage(), e);
            onError.accept(e);
        }
    }

    // ==================== 历史记录查询方法 ====================

    @Override
    public PageResult<QaRecord> getRecordPage(Long kbId, int pageNum, int pageSize, Long userId) {
        LambdaQueryWrapper<QaRecord> wrapper = new LambdaQueryWrapper<>();
        if (kbId != null) {
            wrapper.eq(QaRecord::getKbId, kbId);
        }
        if (userId != null) {
            wrapper.eq(QaRecord::getUserId, userId);
        }
        wrapper.orderByDesc(QaRecord::getCreateTime);
        Page<QaRecord> page = qaRecordMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<QaRecord> getSessionList(Long kbId, Long userId) {
        // 用子查询方式：取每个 session_id 最早的一条记录作为会话标题
        LambdaQueryWrapper<QaRecord> wrapper = new LambdaQueryWrapper<>();
        if (kbId != null) {
            wrapper.eq(QaRecord::getKbId, kbId);
        }
        if (userId != null) {
            wrapper.eq(QaRecord::getUserId, userId);
        }
        wrapper.isNotNull(QaRecord::getSessionId)
                .ne(QaRecord::getSessionId, "")
                .eq(QaRecord::getDeleted, 0)
                .orderByDesc(QaRecord::getCreateTime);
        List<QaRecord> all = qaRecordMapper.selectList(wrapper);
        // 按 sessionId 去重，保留每个会话的第一条（最新的排前面，取第一条当标题）
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<QaRecord> result = new ArrayList<>();
        for (QaRecord r : all) {
            if (r.getSessionId() != null && !seen.contains(r.getSessionId())) {
                seen.add(r.getSessionId());
                result.add(r);
            }
        }
        return result;
    }

    @Override
    public List<QaRecord> getSessionMessages(String sessionId, Long userId) {
        LambdaQueryWrapper<QaRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaRecord::getSessionId, sessionId)
                .eq(QaRecord::getDeleted, 0)
                .orderByAsc(QaRecord::getCreateTime);
        if (userId != null) {
            wrapper.eq(QaRecord::getUserId, userId);
        }
        return qaRecordMapper.selectList(wrapper);
    }

    @Override
    public void deleteSession(String sessionId, Long userId) {
        LambdaQueryWrapper<QaRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaRecord::getSessionId, sessionId);
        if (userId != null) {
            wrapper.eq(QaRecord::getUserId, userId);
        }
        // 用 delete 方法，MyBatis-Plus 自动做逻辑删除（deleted=1）
        qaRecordMapper.delete(wrapper);
    }
}
