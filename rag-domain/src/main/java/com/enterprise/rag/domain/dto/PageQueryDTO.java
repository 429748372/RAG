package com.enterprise.rag.domain.dto;

import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 分页查询 DTO
 */
@Data
public class PageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Integer pageNum = 1;

    @Min(value = 1, message = "每页数量不能小于1")
    private Integer pageSize = 10;

    private String keyword;
}
