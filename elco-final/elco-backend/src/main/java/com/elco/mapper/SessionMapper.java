package com.elco.mapper;

import com.elco.dto.session.AttendanceDTO;
import com.elco.dto.session.SessionDTO;
import com.elco.dto.session.SessionTemplateDTO;
import com.elco.entity.AttendanceRecord;
import com.elco.entity.CourseSession;
import com.elco.entity.SessionTemplate;

public class SessionMapper {

    public static SessionDTO toDTO(CourseSession session) {
        return toDTO(session, null, null);
    }

    public static SessionDTO toDTO(CourseSession session, Double avgRating, Integer surveyCount) {
        if (session == null) return null;

        return SessionDTO.builder()
                .id(session.getId())
                .courseId(session.getCourse().getId())
                .courseTitle(session.getCourse().getTitle())
                .instructorId(session.getInstructor() != null ? session.getInstructor().getId() : null)
                .instructorName(session.getInstructor() != null ? session.getInstructor().getFullName() : null)
                .templateId(session.getTemplate() != null ? session.getTemplate().getId() : null)
                .templateName(session.getTemplate() != null ? session.getTemplate().getName() : null)
                .startDate(session.getStartDate())
                .endDate(session.getEndDate())
                .location(session.getLocation())
                .virtual(session.isVirtual())
                .virtualLink(session.getVirtualLink())
                .capacity(session.getCapacity())
                .enrolledCount(session.getEnrolledCount())
                .availableSeats(session.getAvailableSeats())
                .status(session.getStatus())
                .notes(session.getNotes())
                .agenda(session.getAgenda())
                .materials(session.getMaterials())
                .attendanceCode(session.getAttendanceCode())
                .attendanceCodeExpiresAt(session.getAttendanceCodeExpiresAt())
                .surveySent(session.isSurveySent())
                .surveySentAt(session.getSurveySentAt())
                .avgSurveyRating(avgRating)
                .surveyResponseCount(surveyCount)
                .createdAt(session.getCreatedAt())
                .build();
    }

    public static SessionTemplateDTO toTemplateDTO(SessionTemplate t) {
        if (t == null) return null;
        return SessionTemplateDTO.builder()
                .id(t.getId())
                .name(t.getName())
                .description(t.getDescription())
                .agenda(t.getAgenda())
                .materials(t.getMaterials())
                .defaultCapacity(t.getDefaultCapacity())
                .defaultDurationHours(t.getDefaultDurationHours())
                .virtual(t.isVirtual())
                .defaultLocation(t.getDefaultLocation())
                .notes(t.getNotes())
                .active(t.isActive())
                .createdAt(t.getCreatedAt())
                .createdBy(t.getCreatedBy())
                .build();
    }

    public static AttendanceDTO toAttendanceDTO(AttendanceRecord a) {
        if (a == null) return null;
        return AttendanceDTO.builder()
                .id(a.getId())
                .sessionId(a.getSession().getId())
                .userId(a.getUser().getId())
                .userName(a.getUser().getFullName())
                .userEmail(a.getUser().getEmail())
                .status(a.getStatus())
                .checkedInAt(a.getCheckedInAt())
                .qrCodeUsed(a.getQrCodeUsed())
                .notes(a.getNotes())
                .build();
    }

    private SessionMapper() {}
}
