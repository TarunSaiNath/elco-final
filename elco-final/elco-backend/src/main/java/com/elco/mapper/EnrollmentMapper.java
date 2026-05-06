package com.elco.mapper;

import com.elco.dto.enrollment.EnrollmentDTO;
import com.elco.entity.Enrollment;

public class EnrollmentMapper {

    public static EnrollmentDTO toDTO(Enrollment enrollment) {
        if (enrollment == null) return null;

        return EnrollmentDTO.builder()
                .id(enrollment.getId())
                .userId(enrollment.getUser().getId())
                .userName(enrollment.getUser().getFullName())
                .userEmail(enrollment.getUser().getEmail())
                .sessionId(enrollment.getSession().getId())
                .courseId(enrollment.getSession().getCourse().getId())
                .courseTitle(enrollment.getSession().getCourse().getTitle())
                .sessionStartDate(enrollment.getSession().getStartDate())
                .sessionEndDate(enrollment.getSession().getEndDate())
                .sessionLocation(enrollment.getSession().getLocation())
                .status(enrollment.getStatus())
                .enrolledAt(enrollment.getEnrolledAt())
                .completedAt(enrollment.getCompletedAt())
                .completionScore(enrollment.getCompletionScore())
                .feedback(enrollment.getFeedback())
                .build();
    }

    private EnrollmentMapper() {}
}
