package com.enterprise.rag.framework.web.exception;

import com.enterprise.rag.framework.common.exception.GlobalErrorCode;
import com.enterprise.rag.framework.common.exception.ServerException;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器（仿芋道 GlobalExceptionHandler）。
 * <p>统一把异常转成 {@link CommonResult}，业务异常 warn 不打全栈，
 * 未知系统异常 error 打完整堆栈，便于线上排查。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 自研服务端异常（业务异常/参数异常的基类）
     */
    @ExceptionHandler(ServerException.class)
    public CommonResult<?> handleServerException(ServerException e) {
        log.warn("[handleServerException] code={}, message={}", e.getCode(), e.getMessage());
        return CommonResult.error(e.getCode(), e.getMessage());
    }

    /**
     * @RequestBody @Valid 校验失败
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public CommonResult<?> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[handleMethodArgumentNotValid] {}", message);
        return CommonResult.error(GlobalErrorCode.PARAM_VALIDATION_FAILED.getCode(), message);
    }

    /**
     * 表单绑定校验失败
     */
    @ExceptionHandler(BindException.class)
    public CommonResult<?> handleBindException(BindException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("[handleBindException] {}", message);
        return CommonResult.error(GlobalErrorCode.PARAM_VALIDATION_FAILED.getCode(), message);
    }

    /**
     * 方法参数 / 级联约束校验失败（如 @RequestParam 上的约束）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public CommonResult<?> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        log.warn("[handleConstraintViolation] {}", message);
        return CommonResult.error(GlobalErrorCode.PARAM_VALIDATION_FAILED.getCode(), message);
    }

    /**
     * 缺少必填请求参数
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public CommonResult<?> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("[handleMissingParam] {}", e.getMessage());
        return CommonResult.error(GlobalErrorCode.BAD_REQUEST.getCode(),
                "缺少请求参数：" + e.getParameterName());
    }

    /**
     * 参数类型不匹配
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public CommonResult<?> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("[handleTypeMismatch] {}", e.getMessage());
        return CommonResult.error(GlobalErrorCode.BAD_REQUEST.getCode(),
                "参数类型不正确：" + e.getName());
    }

    /**
     * 请求体 JSON 无法解析
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public CommonResult<?> handleMessageNotReadable(HttpMessageNotReadableException e) {
        log.warn("[handleMessageNotReadable] {}", e.getMessage());
        return CommonResult.error(GlobalErrorCode.BAD_REQUEST.getCode(), "请求体格式不正确");
    }

    /**
     * 请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public CommonResult<?> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("[handleMethodNotSupported] {}", e.getMessage());
        return CommonResult.error(GlobalErrorCode.METHOD_NOT_ALLOWED.getCode(),
                "不支持的请求方法：" + e.getMethod());
    }

    /**
     * 兜底：未预期的系统异常，打印完整堆栈
     */
    @ExceptionHandler(Exception.class)
    public CommonResult<?> handleException(Exception e) {
        log.error("[handleException] 未预期的系统异常", e);
        return CommonResult.error(GlobalErrorCode.INTERNAL_SERVER_ERROR.getCode(),
                "系统繁忙，请稍后再试");
    }
}
