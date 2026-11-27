package com.enterprise.rag.framework.common.pojo;

import com.enterprise.rag.framework.common.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结果（仿芋道 CommonResult，结合本项目历史约定）。
 * <p>成功 code=200（与历史 Result 及前端 index.html 的 res.code===200 判断对齐），
 * 非 200 为失败；HTTP 状态码与业务 code 解耦。</p>
 *
 * @param <T> 数据类型
 */
@Data
public class CommonResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 成功业务码：与历史约定及前端判断保持一致
     */
    public static final Integer SUCCESS_CODE = 200;

    /**
     * 业务错误码：200 成功，非 200 失败
     */
    private Integer code;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 返回数据
     */
    private T data;

    public CommonResult() {
    }

    public CommonResult(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> CommonResult<T> success(T data) {
        return new CommonResult<>(SUCCESS_CODE, "操作成功", data);
    }

    public static <T> CommonResult<T> success() {
        return success(null);
    }

    public static <T> CommonResult<T> error(Integer code, String message) {
        return new CommonResult<>(code, message, null);
    }

    public static <T> CommonResult<T> error(ErrorCode errorCode) {
        return new CommonResult<>(errorCode.getCode(), errorCode.getMsg(), null);
    }

    /**
     * Jackson 序列化时忽略，仅用于代码内判断；避免把 success 字段输出给前端。
     */
    @JsonIgnore
    public boolean isSuccess() {
        return SUCCESS_CODE.equals(this.code);
    }

    @JsonIgnore
    public boolean isError() {
        return !isSuccess();
    }
}
