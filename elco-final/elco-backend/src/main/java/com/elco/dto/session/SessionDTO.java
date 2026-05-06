package com.elco.dto.session;

import com.elco.entity.enums.SessionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionDTO {

    private Long id;
    private Long courseId;
    private String courseTitle;
    private Long instructorId;
    private String instructorName;
    private Long templateId;
    private String templateName;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String location;
    private boolean virtual;
    private String virtualLink;
    private int capacity;
    private int enrolledCount;
    private int availableSeats;
    private SessionStatus status;
    private String notes;

    /** US08 AC1 */
    private String agenda;
    private String materials;

    /** US08 AC2 */
    private String attendanceCode;
    private LocalDateTime attendanceCodeExpiresAt;

    /** US08 AC3 */
    private boolean surveySent;
    private LocalDateTime surveySentAt;
    private Double avgSurveyRating;
    private Integer surveyResponseCount;

    private LocalDateTime createdAt;
}
