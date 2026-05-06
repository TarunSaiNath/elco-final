package com.elco.mapper;

import com.elco.dto.course.CourseDTO;
import com.elco.dto.course.CourseVersionDTO;
import com.elco.entity.Course;
import com.elco.entity.CourseVersion;
import com.elco.entity.Skill;

import java.util.stream.Collectors;

public class CourseMapper {

    public static CourseDTO toDTO(Course course) {
        if (course == null) return null;
        return CourseDTO.builder()
                .id(course.getId())
                .title(course.getTitle())
                .description(course.getDescription())
                .category(course.getCategory())
                .durationHours(course.getDurationHours())
                .status(course.getStatus())
                .cost(course.getCost())
                .mandatory(course.isMandatory())
                .mandatoryForRoles(course.getMandatoryForRoles())
                .version(course.getVersion())
                .thumbnailUrl(course.getThumbnailUrl())
                .contentUrl(course.getContentUrl())
                .modality(course.getModality())
                .level(course.getLevel())
                .prerequisites(course.getPrerequisites())
                .rating(course.getRating())
                .ratingCount(course.getRatingCount())
                .hasCertification(course.isHasCertification())
                .instructorId(course.getInstructor() != null ? course.getInstructor().getId() : null)
                .instructorName(course.getInstructor() != null ? course.getInstructor().getFullName() : null)
                .skillsTaught(course.getSkillsTaught().stream()
                        .map(Skill::getName).collect(Collectors.toList()))
                .createdAt(course.getCreatedAt())
                .updatedAt(course.getUpdatedAt())
                .createdBy(course.getCreatedBy())
                // US07 new fields
                .reviewNotes(course.getReviewNotes())
                .reviewedBy(course.getReviewedBy())
                .endOfLifeDate(course.getEndOfLifeDate())
                .build();
    }

    /** US07: map a CourseVersion snapshot to a DTO */
    public static CourseVersionDTO toVersionDTO(CourseVersion v) {
        if (v == null) return null;
        return CourseVersionDTO.builder()
                .id(v.getId())
                .courseId(v.getCourseId())
                .versionNumber(v.getVersionNumber())
                .status(v.getStatus())
                .title(v.getTitle())
                .description(v.getDescription())
                .category(v.getCategory())
                .durationHours(v.getDurationHours())
                .contentUrl(v.getContentUrl())
                .skillsTaught(v.getSkillsTaught())
                .diffSummary(v.getDiffSummary())
                .savedBy(v.getSavedBy())
                .changeNote(v.getChangeNote())
                .createdAt(v.getCreatedAt())
                .build();
    }

    private CourseMapper() {}
}
