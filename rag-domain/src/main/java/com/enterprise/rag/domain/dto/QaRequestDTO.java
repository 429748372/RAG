package com.enterprise.rag.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 问答 DTO
 */
@Data
public class QaRequestDTO {

    @NotNull(message = "知识库ID不能为空")
    private Long kbId;

    @NotBlank(message = "问题不能为空")
    private String question;

    private String sessionId;

    private Boolean stream = false;

    private Integer topK = 5;

    private Double scoreThreshold = 0.7;
}
