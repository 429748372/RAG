package com.enterprise.rag.vector;

import com.enterprise.rag.framework.common.exception.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 向量存储工厂
 */
@Slf4j
@Component
public class VectorStoreFactory {

    @Resource
    private VectorStoreProperties properties;

    @Resource
    private Map<String, VectorStore> vectorStoreMap;

    private final ConcurrentHashMap<String, VectorStore> stores = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (vectorStoreMap != null) {
            stores.putAll(vectorStoreMap);
            log.info("Initialized {} vector store implementations", vectorStoreMap.size());
        }
    }

    public VectorStore getVectorStore(String type) {
        String storeType = type != null ? type : properties.getDefaultType();
        String beanName = storeType + "VectorStore";
        VectorStore store = stores.get(beanName);
        if (store == null) {
            // 兜底用内存存储
            store = stores.get("memoryVectorStore");
            if (store == null) {
                throw new BusinessException(1005, "向量存储未找到: " + storeType);
            }
            log.warn("Vector store [{}] not found, falling back to memory", storeType);
        }
        return store;
    }

    public VectorStore getDefaultVectorStore() {
        return getVectorStore(properties.getDefaultType());
    }
}
