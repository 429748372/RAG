package com.enterprise.rag.framework.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全局通用错误码。
 * <p>号段规划：HTTP 语义错误沿用 4xx/5xx；框架通用业务错误使用 1100+ 段，
 * RAG 业务历史已占用 1001-1013（见 {@link BizErrorCode}），二者错开避免冲突。
 * 成功不使用错误码，统一由 CommonResult.SUCCESS_CODE=200 表达。</p>
 */
@Getter
@AllArgsConstructor
public enum GlobalErrorCode implements ErrorCode {

    // ========== 通用客户端错误 4xx ==========
    BAD_REQUEST(400, "请求参数不正确"),
    UNAUTHORIZED(401, "账号未登录"),
    FORBIDDEN(403, "没有该操作权限"),
    NOT_FOUND(404, "请求未找到"),
    METHOD_NOT_ALLOWED(405, "请求方法不正确"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),

    // ========== 通用服务端错误 5xx ==========
    INTERNAL_SERVER_ERROR(500, "系统内部错误"),
    NOT_IMPLEMENTED(501, "功能未实现"),
    SERVICE_UNAVAILABLE(503, "服务暂不可用"),

    // ========== 框架通用业务错误（1100 起，避开存量 1001-1013） ==========
    BUSINESS_ERROR(1100, "业务处理失败"),
    PARAM_VALIDATION_FAILED(1101, "参数校验失败"),
    DATA_NOT_FOUND(1102, "数据不存在"),
    DATA_DUPLICATED(1103, "数据已存在"),
    ;

    private final Integer code;
    private final String msg;
}
