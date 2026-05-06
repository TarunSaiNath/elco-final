package com.elco.dto.certification;

import com.elco.entity.enums.CertificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationDTO {

    private Long id;
    private Long userId;
    private String userName;
    private Long courseId;
    private String courseTitle;
    private String certificateNumber;
    private LocalDate issuedDate;
    private LocalDate expiryDate;
    private CertificationStatus status;
    private Integer score;
    private String issuer;
    private int renewalCount;
    private boolean expired;
    private LocalDateTime createdAt;
}
