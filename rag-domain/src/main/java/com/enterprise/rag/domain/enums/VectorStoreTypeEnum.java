package com.enterprise.rag.domain.enums;

import lombok.Getter;

/**
 * 向量数据库类型枚举
 */
@Getter
public enum VectorStoreTypeEnum {

    MILVUS("milvus", "Milvus"),
    ELASTICSEARCH("elasticsearch", "Elasticsearch"),
    PINECONE("pinecone", "Pinecone"),
    CHROMA("chroma", "Chroma"),
    ;

    private final String code;
    private final String desc;

    VectorStoreTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
