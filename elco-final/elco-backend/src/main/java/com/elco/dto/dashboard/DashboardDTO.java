package com.elco.dto.dashboard;

import com.elco.dto.certification.CertificationDTO;
import com.elco.dto.enrollment.EnrollmentDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardDTO {

    private Long userId;
    private String userName;

    private long totalEnrollments;
    private long activeEnrollments;
    private long completedCourses;
    private long waitlistedCourses;
    private long activeCertifications;
    private long expiringSoonCertifications;
    private long totalSkills;
    private int skillGapCount;

    private List<EnrollmentDTO> upcomingEnrollments;
    private List<CertificationDTO> recentCertifications;

    private TeamStatsDTO teamStats;
}
