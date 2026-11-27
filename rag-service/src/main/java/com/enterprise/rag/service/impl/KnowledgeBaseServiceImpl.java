package com.enterprise.rag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.common.utils.IdGenerator;
import com.enterprise.rag.domain.dto.KnowledgeBaseDTO;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.entity.KnowledgeBase;
import com.enterprise.rag.domain.vo.KnowledgeBaseVO;
import com.enterprise.rag.mapper.KnowledgeBaseMapper;
import com.enterprise.rag.service.KnowledgeBaseService;
import com.enterprise.rag.vector.VectorStoreFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 知识库服务实现
 */
@Slf4j
@Service
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    @Resource
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Resource
    private VectorStoreFactory vectorStoreFactory;

    @Override
    public Long create(KnowledgeBaseDTO dto, Long userId) {
        KnowledgeBase kb = new KnowledgeBase();
        BeanUtils.copyProperties(dto, kb);
        kb.setId(IdGenerator.nextId());
        kb.setCreatedBy(userId);
        kb.setUpdatedBy(userId);
        kb.setStatus(1);
        kb.setVectorIndexName("kb_" + kb.getId());

        // 设置默认值（防止 null）
        if (kb.getChunkSize() == null) kb.setChunkSize(500);
        if (kb.getChunkOverlap() == null) kb.setChunkOverlap(50);
        if (kb.getEmbeddingDimension() == null) kb.setEmbeddingDimension(768);
        if (kb.getEnableParentChild() == null) kb.setEnableParentChild(0);
        if (kb.getParentChunkSize() == null) kb.setParentChunkSize(1500);
        if (kb.getChildChunkSize() == null) kb.setChildChunkSize(300);

        knowledgeBaseMapper.insert(kb);

        // 不在这里同步创建向量集合，防止 Milvus 连不上导致创建失败
        // 向量集合会在第一次插入向量时自动创建
        log.info("Knowledge base created: id={}, name={}, vectorStore={}",
                kb.getId(), kb.getName(), kb.getVectorStoreType());
        return kb.getId();
    }

    @Override
    public void update(KnowledgeBaseDTO dto, Long userId) {
        KnowledgeBase kb = getKbById(dto.getId());
        BeanUtils.copyProperties(dto, kb);
        kb.setUpdatedBy(userId);
        knowledgeBaseMapper.updateById(kb);
        log.info("Knowledge base updated: id={}", kb.getId());
    }

    @Override
    public void delete(Long id) {
        KnowledgeBase kb = getKbById(id);
        knowledgeBaseMapper.deleteById(id);

        // 删除向量集合
        try {
            vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                    .dropCollection(kb.getVectorIndexName());
        } catch (Exception e) {
            log.warn("Drop vector collection failed: {}", e.getMessage());
        }

        log.info("Knowledge base deleted: id={}", id);
    }

    @Override
    public KnowledgeBaseVO getById(Long id) {
        KnowledgeBase kb = getKbById(id);
        return convertVO(kb);
    }

    @Override
    public PageResult<KnowledgeBaseVO> page(PageQueryDTO dto) {
        LambdaQueryWrapper<KnowledgeBase> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(dto.getKeyword())) {
            wrapper.like(KnowledgeBase::getName, dto.getKeyword());
        }
        wrapper.orderByDesc(KnowledgeBase::getCreateTime);

        Page<KnowledgeBase> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        knowledgeBaseMapper.selectPage(page, wrapper);

        List<KnowledgeBaseVO> vos = page.getRecords().stream()
                .map(this::convertVO)
                .collect(Collectors.toList());

        // 调试日志：检查从数据库读取的中文是否正常
        if (!vos.isEmpty()) {
            log.info("知识库列表第一条：name={}, description={}", vos.get(0).getName(), vos.get(0).getDescription());
        }

        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private KnowledgeBase getKbById(Long id) {
        KnowledgeBase kb = knowledgeBaseMapper.selectById(id);
        if (kb == null || kb.getDeleted() == 1) {
            throw new BusinessException(1001, "知识库不存在");
        }
        return kb;
    }

    private KnowledgeBaseVO convertVO(KnowledgeBase kb) {
        KnowledgeBaseVO vo = new KnowledgeBaseVO();
        BeanUtils.copyProperties(kb, vo);
        return vo;
    }
}
