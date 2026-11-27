package com.enterprise.rag.parser;

import java.util.List;

/**
 * 文本切分器接口
 */
public interface TextSplitter {

    /**
     * 将文本切分为多个块
     */
    List<String> split(String text);

    /**
     * 设置块大小
     */
    void setChunkSize(int chunkSize);

    /**
     * 设置重叠大小
     */
    void setChunkOverlap(int chunkOverlap);
}
