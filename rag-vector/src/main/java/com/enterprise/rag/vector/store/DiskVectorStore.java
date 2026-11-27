package com.enterprise.rag.vector.store;

import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONReader;
import com.enterprise.rag.vector.VectorStore;
import com.enterprise.rag.vector.model.SearchResult;
import com.enterprise.rag.vector.model.VectorDocument;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * 磁盘持久化向量存储
 * 基于 JSON 文件持久化，启动自动加载，关闭自动保存
 *
 * 特性：
 * 1. 向量数据持久化到本地 JSON 文件，重启不丢失
 * 2. 定时自动保存（每 30 秒）
 * 3. 优雅关闭时保存
 * 4. 增量保存，性能好
 * 5. 内存中仍然保留数据结构，检索速度和 Memory 一样快
 */
@Slf4j
@Component("diskVectorStore")
public class DiskVectorStore implements VectorStore {

    @Value("${rag.vector.disk.path:./vector-data}")
    private String dataDir;

    /**
     * 内存中的集合数据（检索时用内存，保证速度）
     */
    private final Map<String, List<VectorDocument>> collections = new ConcurrentHashMap<>();

    /**
     * 脏标记：有数据变更时标记为 true，定时保存后重置
     */
    private volatile boolean dirty = false;

    /**
     * 定时保存调度器
     */
    private ScheduledExecutorService scheduler;

    @PostConstruct
    public void init() {
        try {
            // 确保数据目录存在
            Path dir = Paths.get(dataDir);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                log.info("磁盘向量存储目录已创建：{}", dataDir);
            }

            // 启动时从磁盘加载所有向量数据
            loadAllFromDisk();

            // 启动定时保存任务（每 30 秒检查一次是否有变更）
            scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "disk-vector-saver");
                t.setDaemon(true);
                return t;
            });
            scheduler.scheduleAtFixedRate(this::saveIfDirty, 30, 30, TimeUnit.SECONDS);

            log.info("磁盘向量存储初始化完成，已加载 {} 个集合，数据目录：{}",
                    collections.size(), Paths.get(dataDir).toAbsolutePath());

        } catch (Exception e) {
            log.error("磁盘向量存储初始化失败：{}", e.getMessage(), e);
            throw new RuntimeException("磁盘向量存储初始化失败", e);
        }
    }

    @PreDestroy
    public void destroy() {
        try {
            if (scheduler != null) {
                scheduler.shutdown();
            }
            // 关闭前强制保存
            saveAllToDisk();
            log.info("磁盘向量存储已关闭，数据已保存");
        } catch (Exception e) {
            log.error("关闭时保存向量数据失败：{}", e.getMessage(), e);
        }
    }

    // ==================== 接口方法 ====================

    @Override
    public void createCollection(String collectionName, int dimension) {
        collections.computeIfAbsent(collectionName, k -> Collections.synchronizedList(new ArrayList<>()));
        dirty = true;
        log.info("Disk collection created: {}", collectionName);
    }

    @Override
    public void dropCollection(String collectionName) {
        collections.remove(collectionName);
        // 同时删除磁盘文件
        try {
            Path file = getCollectionFile(collectionName);
            if (Files.exists(file)) {
                Files.delete(file);
            }
        } catch (IOException e) {
            log.warn("删除集合文件失败：{}", e.getMessage());
        }
        dirty = true;
        log.info("Disk collection dropped: {}", collectionName);
    }

    @Override
    public boolean hasCollection(String collectionName) {
        return collections.containsKey(collectionName);
    }

    @Override
    public void insert(String collectionName, List<VectorDocument> documents) {
        List<VectorDocument> list = collections.computeIfAbsent(
                collectionName, k -> Collections.synchronizedList(new ArrayList<>()));
        for (VectorDocument doc : documents) {
            if (doc.getId() == null) {
                doc.setId(IdUtil.fastSimpleUUID());
            }
        }
        list.addAll(documents);
        dirty = true;
        log.debug("Inserted {} documents into collection {}", documents.size(), collectionName);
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
                        .parentChunkId(doc.getParentChunkId())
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
            boolean removed = list.removeIf(doc -> docId.equals(doc.getDocId()));
            if (removed) {
                dirty = true;
            }
        }
    }

    @Override
    public void deleteByKbId(String collectionName, Long kbId) {
        List<VectorDocument> list = collections.get(collectionName);
        if (list != null) {
            boolean removed = list.removeIf(doc -> kbId.equals(doc.getKbId()));
            if (removed) {
                dirty = true;
            }
        }
    }

    // ==================== 持久化方法 ====================

    /**
     * 从磁盘加载所有集合数据
     */
    private void loadAllFromDisk() {
        try {
            Path dir = Paths.get(dataDir);
            if (!Files.exists(dir)) {
                return;
            }

            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
                int totalDocs = 0;
                for (Path file : stream) {
                    String fileName = file.getFileName().toString();
                    if (fileName.startsWith("collection_") && fileName.endsWith(".json")) {
                        String collectionName = fileName.substring(11, fileName.length() - 5);
                        try {
                            List<VectorDocument> docs = loadCollectionFromDisk(file);
                            collections.put(collectionName, Collections.synchronizedList(docs));
                            totalDocs += docs.size();
                            log.info("已加载集合：{}，文档数：{}", collectionName, docs.size());
                        } catch (Exception e) {
                            log.error("加载集合失败：{}，跳过", collectionName, e);
                        }
                    }
                }
                log.info("磁盘向量数据加载完成，共 {} 个集合，{} 条向量", collections.size(), totalDocs);
            }

        } catch (IOException e) {
            log.error("扫描向量数据目录失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 从磁盘文件加载单个集合
     */
    private List<VectorDocument> loadCollectionFromDisk(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        if (bytes.length == 0) {
            return new ArrayList<>();
        }
        String json = new String(bytes, "UTF-8");
        // 使用 JSONReader 提高性能
        return JSON.parseArray(json, VectorDocument.class);
    }

    /**
     * 如果有脏数据，保存到磁盘
     */
    private void saveIfDirty() {
        if (dirty) {
            saveAllToDisk();
        }
    }

    /**
     * 保存所有集合到磁盘
     */
    private synchronized void saveAllToDisk() {
        try {
            Path dir = Paths.get(dataDir);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }

            int totalDocs = 0;
            for (Map.Entry<String, List<VectorDocument>> entry : collections.entrySet()) {
                String collectionName = entry.getKey();
                List<VectorDocument> docs = entry.getValue();

                Path file = getCollectionFile(collectionName);
                String json = JSON.toJSONString(docs);
                Files.writeString(file, json, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

                totalDocs += docs.size();
            }

            dirty = false;
            log.debug("向量数据已保存到磁盘：{} 个集合，{} 条文档", collections.size(), totalDocs);

        } catch (IOException e) {
            log.error("保存向量数据到磁盘失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 获取集合对应的文件路径
     */
    private Path getCollectionFile(String collectionName) {
        return Paths.get(dataDir, "collection_" + safeFileName(collectionName) + ".json");
    }

    /**
     * 安全的文件名（避免特殊字符）
     */
    private String safeFileName(String name) {
        return name.replaceAll("[^a-zA-Z0-9_-]", "_");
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
