package com.elco.mapper;

import com.elco.dto.support.CaseCommentDTO;
import com.elco.dto.support.SupportCaseDTO;
import com.elco.entity.CaseComment;
import com.elco.entity.SupportCase;

import java.util.stream.Collectors;

public class SupportMapper {

    public static SupportCaseDTO toDTO(SupportCase sc) {
        if (sc == null) return null;

        return SupportCaseDTO.builder()
                .id(sc.getId())
                .caseNumber(sc.getCaseNumber())
                .userId(sc.getUser().getId())
                .userName(sc.getUser().getFullName())
                .title(sc.getTitle())
                .description(sc.getDescription())
                .status(sc.getStatus())
                .priority(sc.getPriority())
                .category(sc.getCategory())
                .assignedToId(sc.getAssignedTo() != null ? sc.getAssignedTo().getId() : null)
                .assignedToName(sc.getAssignedTo() != null ? sc.getAssignedTo().getFullName() : null)
                .resolvedAt(sc.getResolvedAt())
                .resolutionNotes(sc.getResolutionNotes())
                .comments(sc.getComments().stream().map(SupportMapper::toCommentDTO).collect(Collectors.toList()))
                .createdAt(sc.getCreatedAt())
                .updatedAt(sc.getUpdatedAt())
                .build();
    }

    public static CaseCommentDTO toCommentDTO(CaseComment comment) {
        if (comment == null) return null;

        return CaseCommentDTO.builder()
                .id(comment.getId())
                .authorId(comment.getAuthor().getId())
                .authorName(comment.getAuthor().getFullName())
                .content(comment.getContent())
                .internal(comment.isInternal())
                .createdAt(comment.getCreatedAt())
                .build();
    }

    private SupportMapper() {}
}
