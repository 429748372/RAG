package com.enterprise.rag.service.impl;

import com.enterprise.rag.domain.entity.Document;
import com.enterprise.rag.domain.entity.DocumentChunk;
import com.enterprise.rag.domain.entity.KnowledgeBase;
import com.enterprise.rag.llm.LlmProviderFactory;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import com.enterprise.rag.mapper.DocumentChunkMapper;
import com.enterprise.rag.mapper.DocumentMapper;
import com.enterprise.rag.mapper.KnowledgeBaseMapper;
import com.enterprise.rag.vector.VectorStoreFactory;
import com.enterprise.rag.vector.model.VectorDocument;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * 向量数据启动检查与恢复服务
 *
 * 功能：
 * 1. 应用启动时检查向量存储中各知识库的向量数据是否完整
 * 2. 如果向量数据缺失（比如换了向量存储方式），自动从数据库恢复
 * 3. 支持手动触发恢复
 * 4. 异步后台执行，不阻塞启动
 *
 * 恢复逻辑：
 * - 遍历所有已完成的文档
 * - 如果向量存储中没有对应的向量，重新向量化并写入
 * - 保证服务重启后自动恢复可用状态
 */
@Slf4j
@Component
@Order(1)
public class VectorRecoveryService implements CommandLineRunner {

    @Resource
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Resource
    private DocumentMapper documentMapper;

    @Resource
    private DocumentChunkMapper documentChunkMapper;

    @Resource
    private LlmProviderFactory llmProviderFactory;

    @Resource
    private VectorStoreFactory vectorStoreFactory;

    /**
     * 恢复状态：idle-空闲, recovering-恢复中
     */
    private volatile String status = "idle";

    /**
     * 恢复进度信息
     */
    private volatile String progress = "";

    @Override
    public void run(String... args) {
        // 异步执行，不阻塞启动
        triggerRecovery(false);
    }

    /**
     * 手动触发向量恢复
     * @param force 是否强制恢复（即使集合存在也重新生成）
     */
    public void triggerRecovery(boolean force) {
        if ("recovering".equals(status)) {
            throw new RuntimeException("向量恢复正在进行中，请稍候...");
        }
        new Thread(() -> doRecovery(force), "vector-recovery").start();
    }

    /**
     * 获取恢复状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 获取恢复进度
     */
    public String getProgress() {
        return progress;
    }

    private void doRecovery(boolean force) {
        if ("recovering".equals(status)) {
            return;
        }
        status = "recovering";
        try {
            log.info("========== {}向量数据恢复开始 ==========", force ? "强制" : "");

            // 1. 查询所有启用的知识库
            List<KnowledgeBase> kbList = knowledgeBaseMapper.selectList(
                    new LambdaQueryWrapper<KnowledgeBase>()
                            .eq(KnowledgeBase::getStatus, 1)
                            .eq(KnowledgeBase::getDeleted, 0)
            );

            if (kbList.isEmpty()) {
                progress = "暂无知识库";
                log.info("暂无知识库，跳过向量恢复");
                return;
            }

            log.info("发现 {} 个知识库，开始检查向量数据...", kbList.size());
            progress = "检查中：共 " + kbList.size() + " 个知识库";

            int totalRecovered = 0;
            for (int i = 0; i < kbList.size(); i++) {
                KnowledgeBase kb = kbList.get(i);
                try {
                    progress = String.format("恢复中 (%d/%d)：%s", i + 1, kbList.size(), kb.getName());
                    int recovered = recoverKnowledgeBaseVectors(kb, force);
                    totalRecovered += recovered;
                } catch (Exception e) {
                    log.error("恢复知识库向量失败：kbId={}, name={}, error={}",
                            kb.getId(), kb.getName(), e.getMessage(), e);
                }
            }

            progress = String.format("完成：共恢复 %d 条向量", totalRecovered);
            log.info("========== 向量数据恢复完成，共恢复 {} 条向量 ==========", totalRecovered);

        } catch (Exception e) {
            progress = "失败：" + e.getMessage();
            log.error("向量数据恢复异常：{}", e.getMessage(), e);
        } finally {
            status = "idle";
        }
    }

