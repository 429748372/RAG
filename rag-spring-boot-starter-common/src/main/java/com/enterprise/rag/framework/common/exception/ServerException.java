package com.enterprise.rag.framework.common.exception;

import lombok.Getter;

/**
 * 服务端异常基类（仿芋道 ServiceException）。
 * <p>所有可预期的业务/系统异常都携带 {@link ErrorCode}，
 * 由 web starter 的全局异常处理器统一转成标准返回体。</p>
 */
@Getter
public class ServerException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 错误码（含编号与提示）
     */
    private final Integer code;

    public ServerException(ErrorCode errorCode) {
        super(errorCode.getMsg());
        this.code = errorCode.getCode();
    }

    public ServerException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public ServerException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public ServerException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMsg(), cause);
        this.code = errorCode.getCode();
    }
}
