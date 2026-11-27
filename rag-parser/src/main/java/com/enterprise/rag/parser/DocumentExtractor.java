package com.enterprise.rag.parser;

import java.io.InputStream;

/**
 * 文档提取器接口
 */
public interface DocumentExtractor {

    /**
     * 从输入流提取文本
     */
    String extract(InputStream inputStream, String fileName);

    /**
     * 是否支持该文件类型
     */
    boolean supports(String fileType);
}
