package com.enterprise.rag.framework.common.exception;

/**
 * 业务异常（仿芋道 ServiceException 的常用形态）。
 * <p>用于业务规则不满足的可预期错误，全局处理器按 warn 级别记录，不打印完整堆栈。</p>
 */
public class BusinessException extends ServerException {

    private static final long serialVersionUID = 1L;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode);
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public BusinessException(String message) {
        super(GlobalErrorCode.BUSINESS_ERROR, message);
    }

    public BusinessException(Integer code, String message) {
        super(code, message);
    }
}
