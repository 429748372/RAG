package com.enterprise.rag.service;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.domain.dto.KnowledgeBaseDTO;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.vo.KnowledgeBaseVO;

/**
 * 知识库服务
 */
public interface KnowledgeBaseService {

    Long create(KnowledgeBaseDTO dto, Long userId);

    void update(KnowledgeBaseDTO dto, Long userId);

    void delete(Long id);

    KnowledgeBaseVO getById(Long id);

    PageResult<KnowledgeBaseVO> page(PageQueryDTO dto);
}
