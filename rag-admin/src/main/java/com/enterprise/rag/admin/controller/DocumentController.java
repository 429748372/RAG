package com.enterprise.rag.admin.controller;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.vo.DocumentVO;
import com.enterprise.rag.service.DocumentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 文档 Controller
 */
@RestController
@RequestMapping("/api/document")
public class DocumentController {

    @Resource
    private DocumentService documentService;

    @PostMapping("/upload")
    public CommonResult<Long> upload(
            @RequestParam("kbId") Long kbId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(documentService.upload(kbId, file, userId));
    }

    @PostMapping("/reparse/{id}")
    public CommonResult<Void> reparse(@PathVariable Long id) {
        documentService.reparse(id);
        return CommonResult.success();
    }

    @DeleteMapping("/{id}")
    public CommonResult<Void> delete(@PathVariable Long id) {
        documentService.delete(id);
        return CommonResult.success();
    }

    @GetMapping("/{id}")
    public CommonResult<DocumentVO> getById(@PathVariable Long id) {
        return CommonResult.success(documentService.getById(id));
    }

    @GetMapping("/page")
    public CommonResult<PageResult<DocumentVO>> page(@RequestParam Long kbId, PageQueryDTO dto) {
        return CommonResult.success(documentService.page(kbId, dto));
    }

    @GetMapping("/list")
    public CommonResult<List<DocumentVO>> list(@RequestParam Long kbId) {
        return CommonResult.success(documentService.listByKbId(kbId));
    }
}
