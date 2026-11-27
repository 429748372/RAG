package com.enterprise.rag.service;

import com.enterprise.rag.common.PageResult;
import com.enterprise.rag.domain.dto.QaRequestDTO;
import com.enterprise.rag.domain.entity.QaRecord;
import com.enterprise.rag.domain.vo.QaAnswerVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.function.Consumer;

/**
 * 问答服务
 */
public interface QaService {

    QaAnswerVO ask(QaRequestDTO dto, Long userId);

    /**
     * 流式问答（SSE 方式）
     * @param dto 请求参数
     * @param userId 用户ID
     * @param onToken 每个 token 的回调
     * @param onComplete 完成回调
     * @param onError 错误回调
     */
    void askStream(QaRequestDTO dto, Long userId,
                   Consumer<String> onToken,
                   Consumer<QaAnswerVO> onComplete,
                   Consumer<Throwable> onError);

    PageResult<QaRecord> getRecordPage(Long kbId, int pageNum, int pageSize, Long userId);

    /**
     * 获取会话列表（按创建时间倒序，每个会话取第一条记录）
     */
    List<QaRecord> getSessionList(Long kbId, Long userId);

    /**
     * 获取指定会话的所有问答记录（按时间正序）
     */
    List<QaRecord> getSessionMessages(String sessionId, Long userId);

    /**
     * 删除会话
     */
    void deleteSession(String sessionId, Long userId);
}
