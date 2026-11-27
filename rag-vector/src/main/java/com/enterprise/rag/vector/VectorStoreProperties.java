package com.enterprise.rag.vector;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 向量存储配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "rag.vector")
public class VectorStoreProperties {

    private String defaultType = "memory";

    /**
     * 磁盘存储配置
     */
    private DiskConfig disk = new DiskConfig();

    private Map<String, StoreConfig> stores = new HashMap<>();

    @Data
    public static class StoreConfig {
        private String host;
        private Integer port;
        private String apiKey;
        private String username;
        private String password;
        private Boolean secure = false;
    }

    @Data
    public static class DiskConfig {
        /**
         * 向量数据存储路径
         */
        private String path = "./vector-data";
    }
}
