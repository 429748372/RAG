package com.enterprise.rag.framework.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * RAG 业务错误码（承接迁移前散落在各 Service 的 1001-1013 数字码）。
 * <p>历史代码以 {@code new BusinessException(1001, "...")} 形式抛错，
 * 迁移后统一改用本枚举，编号与提示保持不变，确保前端与日志行为连续。</p>
 */
@Getter
@AllArgsConstructor
public enum BizErrorCode implements ErrorCode {

    KNOWLEDGE_BASE_NOT_FOUND(1001, "知识库不存在"),
    DOCUMENT_NOT_FOUND(1002, "文档不存在"),
    DOCUMENT_PARSE_FAILED(1003, "文档解析失败"),
    EMBEDDING_FAILED(1004, "Embedding 生成失败"),
    VECTOR_STORE_ERROR(1005, "向量存储错误"),
    LLM_CALL_FAILED(1006, "LLM 调用失败"),
    FILE_UPLOAD_FAILED(1007, "文件上传失败"),
    FILE_TYPE_NOT_SUPPORTED(1008, "不支持的文件类型"),
    USER_NOT_FOUND(1009, "用户不存在"),
    PASSWORD_ERROR(1010, "密码错误"),
    TOKEN_INVALID(1011, "Token无效"),
    TOKEN_EXPIRED(1012, "Token已过期"),
    PERMISSION_DENIED(1013, "用户已被禁用"),
    ;

    private final Integer code;
    private final String msg;
}
