package com.enterprise.rag.domain.enums;

import lombok.Getter;

/**
 * 文档处理状态枚举
 */
@Getter
public enum DocumentStatusEnum {

    PENDING(0, "待处理"),
    PARSING(1, "解析中"),
    PARSED(2, "已解析"),
    EMBEDDING(3, "向量化中"),
    SUCCESS(4, "处理完成"),
    FAILED(5, "处理失败");

    private final Integer code;
    private final String desc;

    DocumentStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
