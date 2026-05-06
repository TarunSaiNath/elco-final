package com.elco.dto.session;

import com.elco.entity.enums.AttendanceStatus;
import lombok.Data;

@Data
public class MarkAttendanceRequest {
    private Long userId;
    private AttendanceStatus status;
    private String notes;
}
