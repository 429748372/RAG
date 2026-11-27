package com.enterprise.rag.parser.extractor;

import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.parser.DocumentExtractor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * 基于 Apache Tika 的文档提取器
 * 支持 PDF/Word/Excel/PPT/HTML/Text 等多种格式
 */
@Slf4j
@Component
public class TikaDocumentExtractor implements DocumentExtractor {

    private final Tika tika = new Tika();

    @Override
    public String extract(InputStream inputStream, String fileName) {
        try {
            Metadata metadata = new Metadata();
            metadata.set("resourceName", fileName);
            String text = tika.parseToString(inputStream, metadata);
            log.info("Document extracted: {}, size={} chars", fileName, text.length());
            return text;
        } catch (Exception e) {
            log.error("Document extraction failed: {}", e.getMessage(), e);
            throw new BusinessException(1003, "文档解析失败: " + e.getMessage());
        }
    }

    @Override
    public boolean supports(String fileType) {
        // Tika 支持大部分文档格式
        return true;
    }
}
