package com.elco.dto.session;

import com.elco.entity.enums.AttendanceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttendanceDTO {
    private Long id;
    private Long sessionId;
    private Long userId;
    private String userName;
    private String userEmail;
    private AttendanceStatus status;
    private LocalDateTime checkedInAt;
    private String qrCodeUsed;
    private String notes;
}
