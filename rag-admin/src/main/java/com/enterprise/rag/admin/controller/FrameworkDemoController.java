package com.enterprise.rag.admin.controller;

import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.framework.common.exception.GlobalErrorCode;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.framework.common.pojo.PageParam;
import com.enterprise.rag.framework.common.pojo.PageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/**
 * 框架能力演示接口（验证芋道风格 starter 的统一返回与全局异常）。
 * <p>上线前可删除本类，仅用于联调验证。</p>
 */
@Validated
@RestController
@RequestMapping("/framework/demo")
public class FrameworkDemoController {

    /**
     * 正常返回：验证 CommonResult 统一包装
     */
    @GetMapping("/ping")
    public CommonResult<String> ping() {
        return CommonResult.success("pong - framework starter 生效");
    }

    /**
     * 业务异常：验证 BusinessException 被全局处理器转成标准返回
     */
    @GetMapping("/business-error")
    public CommonResult<Void> businessError() {
        throw new BusinessException(GlobalErrorCode.DATA_NOT_FOUND, "演示：数据不存在");
    }

    /**
     * 单参数校验：验证 ConstraintViolationException 处理
     */
    @GetMapping("/param")
    public CommonResult<String> paramCheck(@RequestParam("name") @NotBlank(message = "name 不能为空") String name) {
        return CommonResult.success("hello " + name);
    }

    /**
     * 分页 + Body 校验：验证 PageParam 与 @Valid 嵌套校验
     */
    @PostMapping("/page")
    public CommonResult<PageResult<String>> page(@Valid @RequestBody DemoPageReq req) {
        List<String> data = Arrays.asList("a", "b", "c");
        return CommonResult.success(PageResult.of(data, 3L));
    }

    /**
     * 触发未预期异常：验证兜底处理器（返回友好提示，不泄露堆栈）
     */
    @GetMapping("/unexpected")
    public CommonResult<Void> unexpected() {
        throw new IllegalStateException("模拟空指针等未预期错误");
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class DemoPageReq extends PageParam {
        @NotBlank(message = "keyword 不能为空")
        private String keyword;
    }
}
