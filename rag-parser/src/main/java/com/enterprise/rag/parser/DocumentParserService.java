package com.enterprise.rag.parser;

import com.enterprise.rag.common.utils.FileUtil;
import com.enterprise.rag.parser.extractor.TikaDocumentExtractor;
import com.enterprise.rag.parser.splitter.RecursiveCharacterTextSplitter;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档解析服务（增强版：支持元数据增强 + 父子分块）
 * 根据 RAG Prompt Engineering Skill 第五章最佳实践
 * - 元数据增强：每个分块增加文档标题、类型等元数据前缀
 * - 父子分块：小分块检索（精准），大分块回答（完整上下文）
 */
@Slf4j
@Service
public class DocumentParserService {

    /**
     * 父子分块结果
     */
    @Data
    public static class ParentChildChunkResult {
        /**
         * 父块内容（用于回答，上下文完整）
         */
        private String parentContent;
        /**
         * 父块索引
         */
        private int parentIndex;
        /**
         * 子块列表（每个子块都在父块范围内，用于检索）
         */
        private List<ChildChunk> children;
    }

    /**
     * 子块信息
     */
    @Data
    public static class ChildChunk {
        private String content;
        private int childIndex;
    }

    @Resource
    private TikaDocumentExtractor tikaExtractor;

    /**
     * 解析文件并返回文本块（旧方法，保持向后兼容）
     */
    public List<String> parseAndSplit(String filePath, int chunkSize, int chunkOverlap) {
        String fileName = Path.of(filePath).getFileName().toString();
        String text = extractText(filePath, fileName);
        return splitText(text, chunkSize, chunkOverlap);
    }

    /**
     * 解析文件并返回带元数据增强的文本块（新增强方法）
     * 每个 chunk 前面加上文档标题、文件类型、段号等元数据
     *
     * @param filePath    文件路径
     * @param docTitle    文档标题
     * @param docType     文档类型
     * @param chunkSize   块大小
     * @param chunkOverlap 重叠大小
     * @return 带元数据增强的文本块列表
     */
    public List<String> parseAndSplitWithMetadata(String filePath, String docTitle, String docType,
                                                   int chunkSize, int chunkOverlap) {
        String fileName = Path.of(filePath).getFileName().toString();
        String text = extractText(filePath, fileName);

        // 元数据占用的字符数（预留空间，确保加上元数据后不超过 chunkSize）
        String metadataTemplate = buildMetadataPrefix(docTitle, docType, 0, 0, "");
        int metadataSize = metadataTemplate.length() + 50; // 留一点余量
        int adjustedChunkSize = Math.max(chunkSize - metadataSize, 100); // 调整后的实际文本块大小

        List<String> rawChunks = splitText(text, adjustedChunkSize, chunkOverlap);

        // 为每个 chunk 添加元数据前缀
        List<String> enhancedChunks = new ArrayList<>();
        for (int i = 0; i < rawChunks.size(); i++) {
            String chunk = rawChunks.get(i);
            // 生成简短摘要（前100字作为关键词参考）
            String summary = chunk.length() > 100 ? chunk.substring(0, 100) + "..." : chunk;
            // 提取关键词（简单实现：取高频词，这里先用摘要代替）
            String keywords = extractKeywords(chunk);

            String metadataPrefix = buildMetadataPrefix(docTitle, docType, i + 1, rawChunks.size(), keywords);
            enhancedChunks.add(metadataPrefix + "\n\n" + chunk);
        }

        log.info("文档分块完成：title={}, 原始块数={}, 已添加元数据增强", docTitle, enhancedChunks.size());
        return enhancedChunks;
    }

    /**
     * 构建元数据前缀
     * 参考 RAG Skill 5.2 节：分块元数据增强
     */
    private String buildMetadataPrefix(String docTitle, String docType, int chunkIndex, int totalChunks, String keywords) {
        StringBuilder sb = new StringBuilder();
        sb.append("【文档标题】").append(docTitle).append("\n");
        sb.append("【文档类型】").append(docType != null ? docType : "未知").append("\n");
        sb.append("【段落编号】第").append(chunkIndex).append("段/共").append(totalChunks).append("段").append("\n");
        if (keywords != null && !keywords.isEmpty()) {
            sb.append("【关键词】").append(keywords).append("\n");
        }
        sb.append("【内容摘要】以下是文档片段内容");
        return sb.toString();
    }

