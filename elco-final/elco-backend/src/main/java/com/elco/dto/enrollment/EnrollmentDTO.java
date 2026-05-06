package com.elco.dto.enrollment;

import com.elco.entity.enums.EnrollmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrollmentDTO {

    private Long id;
    private Long userId;
    private String userName;
    private String userEmail;
    private Long sessionId;
    private Long courseId;
    private String courseTitle;
    private LocalDateTime sessionStartDate;
    private LocalDateTime sessionEndDate;
    private String sessionLocation;
    private EnrollmentStatus status;
    private LocalDateTime enrolledAt;
    private LocalDateTime completedAt;
    private Integer completionScore;
    private String feedback;
    private int waitlistPosition;
}
