package com.enterprise.rag.common.constant;

/**
 * 通用常量
 */
public final class CommonConstants {

    private CommonConstants() {}

    // 默认分页参数
    public static final int DEFAULT_PAGE_NUM = 1;
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 100;

    // 默认向量维度
    public static final int DEFAULT_EMBEDDING_DIMENSION = 1536;

    // 默认分块大小
    public static final int DEFAULT_CHUNK_SIZE = 500;
    public static final int DEFAULT_CHUNK_OVERLAP = 50;

    // 支持的文件类型
    public static final String[] SUPPORTED_FILE_TYPES = {
        "pdf", "doc", "docx", "ppt", "pptx", "xls", "xlsx",
        "txt", "md", "csv", "html", "htm", "json", "xml"
    };

    // Token 相关
    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";
    public static final long TOKEN_EXPIRE_TIME = 24 * 60 * 60 * 1000L; // 24小时

    // 缓存前缀
    public static final String CACHE_PREFIX = "rag:";
    public static final String USER_TOKEN_CACHE = CACHE_PREFIX + "user:token:";
}