    /**
     * 恢复单个知识库的向量数据
     *
     * @param force 是否强制恢复（即使集合存在也重新生成）
     * @return 恢复的向量数量
     */
    private int recoverKnowledgeBaseVectors(KnowledgeBase kb, boolean force) {
        String indexName = kb.getVectorIndexName();
        if (indexName == null || indexName.isEmpty()) {
            log.warn("知识库 {} 没有配置向量索引名，跳过", kb.getName());
            return 0;
        }

        // 检查向量集合是否存在
        boolean hasCollection = vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                .hasCollection(indexName);

        // 查询该知识库已完成的文档
        List<Document> docs = documentMapper.selectList(
                new LambdaQueryWrapper<Document>()
                        .eq(Document::getKbId, kb.getId())
                        .eq(Document::getStatus, 4) // 4 = 完成
                        .eq(Document::getDeleted, 0)
        );

        if (docs.isEmpty()) {
            log.info("知识库 [{}] 暂无已完成的文档", kb.getName());
            return 0;
        }

        // 如果集合不存在，或者是强制模式，就恢复
        if (!hasCollection || force) {
            if (force && hasCollection) {
                // 强制模式：先删除旧集合再重建
                log.info("知识库 [{}] 强制重建向量集合...", kb.getName());
                vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                        .dropCollection(indexName);
            }
            log.info("知识库 [{}] 开始向量恢复（共 {} 个文档）...", kb.getName(), docs.size());
            return recoverAllDocuments(kb, docs);
        }

        // 集合存在且非强制，跳过
        log.info("知识库 [{}] 向量集合已存在（{} 个文档），跳过恢复", kb.getName(), docs.size());
        return 0;
    }

    /**
     * 恢复知识库下所有文档的向量
     */
    private int recoverAllDocuments(KnowledgeBase kb, List<Document> docs) {
        int totalVectors = 0;

        // 创建集合
        vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                .createCollection(kb.getVectorIndexName(), kb.getEmbeddingDimension());

        // 逐个文档处理
        for (Document doc : docs) {
            try {
                int count = recoverDocumentVectors(kb, doc);
                totalVectors += count;
            } catch (Exception e) {
                log.warn("恢复文档向量失败：docId={}, title={}, error={}",
                        doc.getId(), doc.getTitle(), e.getMessage());
            }
        }

        log.info("知识库 [{}] 向量恢复完成，共恢复 {} 条向量", kb.getName(), totalVectors);
        return totalVectors;
    }

    /**
     * 恢复单个文档的向量
     */
    private int recoverDocumentVectors(KnowledgeBase kb, Document doc) {
        // 查询该文档的所有 chunk
        List<DocumentChunk> chunks = documentChunkMapper.selectList(
                new LambdaQueryWrapper<DocumentChunk>()
                        .eq(DocumentChunk::getDocId, doc.getId())
                        .eq(DocumentChunk::getDeleted, 0)
                        .orderByAsc(DocumentChunk::getChunkIndex)
        );

        if (chunks.isEmpty()) {
            return 0;
        }

        // 只向量化子块（chunkType=0），父块不向量化
        List<String> texts = new ArrayList<>();
        List<DocumentChunk> childChunks = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            if (chunk.getChunkType() == null || chunk.getChunkType() == 0) { // 子块
                childChunks.add(chunk);
                texts.add(chunk.getContent());
            }
        }

        if (texts.isEmpty()) {
            return 0;
        }

        // 批量向量化（每批 50 条）
        List<VectorDocument> vectorDocs = new ArrayList<>();
        int batchSize = 50;

        for (int i = 0; i < texts.size(); i += batchSize) {
            int end = Math.min(i + batchSize, texts.size());
            List<String> batch = texts.subList(i, end);

            EmbeddingResponse embeddingResp = llmProviderFactory.getEmbeddingService(kb.getEmbeddingProvider())
                    .embed(EmbeddingRequest.builder()
                            .model(kb.getEmbeddingModel())
                            .texts(batch)
                            .build());

            List<float[]> vectors = embeddingResp.getEmbeddings();

            for (int j = 0; j < batch.size(); j++) {
                DocumentChunk chunk = childChunks.get(i + j);
                VectorDocument vdoc = VectorDocument.builder()
                        .id(chunk.getVectorId())
                        .kbId(kb.getId())
                        .docId(doc.getId())
                        .chunkIndex(chunk.getChunkIndex())
                        .vector(vectors.get(j))
                        .content(chunk.getContent())
                        .parentChunkId(chunk.getParentChunkId())
                        .build();
                vectorDocs.add(vdoc);
            }
        }

        // 写入向量存储
        vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                .insert(kb.getVectorIndexName(), vectorDocs);

        log.debug("恢复文档向量：docId={}, title={}, vectors={}",
                doc.getId(), doc.getTitle(), vectorDocs.size());

        return vectorDocs.size();
    }
}
