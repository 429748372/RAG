package com.enterprise.rag.api.controller;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.vo.KnowledgeBaseVO;
import com.enterprise.rag.service.KnowledgeBaseService;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 开放 API - 知识库接口
 */
@RestController
@RequestMapping("/v1/knowledge-bases")
public class ApiKnowledgeBaseController {

    @Resource
    private KnowledgeBaseService knowledgeBaseService;

    @GetMapping("/{id}")
    public CommonResult<KnowledgeBaseVO> getById(@PathVariable Long id,
                                           @RequestHeader("X-API-Key") String apiKey) {
        return CommonResult.success(knowledgeBaseService.getById(id));
    }

    @GetMapping
    public CommonResult<PageResult<KnowledgeBaseVO>> list(PageQueryDTO dto,
                                                     @RequestHeader("X-API-Key") String apiKey) {
        return CommonResult.success(knowledgeBaseService.page(dto));
    }
}
