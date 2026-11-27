package com.enterprise.rag.api.controller;

import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import com.enterprise.rag.service.QaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 开放 API - 问答接口
 */
@Slf4j
@RestController
@RequestMapping("/v1/qa")
public class ApiQaController {

    @Resource
    private QaService qaService;

    private final ExecutorService streamExecutor = Executors.newCachedThreadPool();

    @PostMapping("/ask")
    public CommonResult<QaAnswerVO> ask(@Valid @RequestBody QaRequestDTO dto,
                                  @RequestHeader("X-API-Key") String apiKey) {
        // TODO: API Key 校验
        Long userId = 1L; // 临时默认用户
        return CommonResult.success(qaService.ask(dto, userId));
    }

    /**
     * 流式问答接口（SSE 方式）
     * 返回 SSE 事件流，每个事件是一个 token 增量
     * 完成时发送 [DONE] 事件
     */
    @PostMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter askStream(@Valid @RequestBody QaRequestDTO dto,
                                @RequestHeader("X-API-Key") String apiKey) {
        // TODO: API Key 校验
        Long userId = 1L;

        SseEmitter emitter = new SseEmitter(600000L); // 10 分钟超时

        streamExecutor.submit(() -> {
            try {
                qaService.askStream(dto, userId,
                        token -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("token")
                                        .data(token));
                            } catch (IOException e) {
                                log.warn("发送 SSE token 失败：{}", e.getMessage());
                            }
                        },
                        answerVO -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("done")
                                        .data(answerVO));
                                emitter.complete();
                            } catch (IOException e) {
                                log.warn("发送 SSE done 失败：{}", e.getMessage());
                                emitter.completeWithError(e);
                            }
                        },
                        error -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("error")
                                        .data(error.getMessage()));
                            } catch (IOException e) {
                                log.warn("发送 SSE error 失败：{}", e.getMessage());
                            }
                            emitter.completeWithError(error);
                        }
                );
            } catch (Exception e) {
                log.error("流式问答异常：{}", e.getMessage(), e);
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }
}
