package com.enterprise.rag.framework.common.exception;

/**
 * 错误码接口（仿芋道 ErrorCode 设计）。
 * <p>各业务模块实现该接口定义自己的错误码，统一规范为「编号 + 提示信息」，
 * 编号按模块分段，避免全局冲突。</p>
 */
public interface ErrorCode {

    /**
     * 错误编号
     */
    Integer getCode();

    /**
     * 错误提示
     */
    String getMsg();
}
