package com.enterprise.rag.vector.store;

import com.enterprise.rag.vector.VectorStore;
import com.enterprise.rag.vector.VectorStoreProperties;
import com.enterprise.rag.vector.model.SearchResult;
import com.enterprise.rag.vector.model.VectorDocument;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.grpc.MutationResult;
import io.milvus.grpc.SearchResults;
import io.milvus.param.ConnectParam;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.RpcStatus;
import io.milvus.param.collection.*;
import io.milvus.param.dml.*;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import java.util.*;

/**
 * Milvus 向量存储实现（完整版）
 * 支持：集合管理、向量插入、相似度搜索、删除、索引创建
 *
 * 集合 Schema：
 * - id: VARCHAR(128) 主键
 * - kb_id: Int64 知识库ID
 * - doc_id: Int64 文档ID
 * - chunk_index: Int32 块索引
 * - parent_chunk_id: Int64 父块ID
 * - content: VARCHAR(65535) 内容
 * - vector: FloatVector 向量
 */
@Slf4j
@Component("milvusVectorStore")
public class MilvusVectorStore implements VectorStore {

    @Resource
    private VectorStoreProperties properties;

    private MilvusServiceClient client;

    // 字段名常量
    private static final String FIELD_ID = "id";
    private static final String FIELD_KB_ID = "kb_id";
    private static final String FIELD_DOC_ID = "doc_id";
    private static final String FIELD_CHUNK_INDEX = "chunk_index";
    private static final String FIELD_PARENT_CHUNK_ID = "parent_chunk_id";
    private static final String FIELD_CONTENT = "content";
    private static final String FIELD_VECTOR = "vector";

    @PostConstruct
    public void init() {
        VectorStoreProperties.StoreConfig config = properties.getStores().get("milvus");
        if (config == null) {
            log.warn("Milvus config not found");
            return;
        }
        try {
            ConnectParam connectParam = ConnectParam.newBuilder()
                    .withHost(config.getHost())
                    .withPort(config.getPort())
                    .build();
            client = new MilvusServiceClient(connectParam);
            log.info("Milvus 连接成功：{}:{}", config.getHost(), config.getPort());
        } catch (Exception e) {
            log.error("Milvus 连接失败：{}", e.getMessage(), e);
        }
    }

    @PreDestroy
    public void destroy() {
        if (client != null) {
            client.close();
            log.info("Milvus 连接已关闭");
        }
    }

    // ==================== 集合管理 ====================

    @Override
    public void createCollection(String collectionName, int dimension) {
        try {
            if (hasCollection(collectionName)) {
                log.info("Milvus 集合已存在：{}", collectionName);
                return;
            }

            // 构建 Schema
            FieldType fieldId = FieldType.newBuilder()
                    .withName(FIELD_ID)
                    .withDataType(DataType.VarChar)
                    .withMaxLength(128)
                    .withPrimaryKey(true)
                    .withAutoID(false)
                    .build();

            FieldType fieldKbId = FieldType.newBuilder()
                    .withName(FIELD_KB_ID)
                    .withDataType(DataType.Int64)
                    .build();

            FieldType fieldDocId = FieldType.newBuilder()
                    .withName(FIELD_DOC_ID)
                    .withDataType(DataType.Int64)
                    .build();

            FieldType fieldChunkIdx = FieldType.newBuilder()
                    .withName(FIELD_CHUNK_INDEX)
                    .withDataType(DataType.Int32)
                    .build();

            FieldType fieldParentId = FieldType.newBuilder()
                    .withName(FIELD_PARENT_CHUNK_ID)
                    .withDataType(DataType.Int64)
                    .build();

            FieldType fieldContent = FieldType.newBuilder()
                    .withName(FIELD_CONTENT)
                    .withDataType(DataType.VarChar)
                    .withMaxLength(65535)
                    .build();

            FieldType fieldVector = FieldType.newBuilder()
                    .withName(FIELD_VECTOR)
                    .withDataType(DataType.FloatVector)
                    .withDimension(dimension)
                    .build();

            CreateCollectionParam param = CreateCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withDescription("Enterprise RAG Knowledge Base")
                    .addFieldType(fieldId)
                    .addFieldType(fieldKbId)
                    .addFieldType(fieldDocId)
                    .addFieldType(fieldChunkIdx)
                    .addFieldType(fieldParentId)
                    .addFieldType(fieldContent)
                    .addFieldType(fieldVector)
                    .build();

            R<RpcStatus> resp = client.createCollection(param);
            checkResponse(resp, "创建集合 " + collectionName);

            // 创建向量索引
            createIndex(collectionName, dimension);

            // 加载集合到内存
            client.loadCollection(LoadCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .build());

            log.info("Milvus 集合创建成功：{}，维度：{}", collectionName, dimension);

        } catch (Exception e) {
            log.error("Milvus 创建集合失败：{}", e.getMessage(), e);
            throw new RuntimeException("创建 Milvus 集合失败", e);
        }
    }

