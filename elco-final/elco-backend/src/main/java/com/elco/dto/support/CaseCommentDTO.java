package com.elco.dto.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseCommentDTO {

    private Long id;
    private Long authorId;
    private String authorName;
    private String content;
    private boolean internal;
    private LocalDateTime createdAt;
}
