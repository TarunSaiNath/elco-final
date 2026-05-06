package com.elco.service;

import com.elco.dto.certification.CertificationDTO;
import com.elco.dto.dashboard.DashboardDTO;
import com.elco.dto.dashboard.TeamStatsDTO;
import com.elco.dto.enrollment.EnrollmentDTO;
import com.elco.entity.Enrollment;
import com.elco.entity.User;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.exception.ResourceNotFoundException;
import com.elco.mapper.CertificationMapper;
import com.elco.mapper.EnrollmentMapper;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CertificationRepository certificationRepository;
    private final UserSkillRepository userSkillRepository;

    public DashboardDTO getDashboard(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        List<Enrollment> allEnrollments = enrollmentRepository.findByUserId(userId);

        long totalEnrollments = allEnrollments.size();
        long activeEnrollments = allEnrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ENROLLED).count();
        long completedCourses = allEnrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
        long waitlisted = allEnrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.WAITLISTED).count();

        long activeCerts = certificationRepository.countActiveByUserId(userId);
        long expiringSoon = certificationRepository.findExpiringSoon(LocalDate.now().plusDays(30))
                .stream().filter(c -> c.getUser().getId().equals(userId)).count();

        long totalSkills = userSkillRepository.findByUserId(userId).size();

        List<EnrollmentDTO> upcoming = allEnrollments.stream()
                .filter(e -> e.getStatus() == EnrollmentStatus.ENROLLED
                        && e.getSession().getStartDate().isAfter(LocalDateTime.now()))
                .sorted((a, b) -> a.getSession().getStartDate().compareTo(b.getSession().getStartDate()))
                .limit(5)
                .map(EnrollmentMapper::toDTO)
                .collect(Collectors.toList());

        List<CertificationDTO> recentCerts = certificationRepository.findByUserId(userId)
                .stream()
                .sorted((a, b) -> b.getIssuedDate().compareTo(a.getIssuedDate()))
                .limit(5)
                .map(CertificationMapper::toDTO)
                .collect(Collectors.toList());

        TeamStatsDTO teamStats = null;
        if (user.getManagerId() != null || isManager(userId)) {
            teamStats = buildTeamStats(userId);
        }

        return DashboardDTO.builder()
                .userId(userId)
                .userName(user.getFullName())
                .totalEnrollments(totalEnrollments)
                .activeEnrollments(activeEnrollments)
                .completedCourses(completedCourses)
                .waitlistedCourses(waitlisted)
                .activeCertifications(activeCerts)
                .expiringSoonCertifications(expiringSoon)
                .totalSkills(totalSkills)
                .skillGapCount(0)
                .upcomingEnrollments(upcoming)
                .recentCertifications(recentCerts)
                .teamStats(teamStats)
                .build();
    }

    private boolean isManager(Long userId) {
        return !userRepository.findByManagerId(userId).isEmpty();
    }

    private TeamStatsDTO buildTeamStats(Long managerId) {
        List<User> teamMembers = userRepository.findByManagerId(managerId);
        if (teamMembers.isEmpty()) return null;

        int teamSize = teamMembers.size();
        long teamEnrollments = 0;
        long teamCompletions = 0;
        long teamCerts = 0;

        for (User member : teamMembers) {
            List<Enrollment> memberEnrollments = enrollmentRepository.findByUserId(member.getId());
            teamEnrollments += memberEnrollments.size();
            teamCompletions += memberEnrollments.stream()
                    .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
            teamCerts += certificationRepository.countActiveByUserId(member.getId());
        }

        double completionRate = teamEnrollments == 0 ? 0.0
                : (teamCompletions * 100.0) / teamEnrollments;
        double certRate = teamSize == 0 ? 0.0 : (teamCerts * 100.0) / teamSize;

        return TeamStatsDTO.builder()
                .teamSize(teamSize)
                .teamEnrollments(teamEnrollments)
                .teamCompletions(teamCompletions)
                .teamCertifications(teamCerts)
                .teamCompletionRate(completionRate)
                .teamCertificationRate(certRate)
                .build();
    }
}