    private void createIndex(String collectionName, int dimension) {
        try {
            // 使用 IVF_FLAT 索引，兼容性好
            CreateIndexParam indexParam = CreateIndexParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withFieldName(FIELD_VECTOR)
                    .withIndexType(IndexType.IVF_FLAT)
                    .withMetricType(MetricType.COSINE)
                    .withExtraParam("{\"nlist\":1024}")
                    .build();

            client.createIndex(indexParam);
            log.info("Milvus 索引创建成功：IVF_FLAT + COSINE");
        } catch (Exception e) {
            log.warn("Milvus 创建索引失败：{}", e.getMessage());
        }
    }

    @Override
    public void dropCollection(String collectionName) {
        try {
            client.dropCollection(DropCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .build());
            log.info("Milvus 集合已删除：{}", collectionName);
        } catch (Exception e) {
            log.warn("Milvus 删除集合失败：{}", e.getMessage());
        }
    }

    @Override
    public boolean hasCollection(String collectionName) {
        try {
            R<Boolean> resp = client.hasCollection(HasCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .build());
            checkResponse(resp, "检查集合");
            return resp.getData();
        } catch (Exception e) {
            log.warn("Milvus 检查集合失败：{}", e.getMessage());
            return false;
        }
    }

    // ==================== 向量插入 ====================

    @Override
    public void insert(String collectionName, List<VectorDocument> documents) {
        if (documents == null || documents.isEmpty()) return;

        try {
            // 检查集合是否存在
            if (!hasCollection(collectionName)) {
                int dim = documents.get(0).getVector() != null ? documents.get(0).getVector().length : 768;
                createCollection(collectionName, dim);
            }

            // 构建各字段数据
            List<String> ids = new ArrayList<>();
            List<Long> kbIds = new ArrayList<>();
            List<Long> docIds = new ArrayList<>();
            List<Integer> chunkIndices = new ArrayList<>();
            List<Long> parentIds = new ArrayList<>();
            List<String> contents = new ArrayList<>();
            List<List<Float>> vectors = new ArrayList<>();

            for (VectorDocument doc : documents) {
                ids.add(doc.getId());
                kbIds.add(doc.getKbId() != null ? doc.getKbId() : 0L);
                docIds.add(doc.getDocId() != null ? doc.getDocId() : 0L);
                chunkIndices.add(doc.getChunkIndex() != null ? doc.getChunkIndex() : 0);
                parentIds.add(doc.getParentChunkId() != null ? doc.getParentChunkId() : 0L);
                contents.add(doc.getContent() != null ? doc.getContent() : "");

                // float[] → List<Float>
                float[] vec = doc.getVector();
                List<Float> vecList = new ArrayList<>();
                for (float v : vec) vecList.add(v);
                vectors.add(vecList);
            }

            List<InsertParam.Field> fields = new ArrayList<>();
            fields.add(new InsertParam.Field(FIELD_ID, ids));
            fields.add(new InsertParam.Field(FIELD_KB_ID, kbIds));
            fields.add(new InsertParam.Field(FIELD_DOC_ID, docIds));
            fields.add(new InsertParam.Field(FIELD_CHUNK_INDEX, chunkIndices));
            fields.add(new InsertParam.Field(FIELD_PARENT_CHUNK_ID, parentIds));
            fields.add(new InsertParam.Field(FIELD_CONTENT, contents));
            fields.add(new InsertParam.Field(FIELD_VECTOR, vectors));

            InsertParam param = InsertParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withFields(fields)
                    .build();

            R<MutationResult> resp = client.insert(param);
            checkResponse(resp, "插入向量");

            // 刷新让数据立即可查
            client.flush(FlushParam.newBuilder()
                    .addCollectionName(collectionName)
                    .build());

            log.debug("Milvus 插入成功：{} 条", documents.size());

        } catch (Exception e) {
            log.error("Milvus 插入失败：{}", e.getMessage(), e);
            throw new RuntimeException("Milvus 插入失败", e);
        }
    }

    // ==================== 向量搜索 ====================