    /**
     * 简单关键词提取
     * 从文本中提取高频的有意义词汇（简易版，后续可以接入专业分词工具）
     */
    private String extractKeywords(String text) {
        if (text == null || text.length() < 20) {
            return "";
        }
        // 简易实现：取文本中长度 2-4 字的片段，统计出现频率
        // 生产环境建议使用 HanLP、Jieba 等专业分词工具
        try {
            // 去掉标点和空白
            String cleanText = text.replaceAll("[\\p{Punct}\\p{Space}\\n\\r]", "");
            if (cleanText.length() < 10) {
                return "";
            }

            // 取前几个有意义的词组（简易版：按 2 字滑动窗口统计）
            java.util.Map<String, Integer> freq = new java.util.HashMap<>();
            for (int i = 0; i < Math.min(cleanText.length() - 1, 200); i++) {
                String word = cleanText.substring(i, i + 2);
                freq.put(word, freq.getOrDefault(word, 0) + 1);
            }

            // 取频率最高的 5 个词
            List<String> keywords = freq.entrySet().stream()
                    .filter(e -> e.getValue() >= 2) // 至少出现 2 次
                    .sorted((a, b) -> b.getValue() - a.getValue())
                    .limit(5)
                    .map(java.util.Map.Entry::getKey)
                    .toList();

            return String.join("、", keywords);
        } catch (Exception e) {
            log.debug("关键词提取失败：{}", e.getMessage());
            return "";
        }
    }

    /**
     * 提取纯文本
     */
    public String extractText(String filePath, String fileName) {
        try (InputStream is = new FileInputStream(filePath)) {
            return tikaExtractor.extract(is, fileName);
        } catch (IOException e) {
            log.error("Read file failed: {}", e.getMessage(), e);
            throw new RuntimeException("文件读取失败", e);
        }
    }

    /**
     * 切分文本
     */
    public List<String> splitText(String text, int chunkSize, int chunkOverlap) {
        RecursiveCharacterTextSplitter splitter = new RecursiveCharacterTextSplitter(chunkSize, chunkOverlap);
        return splitter.split(text);
    }

    /**
     * 获取文件类型
     */
    public String getFileType(String fileName) {
        return FileUtil.getFileExtension(fileName);
    }

    // ==================== 父子分块（Parent-Child） ====================

    /**
     * 父子分块：先生成大的父块（用于回答，上下文完整），
     * 再将每个父块切分成更小的子块（用于检索，精准度高）
     *
     * 参考 RAG Skill 5.3 节：父子分块（Parent-Child）
     *
     * @param filePath        文件路径
     * @param docTitle        文档标题
     * @param docType         文档类型
     * @param parentChunkSize 父块大小（大，用于回答）
     * @param childChunkSize  子块大小（小，用于检索）
     * @param chunkOverlap    子块重叠大小
     * @return 父子分块结果列表
     */
    public List<ParentChildChunkResult> parseAndSplitParentChild(
            String filePath, String docTitle, String docType,
            int parentChunkSize, int childChunkSize, int chunkOverlap) {

        String fileName = Path.of(filePath).getFileName().toString();
        String text = extractText(filePath, fileName);

        // 元数据占用空间
        String metadataTemplate = buildMetadataPrefix(docTitle, docType, 0, 0, "");
        int metadataSize = metadataTemplate.length() + 50;
        int adjustedParentSize = Math.max(parentChunkSize - metadataSize, 200);
        int adjustedChildSize = Math.max(childChunkSize - metadataSize, 100);

        // 第一步：生成父块（大块，完整上下文）
        List<String> parentChunks = splitText(text, adjustedParentSize, chunkOverlap);

        List<ParentChildChunkResult> results = new ArrayList<>();
        int childGlobalIndex = 0;

        // 第二步：每个父块切分成子块（小块，精准检索）
        for (int pIdx = 0; pIdx < parentChunks.size(); pIdx++) {
            String parentChunk = parentChunks.get(pIdx);

            ParentChildChunkResult result = new ParentChildChunkResult();
            result.setParentIndex(pIdx);

            // 给父块加上元数据
            String parentKeywords = extractKeywords(parentChunk);
            String parentWithMeta = buildMetadataPrefix(docTitle, docType, pIdx + 1, parentChunks.size(), parentKeywords)
                    + "\n\n" + parentChunk;
            result.setParentContent(parentWithMeta);

            // 将父块切分成子块
            List<String> childChunks = splitText(parentChunk, adjustedChildSize, chunkOverlap);
            List<ChildChunk> children = new ArrayList<>();
            for (int cIdx = 0; cIdx < childChunks.size(); cIdx++) {
                ChildChunk child = new ChildChunk();
                child.setChildIndex(childGlobalIndex++);
                // 给子块也加上元数据（包含父块信息，检索时更准确）
                String childKeywords = extractKeywords(childChunks.get(cIdx));
                String childMeta = buildMetadataPrefix(docTitle, docType, pIdx + 1, parentChunks.size(), childKeywords)
                        + "\n【所属父块】第" + (pIdx + 1) + "父块"
                        + "\n\n" + childChunks.get(cIdx);
                child.setContent(childMeta);
                children.add(child);
            }
            result.setChildren(children);
            results.add(result);
        }

        log.info("父子分块完成：title={}, 父块数={}, 子块总数={}",
                docTitle, results.size(), childGlobalIndex);
        return results;
    }
}
