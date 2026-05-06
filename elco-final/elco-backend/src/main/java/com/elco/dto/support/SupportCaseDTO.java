package com.elco.dto.support;

import com.elco.entity.enums.CaseStatus;
import com.elco.entity.enums.Priority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportCaseDTO {

    private Long id;
    private String caseNumber;
    private Long userId;
    private String userName;
    private String title;
    private String description;
    private CaseStatus status;
    private Priority priority;
    private String category;
    private Long assignedToId;
    private String assignedToName;
    private LocalDateTime resolvedAt;
    private String resolutionNotes;
    private List<CaseCommentDTO> comments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
