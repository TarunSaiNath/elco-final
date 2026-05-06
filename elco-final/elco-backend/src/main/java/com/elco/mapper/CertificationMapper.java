package com.elco.mapper;

import com.elco.dto.certification.CertificationDTO;
import com.elco.entity.Certification;

public class CertificationMapper {

    public static CertificationDTO toDTO(Certification cert) {
        if (cert == null) return null;

        return CertificationDTO.builder()
                .id(cert.getId())
                .userId(cert.getUser().getId())
                .userName(cert.getUser().getFullName())
                .courseId(cert.getCourse().getId())
                .courseTitle(cert.getCourse().getTitle())
                .certificateNumber(cert.getCertificateNumber())
                .issuedDate(cert.getIssuedDate())
                .expiryDate(cert.getExpiryDate())
                .status(cert.getStatus())
                .score(cert.getScore())
                .issuer(cert.getIssuer())
                .renewalCount(cert.getRenewalCount())
                .expired(cert.isExpired())
                .createdAt(cert.getCreatedAt())
                .build();
    }

    private CertificationMapper() {}
}
