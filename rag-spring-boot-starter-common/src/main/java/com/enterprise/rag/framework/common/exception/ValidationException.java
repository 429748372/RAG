package com.enterprise.rag.framework.common.exception;

/**
 * 参数校验异常。
 * <p>用于手动校验不通过的场景；Bean Validation 抛出的标准异常由 web starter 单独处理。</p>
 */
public class ValidationException extends ServerException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(GlobalErrorCode.PARAM_VALIDATION_FAILED, message);
    }

    public ValidationException(ErrorCode errorCode) {
        super(errorCode);
    }
}
