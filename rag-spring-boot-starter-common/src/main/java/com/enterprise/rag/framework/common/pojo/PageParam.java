package com.enterprise.rag.framework.common.pojo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 分页请求参数（仿芋道 PageParam）。
 * <p>所有需要分页的请求 VO 继承它，统一页码与每页条数规则。</p>
 */
@Data
public class PageParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 页码，从 1 开始
     */
    @Min(value = 1, message = "页码最小值为 1")
    private Integer pageNo = 1;

    /**
     * 每页条数，最大 100，防止一次拉取过多
     */
    @Min(value = 1, message = "每页条数最小值为 1")
    @Max(value = 100, message = "每页条数最大值为 100")
    private Integer pageSize = 10;
}
