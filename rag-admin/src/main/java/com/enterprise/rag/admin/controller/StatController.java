package com.enterprise.rag.admin.controller;

import com.enterprise.rag.framework.common.pojo.CommonResult;
import com.enterprise.rag.domain.entity.Document;
import com.enterprise.rag.domain.entity.DocumentChunk;
import com.enterprise.rag.domain.entity.KnowledgeBase;
import com.enterprise.rag.domain.entity.QaRecord;
import com.enterprise.rag.mapper.DocumentChunkMapper;
import com.enterprise.rag.mapper.DocumentMapper;
import com.enterprise.rag.mapper.KnowledgeBaseMapper;
import com.enterprise.rag.mapper.QaRecordMapper;
import com.enterprise.rag.service.impl.VectorRecoveryService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

/**
 * 统计 Controller
 */
@RestController
@RequestMapping("/api/stat")
public class StatController {

    @Resource
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Resource
    private DocumentMapper documentMapper;

    @Resource
    private DocumentChunkMapper documentChunkMapper;

    @Resource
    private QaRecordMapper qaRecordMapper;

    @Resource
    private VectorRecoveryService vectorRecoveryService;

    @GetMapping("/overview")
    public CommonResult<Map<String, Object>> overview() {
        Map<String, Object> data = new HashMap<>();

        // 知识库数量
        long kbCount = knowledgeBaseMapper.selectCount(
                new LambdaQueryWrapper<KnowledgeBase>()
                        .eq(KnowledgeBase::getDeleted, 0));
        data.put("kbCount", kbCount);

        // 文档数量
        long docCount = documentMapper.selectCount(
                new LambdaQueryWrapper<Document>()
                        .eq(Document::getDeleted, 0));
        data.put("docCount", docCount);

        // 文本块数量
        long chunkCount = documentChunkMapper.selectCount(
                new LambdaQueryWrapper<DocumentChunk>()
                        .eq(DocumentChunk::getDeleted, 0));
        data.put("chunkCount", chunkCount);

        // 问答次数
        long qaCount = qaRecordMapper.selectCount(
                new LambdaQueryWrapper<QaRecord>()
                        .eq(QaRecord::getDeleted, 0));
        data.put("qaCount", qaCount);

        return CommonResult.success(data);
    }

    /**
     * 获取向量恢复状态
     */
    @GetMapping("/vector-recovery/status")
    public CommonResult<Map<String, Object>> getVectorRecoveryStatus() {
        Map<String, Object> data = new HashMap<>();
        data.put("status", vectorRecoveryService.getStatus());
        data.put("progress", vectorRecoveryService.getProgress());
        return CommonResult.success(data);
    }

    /**
     * 手动触发向量恢复
     * @param force 是否强制重建（true=删除现有向量重新生成）
     */
    @PostMapping("/vector-recovery/trigger")
    public CommonResult<String> triggerVectorRecovery(@RequestParam(defaultValue = "false") boolean force) {
        try {
            vectorRecoveryService.triggerRecovery(force);
            return CommonResult.success("向量恢复已启动，请通过 status 接口查看进度");
        } catch (Exception e) {
            return CommonResult.error(500, e.getMessage());
        }
    }
}
