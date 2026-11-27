package com.enterprise.rag.vector.store;

import cn.hutool.core.util.IdUtil;
import com.enterprise.rag.vector.VectorStore;
import com.enterprise.rag.vector.model.SearchResult;
import com.enterprise.rag.vector.model.VectorDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存向量存储（基于 HashMap，用于开发测试）
 * 开箱即用，无需外部依赖
 */
@Slf4j
@Component("memoryVectorStore")
public class MemoryVectorStore implements VectorStore {

    private final Map<String, List<VectorDocument>> collections = new ConcurrentHashMap<>();

    @Override
    public void createCollection(String collectionName, int dimension) {
        collections.computeIfAbsent(collectionName, k -> Collections.synchronizedList(new ArrayList<>()));
        log.info("Memory collection created: {}", collectionName);
    }

    @Override
    public void dropCollection(String collectionName) {
        collections.remove(collectionName);
        log.info("Memory collection dropped: {}", collectionName);
    }

    @Override
    public boolean hasCollection(String collectionName) {
        return collections.containsKey(collectionName);
    }

    @Override
    public void insert(String collectionName, List<VectorDocument> documents) {
        List<VectorDocument> list = collections.computeIfAbsent(collectionName, k -> Collections.synchronizedList(new ArrayList<>()));
        for (VectorDocument doc : documents) {
            if (doc.getId() == null) {
                doc.setId(IdUtil.fastSimpleUUID());
            }
        }
        list.addAll(documents);
        log.info("Inserted {} documents into collection {}", documents.size(), collectionName);
    }

    @Override
    public List<SearchResult> search(String collectionName, float[] queryVector, int topK, double scoreThreshold) {
        List<VectorDocument> list = collections.get(collectionName);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        List<SearchResult> results = new ArrayList<>();
        for (VectorDocument doc : list) {
            double similarity = cosineSimilarity(queryVector, doc.getVector());
            if (similarity >= scoreThreshold) {
                results.add(SearchResult.builder()
                        .id(doc.getId())
                        .kbId(doc.getKbId())
                        .docId(doc.getDocId())
                        .chunkIndex(doc.getChunkIndex())
                        .content(doc.getContent())
                        .metadata(doc.getMetadata())
                        .score(similarity)
                        .build());
            }
        }

        return results.stream()
                .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                .limit(topK)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteByDocId(String collectionName, Long docId) {
        List<VectorDocument> list = collections.get(collectionName);
        if (list != null) {
            list.removeIf(doc -> docId.equals(doc.getDocId()));
        }
    }

    @Override
    public void deleteByKbId(String collectionName, Long kbId) {
        List<VectorDocument> list = collections.get(collectionName);
        if (list != null) {
            list.removeIf(doc -> kbId.equals(doc.getKbId()));
        }
    }

    /**
     * 余弦相似度计算
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0.0;
        }
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
