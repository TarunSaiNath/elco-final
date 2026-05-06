package com.elco.service;

import com.elco.dto.dashboard.TeamSkillsDashboardDTO;
import com.elco.dto.dashboard.TeamSkillsDashboardDTO.*;
import com.elco.entity.*;
import com.elco.entity.enums.CourseStatus;
import com.elco.entity.enums.EnrollmentStatus;
import com.elco.entity.enums.ProficiencyLevel;
import com.elco.exception.ResourceNotFoundException;
import com.elco.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * US10: Team Skills Dashboard service.
 *
 * AC1 — Skills × proficiency heatmap per team member with drill-down detail
 * AC2 — Filter by location, project (orgUnit), and tenure band
 * AC3 — Gap cluster detection + suggested learning assignments per cluster
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TeamSkillsDashboardService {

    private final UserRepository       userRepo;
    private final UserSkillRepository  userSkillRepo;
    private final RoleSkillRepository  roleSkillRepo;
    private final SkillRepository      skillRepo;
    private final EnrollmentRepository enrollmentRepo;
    private final CertificationRepository certRepo;
    private final CourseRepository     courseRepo;

    // Proficiency ordinal (higher = better)
    private static final Map<ProficiencyLevel, Integer> PROF_ORDER = Map.of(
        ProficiencyLevel.BEGINNER,     1,
        ProficiencyLevel.INTERMEDIATE, 2,
        ProficiencyLevel.ADVANCED,     3,
        ProficiencyLevel.EXPERT,       4
    );

    // ── Public API ──────────────────────────────────────────────────────────

    public TeamSkillsDashboardDTO getDashboard(
            Long managerId,
            String location,
            String orgUnit,
            String tenureBand) {

        // Validate manager exists
        userRepo.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", managerId));

        // AC2: Fetch team filtered by location and orgUnit
        List<User> team = userRepo.findTeamMembersFiltered(managerId, location, orgUnit);

        // AC2: Apply tenure band filter in Java (no DB-level date arithmetic needed)
        if (tenureBand != null && !tenureBand.isBlank()) {
            team = team.stream()
                    .filter(u -> matchesTenureBand(u, tenureBand))
                    .collect(Collectors.toList());
        }

        if (team.isEmpty()) {
            return emptyDashboard(location, orgUnit, tenureBand);
        }

        // Collect all unique skills across the team's roles + acquired skills
        Set<Long> allSkillIds = collectRelevantSkillIds(team);
        List<Skill> skills = skillRepo.findAllById(allSkillIds);

        // Build per-member skill maps: userId → { skillId → proficiency }
        Map<Long, Map<Long, ProficiencyLevel>> memberSkillMap = buildMemberSkillMap(team);

        // Build role requirement maps: roleName → { skillId → requiredLevel }
        Map<String, Map<Long, ProficiencyLevel>> roleReqMap = buildRoleRequirementMap(team, allSkillIds);

        // AC1: Build heatmap
        List<HeatmapMemberHeaderDTO> headers = buildHeaders(team);
        List<SkillHeatmapRowDTO>     heatmap = buildHeatmap(skills, team, memberSkillMap, roleReqMap);

        // Build per-member summaries (for drill-down)
        List<MemberSkillSummaryDTO> summaries = buildMemberSummaries(
                team, memberSkillMap, roleReqMap);

        // Team-level metrics
        double overallReadiness = summaries.stream()
                .mapToDouble(MemberSkillSummaryDTO::getSkillReadinessPercent)
                .average().orElse(0.0);
        long totalGaps = summaries.stream()
                .mapToLong(MemberSkillSummaryDTO::getRequiredSkillsMissing).sum();
        long criticalCount = summaries.stream()
                .filter(s -> s.getRequiredSkillsMissing() > 3).count();

        // AC3: Gap clusters + suggested learning
        List<GapClusterDTO> clusters = buildGapClusters(team, memberSkillMap, roleReqMap, skills);

        return TeamSkillsDashboardDTO.builder()
                .appliedFilters(TeamFilterDTO.builder()
                        .location(location).project(orgUnit).tenureBand(tenureBand).build())
                .teamSize(team.size())
                .overallSkillReadinessPercent(round1(overallReadiness))
                .totalSkillGaps(totalGaps)
                .membersWithCriticalGaps(criticalCount)
                .memberHeaders(headers)
                .heatmapRows(heatmap)
                .memberSummaries(summaries)
                .gapClusters(clusters)
                .build();
    }

    /** Available filter options for this manager's team. */
    public Map<String, List<String>> getFilterOptions(Long managerId) {
        Map<String, List<String>> opts = new LinkedHashMap<>();
        opts.put("locations", userRepo.findDistinctLocationsForManager(managerId));
        opts.put("projects",  userRepo.findDistinctOrgUnitsForManager(managerId));
        opts.put("tenureBands", List.of("<1y", "1-3y", "3-5y", "5y+"));
        return opts;
    }

    // ── AC1: Heatmap building ───────────────────────────────────────────────

    private List<HeatmapMemberHeaderDTO> buildHeaders(List<User> team) {
        return team.stream().map(u -> HeatmapMemberHeaderDTO.builder()
                .userId(u.getId())
                .fullName(u.getFullName())
                .jobTitle(u.getJobTitle())
                .location(u.getLocation())
                .orgUnit(u.getOrgUnit())
                .tenureMonths(tenureMonths(u))
                .build())
                .collect(Collectors.toList());
    }

    private List<SkillHeatmapRowDTO> buildHeatmap(
            List<Skill> skills,
            List<User> team,
            Map<Long, Map<Long, ProficiencyLevel>> memberSkillMap,
            Map<String, Map<Long, ProficiencyLevel>> roleReqMap) {

        // Determine dominant required proficiency per skill across all roles in team
        Map<Long, ProficiencyLevel> teamRequiredLevels = new HashMap<>();
        for (User u : team) {
            if (u.getJobTitle() == null) continue;
            Map<Long, ProficiencyLevel> roleReqs = roleReqMap.getOrDefault(u.getJobTitle(), Map.of());
            for (Map.Entry<Long, ProficiencyLevel> e : roleReqs.entrySet()) {
                teamRequiredLevels.merge(e.getKey(), e.getValue(),
                        (a, b) -> PROF_ORDER.get(a) >= PROF_ORDER.get(b) ? a : b);
            }
        }

        List<SkillHeatmapRowDTO> rows = new ArrayList<>();
        for (Skill skill : skills) {
            ProficiencyLevel required = teamRequiredLevels.get(skill.getId());

            List<ProficiencyLevel> proficiencies = new ArrayList<>();
            int metCount = 0, missingCount = 0, belowCount = 0;

            for (User member : team) {
                Map<Long, ProficiencyLevel> memberSkills = memberSkillMap
                        .getOrDefault(member.getId(), Map.of());
                ProficiencyLevel acquired = memberSkills.get(skill.getId());
                proficiencies.add(acquired); // null = not acquired

                if (acquired == null) {
                    missingCount++;
                } else if (required != null &&
                           PROF_ORDER.get(acquired) < PROF_ORDER.get(required)) {
                    belowCount++;
                } else {
                    metCount++;
                }
            }

            // Only include skills that are required or at least one member has
            boolean anyoneHas = proficiencies.stream().anyMatch(Objects::nonNull);
            if (!anyoneHas && required == null) continue;

            rows.add(SkillHeatmapRowDTO.builder()
                    .skillId(skill.getId())
                    .skillName(skill.getName())
                    .skillCategory(skill.getCategory())
                    .proficiencies(proficiencies)
                    .requiredLevel(required)
                    .metCount(metCount)
                    .missingCount(missingCount)
                    .belowRequiredCount(belowCount)
                    .build());
        }

        // Sort: most critical (highest missingCount) first
        rows.sort(Comparator.comparingInt(SkillHeatmapRowDTO::getMissingCount).reversed());
        return rows;
    }

    // ── Member summaries ────────────────────────────────────────────────────

    private List<MemberSkillSummaryDTO> buildMemberSummaries(
            List<User> team,
            Map<Long, Map<Long, ProficiencyLevel>> memberSkillMap,
            Map<String, Map<Long, ProficiencyLevel>> roleReqMap) {

        List<MemberSkillSummaryDTO> list = new ArrayList<>();

        for (User u : team) {
            Map<Long, ProficiencyLevel> mySkills = memberSkillMap.getOrDefault(u.getId(), Map.of());
            Map<Long, ProficiencyLevel> required  = u.getJobTitle() != null
                    ? roleReqMap.getOrDefault(u.getJobTitle(), Map.of()) : Map.of();

            int met = 0, missing = 0;
            List<String> topGaps = new ArrayList<>();

            for (Map.Entry<Long, ProficiencyLevel> req : required.entrySet()) {
                ProficiencyLevel acquired = mySkills.get(req.getKey());
                if (acquired != null && PROF_ORDER.get(acquired) >= PROF_ORDER.get(req.getValue())) {
                    met++;
                } else {
                    missing++;
                    if (topGaps.size() < 3) {
                        skillRepo.findById(req.getKey()).map(Skill::getName).ifPresent(topGaps::add);
                    }
                }
            }

            double readiness = required.isEmpty() ? 100.0 : (met * 100.0) / required.size();

            long completed = enrollmentRepo.findByUserId(u.getId()).stream()
                    .filter(e -> e.getStatus() == EnrollmentStatus.COMPLETED).count();
            long certs = certRepo.countActiveByUserId(u.getId());

            list.add(MemberSkillSummaryDTO.builder()
                    .userId(u.getId())
                    .fullName(u.getFullName())
                    .jobTitle(u.getJobTitle())
                    .location(u.getLocation())
                    .orgUnit(u.getOrgUnit())
                    .tenureMonths(tenureMonths(u))
                    .totalSkills(mySkills.size())
                    .requiredSkillsMet(met)
                    .requiredSkillsMissing(missing)
                    .skillReadinessPercent(round1(readiness))
                    .completedCourses((int) completed)
                    .activeCertifications(certs)
                    .topGaps(topGaps)
                    .build());
        }

        list.sort(Comparator.comparingDouble(MemberSkillSummaryDTO::getSkillReadinessPercent));
        return list;
    }

    // ── AC3: Gap clusters + suggested learning ──────────────────────────────

    private List<GapClusterDTO> buildGapClusters(
            List<User> team,
            Map<Long, Map<Long, ProficiencyLevel>> memberSkillMap,
            Map<String, Map<Long, ProficiencyLevel>> roleReqMap,
            List<Skill> skills) {

        // skillId → list of members who are missing it
        Map<Long, List<User>> skillMissingMap = new LinkedHashMap<>();

        for (Skill skill : skills) {
            for (User u : team) {
                Map<Long, ProficiencyLevel> required = u.getJobTitle() != null
                        ? roleReqMap.getOrDefault(u.getJobTitle(), Map.of()) : Map.of();
                if (!required.containsKey(skill.getId())) continue; // not required for this member

                ProficiencyLevel reqLevel  = required.get(skill.getId());
                ProficiencyLevel acquired  = memberSkillMap
                        .getOrDefault(u.getId(), Map.of()).get(skill.getId());

                boolean isGap = acquired == null
                        || PROF_ORDER.get(acquired) < PROF_ORDER.get(reqLevel);
                if (isGap) {
                    skillMissingMap.computeIfAbsent(skill.getId(), k -> new ArrayList<>()).add(u);
                }
            }
        }

        List<GapClusterDTO> clusters = new ArrayList<>();

        for (Map.Entry<Long, List<User>> entry : skillMissingMap.entrySet()) {
            if (entry.getValue().isEmpty()) continue;

            Skill skill = skillRepo.findById(entry.getKey()).orElse(null);
            if (skill == null) continue;

            List<User> affected = entry.getValue();
            int affectedCount = affected.size();
            String severity = affectedCount > team.size() / 2 ? "HIGH"
                    : affectedCount > team.size() / 4 ? "MEDIUM" : "LOW";

            List<String> names = affected.stream()
                    .map(User::getFullName).collect(Collectors.toList());

            // AC3: Find courses that teach this skill
            List<SuggestedCourseDTO> suggested = findSuggestedCourses(skill);

            clusters.add(GapClusterDTO.builder()
                    .skillId(skill.getId())
                    .skillName(skill.getName())
                    .skillCategory(skill.getCategory())
                    .affectedMemberCount(affectedCount)
                    .affectedMembers(names)
                    .severity(severity)
                    .suggestedCourses(suggested)
                    .build());
        }

        // Sort by affected count descending — most critical clusters first
        clusters.sort(Comparator.comparingInt(GapClusterDTO::getAffectedMemberCount).reversed());
        return clusters;
    }

    /**
     * AC3: Find published courses that teach a given skill.
     * Returns up to 3 best-rated courses.
     */
    private List<SuggestedCourseDTO> findSuggestedCourses(Skill skill) {
        return courseRepo.findBySkillIdAndStatus(skill.getId(), CourseStatus.PUBLISHED)
                .stream()
                .sorted(Comparator.comparingDouble(
                        (Course c) -> c.getRating() != null ? c.getRating() : 0.0).reversed())
                .limit(3)
                .map(c -> SuggestedCourseDTO.builder()
                        .courseId(c.getId())
                        .courseTitle(c.getTitle())
                        .category(c.getCategory())
                        .modality(c.getModality())
                        .durationHours(c.getDurationHours())
                        .rating(c.getRating() != null ? c.getRating() : 0.0)
                        .reason("Covers " + skill.getName() + " — needed by "
                                + "your team members to meet role requirements")
                        .build())
                .collect(Collectors.toList());
    }

    // ── Data loading helpers ────────────────────────────────────────────────

    private Set<Long> collectRelevantSkillIds(List<User> team) {
        Set<Long> ids = new LinkedHashSet<>();
        // Required skills from each member's role
        for (User u : team) {
            if (u.getJobTitle() != null) {
                ids.addAll(roleSkillRepo.findSkillIdsByRoleName(u.getJobTitle()));
            }
            // Acquired skills of the member
            ids.addAll(userSkillRepo.findSkillIdsByUserId(u.getId()));
        }
        return ids;
    }

    private Map<Long, Map<Long, ProficiencyLevel>> buildMemberSkillMap(List<User> team) {
        Map<Long, Map<Long, ProficiencyLevel>> map = new HashMap<>();
        for (User u : team) {
            Map<Long, ProficiencyLevel> skillMap = new HashMap<>();
            userSkillRepo.findByUserId(u.getId())
                    .forEach(us -> skillMap.put(us.getSkill().getId(), us.getProficiencyLevel()));
            map.put(u.getId(), skillMap);
        }
        return map;
    }

    private Map<String, Map<Long, ProficiencyLevel>> buildRoleRequirementMap(
            List<User> team, Set<Long> skillIds) {
        Set<String> roles = team.stream()
                .map(User::getJobTitle)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, Map<Long, ProficiencyLevel>> map = new HashMap<>();
        for (String role : roles) {
            Map<Long, ProficiencyLevel> reqs = new HashMap<>();
            roleSkillRepo.findByRoleName(role)
                    .forEach(rs -> reqs.put(rs.getSkill().getId(), rs.getRequiredLevel()));
            map.put(role, reqs);
        }
        return map;
    }

    // ── AC2: Tenure ────────────────────────────────────────────────────────

    private int tenureMonths(User u) {
        if (u.getCreatedAt() == null) return 0;
        return (int) ChronoUnit.MONTHS.between(u.getCreatedAt(), LocalDateTime.now());
    }

    private boolean matchesTenureBand(User u, String band) {
        int months = tenureMonths(u);
        return switch (band) {
            case "<1y"  -> months < 12;
            case "1-3y" -> months >= 12 && months < 36;
            case "3-5y" -> months >= 36 && months < 60;
            case "5y+"  -> months >= 60;
            default     -> true;
        };
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private TeamSkillsDashboardDTO emptyDashboard(String location, String orgUnit, String tenure) {
        return TeamSkillsDashboardDTO.builder()
                .appliedFilters(TeamFilterDTO.builder()
                        .location(location).project(orgUnit).tenureBand(tenure).build())
                .teamSize(0)
                .overallSkillReadinessPercent(0)
                .totalSkillGaps(0)
                .membersWithCriticalGaps(0)
                .memberHeaders(List.of())
                .heatmapRows(List.of())
                .memberSummaries(List.of())
                .gapClusters(List.of())
                .build();
    }

    private double round1(double d) {
        return Math.round(d * 10.0) / 10.0;
    }
}
