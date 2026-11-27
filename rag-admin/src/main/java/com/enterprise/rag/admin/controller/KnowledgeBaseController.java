package com.enterprise.rag.admin.controller;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.KnowledgeBaseDTO;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.vo.KnowledgeBaseVO;
import com.enterprise.rag.service.KnowledgeBaseService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 知识库 Controller
 */
@RestController
@RequestMapping("/api/knowledge-base")
public class KnowledgeBaseController {

    @Resource
    private KnowledgeBaseService knowledgeBaseService;

    @PostMapping
    public CommonResult<Long> create(@Valid @RequestBody KnowledgeBaseDTO dto, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(knowledgeBaseService.create(dto, userId));
    }

    @PutMapping
    public CommonResult<Void> update(@Valid @RequestBody KnowledgeBaseDTO dto, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        knowledgeBaseService.update(dto, userId);
        return CommonResult.success();
    }

    @DeleteMapping("/{id}")
    public CommonResult<Void> delete(@PathVariable Long id) {
        knowledgeBaseService.delete(id);
        return CommonResult.success();
    }

    @GetMapping("/{id}")
    public CommonResult<KnowledgeBaseVO> getById(@PathVariable Long id) {
        return CommonResult.success(knowledgeBaseService.getById(id));
    }

    @GetMapping("/page")
    public CommonResult<PageResult<KnowledgeBaseVO>> page(PageQueryDTO dto) {
        return CommonResult.success(knowledgeBaseService.page(dto));
    }
}
