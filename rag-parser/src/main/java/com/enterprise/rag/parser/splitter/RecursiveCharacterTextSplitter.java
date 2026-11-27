package com.enterprise.rag.parser.splitter;

import com.enterprise.rag.parser.TextSplitter;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * 递归字符切分器
 * 按段落 -> 句子 -> 字符的优先级递归切分
 */
@Slf4j
public class RecursiveCharacterTextSplitter implements TextSplitter {

    private int chunkSize = 500;
    private int chunkOverlap = 50;

    private static final String[] SEPARATORS = {
        "\n\n",
        "\n",
        "。",
        "！",
        "？",
        "\\. ",
        "! ",
        "? ",
        "，",
        ", ",
        " ",
        ""
    };

    public RecursiveCharacterTextSplitter() {}

    public RecursiveCharacterTextSplitter(int chunkSize, int chunkOverlap) {
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
    }

    @Override
    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return chunks;
        }
        splitRecursively(text, 0, chunks);
        return chunks;
    }

    private void splitRecursively(String text, int separatorIndex, List<String> chunks) {
        if (text.length() <= chunkSize) {
            chunks.add(text);
            return;
        }

        if (separatorIndex >= SEPARATORS.length) {
            for (int i = 0; i < text.length(); i += chunkSize - chunkOverlap) {
                int end = Math.min(i + chunkSize, text.length());
                chunks.add(text.substring(i, end));
                if (end == text.length()) break;
            }
            return;
        }

        String separator = SEPARATORS[separatorIndex];
        String[] parts = text.split(separator, -1);
        StringBuilder current = new StringBuilder();

        for (String part : parts) {
            if (current.length() + part.length() + separator.length() <= chunkSize) {
                if (current.length() > 0) {
                    current.append(separator.replace("\\", ""));
                }
                current.append(part);
            } else {
                if (current.length() > 0) {
                    chunks.add(current.toString());
                }
                if (part.length() > chunkSize) {
                    splitRecursively(part, separatorIndex + 1, chunks);
                    current = new StringBuilder();
                } else {
                    String currentStr = current.toString();
                    int overlapStart = Math.max(0, currentStr.length() - chunkOverlap);
                    current = new StringBuilder(currentStr.substring(overlapStart));
                    current.append(part);
                }
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }
    }

    @Override
    public void setChunkSize(int chunkSize) {
        this.chunkSize = chunkSize;
    }

    @Override
    public void setChunkOverlap(int chunkOverlap) {
        this.chunkOverlap = chunkOverlap;
    }
}
