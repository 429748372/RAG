package com.enterprise.rag.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.framework.common.exception.BusinessException;
import com.enterprise.rag.common.utils.FileUtil;
import com.enterprise.rag.common.utils.IdGenerator;
import com.enterprise.rag.domain.dto.PageQueryDTO;
import com.enterprise.rag.domain.entity.Document;
import com.enterprise.rag.domain.entity.DocumentChunk;
import com.enterprise.rag.domain.entity.KnowledgeBase;
import com.enterprise.rag.domain.vo.DocumentVO;
import com.enterprise.rag.domain.enums.DocumentStatusEnum;
import com.enterprise.rag.llm.LlmProviderFactory;
import com.enterprise.rag.llm.embedding.EmbeddingRequest;
import com.enterprise.rag.llm.embedding.EmbeddingResponse;
import com.enterprise.rag.mapper.DocumentChunkMapper;
import com.enterprise.rag.mapper.DocumentMapper;
import com.enterprise.rag.mapper.KnowledgeBaseMapper;
import com.enterprise.rag.parser.DocumentParserService;
import com.enterprise.rag.service.DocumentService;
import com.enterprise.rag.vector.VectorStoreFactory;
import com.enterprise.rag.vector.model.VectorDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档服务实现
 */
@Slf4j
@Service
public class DocumentServiceImpl implements DocumentService {

    @Value("${rag.upload.dir:./uploads}")
    private String uploadDir;

    @Resource
    private DocumentMapper documentMapper;

    @Resource
    private DocumentChunkMapper documentChunkMapper;

    @Resource
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Resource
    private DocumentParserService parserService;

    @Resource
    private LlmProviderFactory llmProviderFactory;

    @Resource
    private VectorStoreFactory vectorStoreFactory;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upload(Long kbId, MultipartFile file, Long userId) {
        KnowledgeBase kb = knowledgeBaseMapper.selectById(kbId);
        if (kb == null) {
            throw new BusinessException(1001, "知识库不存在");
        }

        String filePath = FileUtil.saveFile(file, uploadDir + "/" + kbId);
        long fileSize = FileUtil.getFileSize(filePath);

        Document doc = new Document();
        doc.setId(IdGenerator.nextId());
        doc.setKbId(kbId);
        doc.setTitle(file.getOriginalFilename());
        doc.setFileName(file.getOriginalFilename());
        doc.setFileType(FileUtil.getFileExtension(file.getOriginalFilename()));
        doc.setFileSize(fileSize);
        doc.setFilePath(filePath);
        doc.setStatus(DocumentStatusEnum.PENDING.getCode());
        doc.setCreatedBy(userId);
        documentMapper.insert(doc);

        // 异步处理
        processDocumentAsync(doc.getId());

        log.info("Document uploaded: id={}, kbId={}, fileName={}", doc.getId(), kbId, file.getOriginalFilename());
        return doc.getId();
    }

