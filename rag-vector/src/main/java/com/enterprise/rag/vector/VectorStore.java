package com.enterprise.rag.vector;

import com.enterprise.rag.vector.model.SearchResult;
import com.enterprise.rag.vector.model.VectorDocument;

import java.util.List;

/**
 * 向量存储接口
 */
public interface VectorStore {

    /**
     * 创建集合
     */
    void createCollection(String collectionName, int dimension);

    /**
     * 删除集合
     */
    void dropCollection(String collectionName);

    /**
     * 检查集合是否存在
     */
    boolean hasCollection(String collectionName);

    /**
     * 插入向量文档
     */
    void insert(String collectionName, List<VectorDocument> documents);

    /**
     * 相似性搜索
     */
    List<SearchResult> search(String collectionName, float[] queryVector, int topK, double scoreThreshold);

    /**
     * 删除文档
     */
    void deleteByDocId(String collectionName, Long docId);

    /**
     * 根据知识库删除所有
     */
    void deleteByKbId(String collectionName, Long kbId);
}