    @Override
    public List<SearchResult> search(String collectionName, float[] queryVector, int topK, double scoreThreshold) {
        try {
            if (!hasCollection(collectionName)) {
                return Collections.emptyList();
            }

            // 确保已加载
            try {
                client.loadCollection(LoadCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .build());
            } catch (Exception ignored) {}

            // 构建查询向量
            List<Float> vectorList = new ArrayList<>();
            for (float v : queryVector) vectorList.add(v);
            List<List<Float>> vectors = Collections.singletonList(vectorList);

            // 输出字段
            List<String> outFields = Arrays.asList(FIELD_ID, FIELD_KB_ID, FIELD_DOC_ID,
                    FIELD_CHUNK_INDEX, FIELD_PARENT_CHUNK_ID, FIELD_CONTENT);

            SearchParam param = SearchParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withMetricType(MetricType.COSINE)
                    .withTopK(topK * 2)
                    .withVectors(vectors)
                    .withVectorFieldName(FIELD_VECTOR)
                    .withOutFields(outFields)
                    .withParams("{\"nprobe\":16}")
                    .build();

            R<SearchResults> resp = client.search(param);
            checkResponse(resp, "搜索向量");

            // 用 SearchResultsWrapper 包装 grpc 返回结果
            SearchResultsWrapper wrapper = new SearchResultsWrapper(resp.getData().getResults());
            List<?> resultsList = wrapper.getIDScore(0);

            List<SearchResult> results = new ArrayList<>();
            for (int i = 0; i < resultsList.size(); i++) {
                Object item = resultsList.get(i);
                double score = 0.0;
                String idStr = "";
                int offset = i;

                try {
                    // 反射获取 score 和 id
                    Class<?> cls = item.getClass();
                    try {
                        score = (Double) cls.getMethod("getScore").invoke(item);
                    } catch (Exception e) {
                        score = (Float) cls.getMethod("getScore").invoke(item);
                    }
                    try {
                        idStr = (String) cls.getMethod("getStrID").invoke(item);
                    } catch (Exception ignored) {}
                } catch (Exception e) {
                    log.warn("解析搜索结果失败：{}", e.getMessage());
                    continue;
                }

                if (score > 1.0) score = 1.0;
                if (score < 0.0) score = 0.0;
                if (score < scoreThreshold) continue;

                // 获取字段值
                Long kbId = safeGetFieldValue(wrapper, FIELD_KB_ID, i, 0L);
                Long docId = safeGetFieldValue(wrapper, FIELD_DOC_ID, i, 0L);
                Integer chunkIdx = safeGetFieldValue(wrapper, FIELD_CHUNK_INDEX, i, 0);
                Long parentId = safeGetFieldValue(wrapper, FIELD_PARENT_CHUNK_ID, i, 0L);
                String content = safeGetFieldValue(wrapper, FIELD_CONTENT, i, "");

                results.add(SearchResult.builder()
                        .id(idStr)
                        .kbId(kbId)
                        .docId(docId)
                        .chunkIndex(chunkIdx)
                        .parentChunkId(parentId)
                        .content(content)
                        .score(score)
                        .build());
            }

            // 排序取 topK
            results.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
            if (results.size() > topK) {
                results = results.subList(0, topK);
            }

            return results;

        } catch (Exception e) {
            log.error("Milvus 搜索失败：{}", e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    // ==================== 删除操作 ====================

    @Override
    public void deleteByDocId(String collectionName, Long docId) {
        try {
            if (!hasCollection(collectionName)) return;
            client.delete(DeleteParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withExpr(FIELD_DOC_ID + " == " + docId)
                    .build());
            log.info("Milvus 按文档ID删除：docId={}", docId);
        } catch (Exception e) {
            log.warn("Milvus 删除失败：{}", e.getMessage());
        }
    }

    @Override
    public void deleteByKbId(String collectionName, Long kbId) {
        try {
            if (!hasCollection(collectionName)) return;
            client.delete(DeleteParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withExpr(FIELD_KB_ID + " == " + kbId)
                    .build());
            log.info("Milvus 按知识库ID删除：kbId={}", kbId);
        } catch (Exception e) {
            log.warn("Milvus 删除失败：{}", e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    private <T> void checkResponse(R<T> resp, String operation) {
        if (resp.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException(operation + " 失败: " + resp.getMessage());
        }
    }

    private Long getFieldLongValue(SearchResultsWrapper wrapper, String field, int idx) {
        return safeGetFieldValue(wrapper, field, idx, 0L);
    }

    private Integer getFieldIntValue(SearchResultsWrapper wrapper, String field, int idx) {
        return safeGetFieldValue(wrapper, field, idx, 0);
    }

    private String getFieldStringValue(SearchResultsWrapper wrapper, String field, int idx) {
        return safeGetFieldValue(wrapper, field, idx, "");
    }

    @SuppressWarnings("unchecked")
    private <T> T safeGetFieldValue(SearchResultsWrapper wrapper, String field, int idx, T defaultValue) {
        try {
            Object fieldWrapper = wrapper.getFieldWrapper(field);
            if (fieldWrapper == null) return defaultValue;

            // 反射调用 get(int) 方法
            List<?> rowList = (List<?>) fieldWrapper.getClass().getMethod("get", int.class)
                    .invoke(fieldWrapper, idx);
            if (rowList == null || rowList.isEmpty()) return defaultValue;

            Object val = rowList.get(0);
            if (val == null) return defaultValue;

            // 类型转换
            if (defaultValue instanceof Long) {
                if (val instanceof Number) return (T) (Long) ((Number) val).longValue();
                return (T) Long.valueOf(val.toString());
            }
            if (defaultValue instanceof Integer) {
                if (val instanceof Number) return (T) (Integer) ((Number) val).intValue();
                return (T) Integer.valueOf(val.toString());
            }
            if (defaultValue instanceof String) {
                return (T) val.toString();
            }
            return (T) val;
        } catch (Exception e) {
            return defaultValue;
        }
    }
}
