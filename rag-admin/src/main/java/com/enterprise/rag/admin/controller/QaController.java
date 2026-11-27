package com.enterprise.rag.admin.controller;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.entity.QaRecord;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import com.enterprise.rag.service.QaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

/**
 * 问答 Controller
 */
@RestController
@RequestMapping("/api/qa")
public class QaController {

    @Resource
    private QaService qaService;

    @PostMapping("/ask")
    public CommonResult<QaAnswerVO> ask(@Valid @RequestBody QaRequestDTO dto, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(qaService.ask(dto, userId));
    }

    @GetMapping("/record/page")
    public CommonResult<PageResult<QaRecord>> recordPage(
            @RequestParam(required = false) Long kbId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(qaService.getRecordPage(kbId, pageNum, pageSize, userId));
    }

    /**
     * 新建会话（返回一个新的 sessionId）
     */
    @PostMapping("/session/new")
    public CommonResult<String> newSession(HttpServletRequest request) {
        return CommonResult.success(UUID.randomUUID().toString().replace("-", ""));
    }

    /**
     * 会话列表
     */
    @GetMapping("/session/list")
    public CommonResult<List<QaRecord>> sessionList(
            @RequestParam(required = false) Long kbId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(qaService.getSessionList(kbId, userId));
    }

    /**
     * 会话内的消息列表
     */
    @GetMapping("/session/messages")
    public CommonResult<List<QaRecord>> sessionMessages(
            @RequestParam String sessionId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return CommonResult.success(qaService.getSessionMessages(sessionId, userId));
    }

    /**
     * 删除会话
     */
    @DeleteMapping("/session/{sessionId}")
    public CommonResult<Void> deleteSession(
            @PathVariable String sessionId,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        qaService.deleteSession(sessionId, userId);
        return CommonResult.success();
    }
}