    @Async
    public void processDocumentAsync(Long docId) {
        try {
            processDocument(docId);
        } catch (Exception e) {
            log.error("Document process failed: docId={}, error={}", docId, e.getMessage(), e);
            Document doc = documentMapper.selectById(docId);
            if (doc != null) {
                doc.setStatus(DocumentStatusEnum.FAILED.getCode());
                doc.setErrorMsg(e.getMessage());
                documentMapper.updateById(doc);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void processDocument(Long docId) {
        Document doc = documentMapper.selectById(docId);
        KnowledgeBase kb = knowledgeBaseMapper.selectById(doc.getKbId());

        // 1. 解析中
        doc.setStatus(DocumentStatusEnum.PARSING.getCode());
        documentMapper.updateById(doc);

        // 2. 解析文本并分块（带元数据增强 + 可选父子分块）
        List<String> chunks;
        boolean useParentChild = kb.getEnableParentChild() != null && kb.getEnableParentChild() == 1;

        if (useParentChild) {
            // 父子分块模式：子块用于检索入库，父块用于回答上下文
            int parentSize = kb.getParentChunkSize() != null ? kb.getParentChunkSize() : 1500;
            int childSize = kb.getChildChunkSize() != null ? kb.getChildChunkSize() : 300;
            List<DocumentParserService.ParentChildChunkResult> pcResults =
                    parserService.parseAndSplitParentChild(
                            doc.getFilePath(),
                            doc.getTitle(),
                            doc.getFileType(),
                            parentSize,
                            childSize,
                            kb.getChunkOverlap()
                    );

            // 先保存父块，再保存子块（子块存入向量库用于检索）
            List<DocumentChunk> parentChunkList = new ArrayList<>();
            List<DocumentChunk> childChunkList = new ArrayList<>();
            List<VectorDocument> vectorDocs = new ArrayList<>();
            int totalChunks = 0;

            for (DocumentParserService.ParentChildChunkResult pcResult : pcResults) {
                // 保存父块（不入库向量，只存数据库）
                DocumentChunk parentChunk = new DocumentChunk();
                parentChunk.setId(IdGenerator.nextId());
                parentChunk.setKbId(doc.getKbId());
                parentChunk.setDocId(doc.getId());
                parentChunk.setChunkIndex(pcResult.getParentIndex());
                parentChunk.setContent(pcResult.getParentContent());
                parentChunk.setWordCount(pcResult.getParentContent().length());
                parentChunk.setChunkType(1); // 1 = 父块
                parentChunk.setVectorId("parent_" + parentChunk.getId());
                parentChunkList.add(parentChunk);
                totalChunks++;

                // 保存子块（存入向量库，用于检索）
                for (DocumentParserService.ChildChunk child : pcResult.getChildren()) {
                    DocumentChunk childChunk = new DocumentChunk();
                    childChunk.setId(IdGenerator.nextId());
                    childChunk.setKbId(doc.getKbId());
                    childChunk.setDocId(doc.getId());
                    childChunk.setChunkIndex(child.getChildIndex());
                    childChunk.setContent(child.getContent());
                    childChunk.setWordCount(child.getContent().length());
                    childChunk.setChunkType(0); // 0 = 子块
                    childChunk.setParentChunkId(parentChunk.getId());
                    childChunk.setVectorId("child_" + childChunk.getId());
                    childChunkList.add(childChunk);

                    VectorDocument vdoc = VectorDocument.builder()
                            .id(childChunk.getVectorId())
                            .kbId(doc.getKbId())
                            .docId(doc.getId())
                            .chunkIndex(child.getChildIndex())
                            .vector(null) // 后面统一向量化
                            .content(child.getContent())
                            .parentChunkId(parentChunk.getId()) // 记录父块ID
                            .build();
                    vectorDocs.add(vdoc);
                    totalChunks++;
                }
            }

            chunks = pcResults.stream()
                    .flatMap(r -> r.getChildren().stream().map(DocumentParserService.ChildChunk::getContent))
                    .collect(Collectors.toList());

            doc.setChunkCount(totalChunks);
            documentMapper.updateById(doc);

            if (chunks.isEmpty()) {
                doc.setStatus(DocumentStatusEnum.SUCCESS.getCode());
                documentMapper.updateById(doc);
                return;
            }

            // 3. 向量化（只向量子块，父块不向量化节省空间）
            doc.setStatus(DocumentStatusEnum.EMBEDDING.getCode());
            documentMapper.updateById(doc);

            EmbeddingResponse embeddingResp = llmProviderFactory.getEmbeddingService(kb.getEmbeddingProvider())
                    .embed(EmbeddingRequest.builder()
                            .model(kb.getEmbeddingModel())
                            .texts(chunks)
                            .build());

            List<float[]> vectors = embeddingResp.getEmbeddings();

            // 4. 保存到数据库（父块 + 子块）
            for (DocumentChunk chunk : parentChunkList) {
                documentChunkMapper.insert(chunk);
            }
            for (int i = 0; i < childChunkList.size(); i++) {
                DocumentChunk childChunk = childChunkList.get(i);
                documentChunkMapper.insert(childChunk);
                vectorDocs.get(i).setVector(vectors.get(i));
            }

            // 5. 子块存入向量数据库（用子块检索，找到后用父块回答）
            vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                    .insert(kb.getVectorIndexName(), vectorDocs);

            // 6. 更新状态
            doc.setStatus(DocumentStatusEnum.SUCCESS.getCode());
            documentMapper.updateById(doc);

            log.info("Document processed (parent-child): docId={}, parentChunks={}, childChunks={}",
                    docId, parentChunkList.size(), childChunkList.size());
            return;
        }

        // 普通分块模式（保持原有逻辑）
        chunks = parserService.parseAndSplitWithMetadata(
                doc.getFilePath(),
                doc.getTitle(),
                doc.getFileType(),
                kb.getChunkSize(),
                kb.getChunkOverlap()
        );
        doc.setStatus(DocumentStatusEnum.PARSED.getCode());
        doc.setChunkCount(chunks.size());
        documentMapper.updateById(doc);

        if (chunks.isEmpty()) {
            doc.setStatus(DocumentStatusEnum.SUCCESS.getCode());
            documentMapper.updateById(doc);
            return;
        }

        // 3. 向量化
        doc.setStatus(DocumentStatusEnum.EMBEDDING.getCode());
        documentMapper.updateById(doc);

        EmbeddingResponse embeddingResp = llmProviderFactory.getEmbeddingService(kb.getEmbeddingProvider())
                .embed(EmbeddingRequest.builder()
                        .model(kb.getEmbeddingModel())
                        .texts(chunks)
                        .build());

        List<float[]> vectors = embeddingResp.getEmbeddings();

        // 4. 保存到数据库
        List<DocumentChunk> chunkList = new ArrayList<>();
        List<VectorDocument> vectorDocs = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = new DocumentChunk();
            chunk.setId(IdGenerator.nextId());
            chunk.setKbId(doc.getKbId());
            chunk.setDocId(doc.getId());
            chunk.setChunkIndex(i);
            chunk.setContent(chunks.get(i));
            chunk.setWordCount(chunks.get(i).length());
            chunk.setVectorId("vec_" + chunk.getId());
            chunkList.add(chunk);

            VectorDocument vdoc = VectorDocument.builder()
                    .id(chunk.getVectorId())
                    .kbId(doc.getKbId())
                    .docId(doc.getId())
                    .chunkIndex(i)
                    .vector(vectors.get(i))
                    .content(chunks.get(i))
                    .build();
            vectorDocs.add(vdoc);
        }

        for (DocumentChunk chunk : chunkList) {
            documentChunkMapper.insert(chunk);
        }

        // 5. 存入向量数据库
        vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                .insert(kb.getVectorIndexName(), vectorDocs);

        // 6. 更新状态
        doc.setStatus(DocumentStatusEnum.SUCCESS.getCode());
        documentMapper.updateById(doc);

        log.info("Document processed: docId={}, chunks={}", docId, chunks.size());
    }

    @Override
    public void reparse(Long docId) {
        Document doc = documentMapper.selectById(docId);
        if (doc == null) {
            throw new BusinessException(1002, "文档不存在");
        }
        processDocumentAsync(docId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long docId) {
        log.info("删除文档，docId={}, type={}", docId, docId != null ? docId.getClass().getSimpleName() : "null");
        Document doc = documentMapper.selectById(docId);
        if (doc == null) {
            log.warn("文档不存在：docId={}", docId);
            throw new BusinessException(1002, "文档不存在");
        }
        KnowledgeBase kb = knowledgeBaseMapper.selectById(doc.getKbId());

        // 删除数据库记录
        documentMapper.deleteById(docId);
        documentChunkMapper.delete(new LambdaQueryWrapper<DocumentChunk>()
                .eq(DocumentChunk::getDocId, docId));

        // 删除向量
        try {
            vectorStoreFactory.getVectorStore(kb.getVectorStoreType())
                    .deleteByDocId(kb.getVectorIndexName(), docId);
        } catch (Exception e) {
            log.warn("Delete vector docs failed: {}", e.getMessage());
        }

        // 删除文件
        FileUtil.deleteFile(doc.getFilePath());

        log.info("Document deleted: docId={}", docId);
    }

    @Override
    public DocumentVO getById(Long docId) {
        Document doc = documentMapper.selectById(docId);
        if (doc == null) {
            throw new BusinessException(1002, "文档不存在");
        }
        return convertVO(doc);
    }

    @Override
    public PageResult<DocumentVO> page(Long kbId, PageQueryDTO dto) {
        LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Document::getKbId, kbId);
        if (StringUtils.hasText(dto.getKeyword())) {
            wrapper.like(Document::getTitle, dto.getKeyword());
        }
        wrapper.orderByDesc(Document::getCreateTime);

        Page<Document> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        documentMapper.selectPage(page, wrapper);

        List<DocumentVO> vos = page.getRecords().stream()
                .map(this::convertVO)
                .collect(Collectors.toList());

        return PageResult.of(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<DocumentVO> listByKbId(Long kbId) {
        List<Document> docs = documentMapper.selectList(
                new LambdaQueryWrapper<Document>()
                        .eq(Document::getKbId, kbId)
                        .orderByDesc(Document::getCreateTime)
        );
        return docs.stream().map(this::convertVO).collect(Collectors.toList());
    }

    private DocumentVO convertVO(Document doc) {
        DocumentVO vo = new DocumentVO();
        BeanUtils.copyProperties(doc, vo);
        for (DocumentStatusEnum statusEnum : DocumentStatusEnum.values()) {
            if (statusEnum.getCode().equals(doc.getStatus())) {
                vo.setStatusText(statusEnum.getDesc());
                break;
            }
        }
        return vo;
    }
}
