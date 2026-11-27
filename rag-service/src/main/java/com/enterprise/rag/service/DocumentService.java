package com.enterprise.rag.service;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.vo.DocumentVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文档服务
 */
public interface DocumentService {

    Long upload(Long kbId, MultipartFile file, Long userId);

    void reparse(Long docId);

    void delete(Long docId);

    DocumentVO getById(Long docId);

    PageResult<DocumentVO> page(Long kbId, PageQueryDTO dto);

    List<DocumentVO> listByKbId(Long kbId);
}
