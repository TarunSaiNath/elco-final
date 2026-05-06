package com.elco.dto.dashboard;

import com.elco.entity.enums.ProficiencyLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * US10: Full team skills dashboard DTO.
 * AC1 — Skills × proficiency heatmap with drill-downs
 * AC2 — Filter by project, location, tenure
 * AC3 — Suggested learning assignments per gap cluster
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamSkillsDashboardDTO {

    // ── Filter metadata ────────────────────────────────────────────────────
    /** Filters that were applied to produce this result. */
    private TeamFilterDTO appliedFilters;

    // ── Team overview ──────────────────────────────────────────────────────
    private int teamSize;
    private double overallSkillReadinessPercent;
    private long totalSkillGaps;
    private long membersWithCriticalGaps;   // members with >3 missing skills

    // ── AC1: Skills × Proficiency Heatmap ─────────────────────────────────
    /**
     * One row per skill; each row contains per-member proficiency.
     * Null proficiency = skill not acquired by that member.
     */
    private List<SkillHeatmapRowDTO> heatmapRows;

    /** Distinct member identifiers (same order as heatmap columns). */
    private List<HeatmapMemberHeaderDTO> memberHeaders;

    // ── AC2: Aggregate stats (filter-aware) ───────────────────────────────
    private List<MemberSkillSummaryDTO> memberSummaries;

    // ── AC3: Gap clusters + suggested learning ───────────────────────────
    /**
     * Groups skill gaps shared across multiple team members into clusters.
     * Each cluster carries 1-3 suggested course recommendations.
     */
    private List<GapClusterDTO> gapClusters;

    // ─── Inner DTOs ────────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TeamFilterDTO {
        private String location;      // filter by User.location
        private String project;       // filter by User.orgUnit (maps to project/org unit)
        private String tenureBand;    // "<1y" | "1-3y" | "3-5y" | "5y+"
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class HeatmapMemberHeaderDTO {
        private Long userId;
        private String fullName;
        private String jobTitle;
        private String location;
        private String orgUnit;
        /** Months since account creation — used as proxy for tenure. */
        private int tenureMonths;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SkillHeatmapRowDTO {
        private Long skillId;
        private String skillName;
        private String skillCategory;
        /**
         * One entry per member (same order as memberHeaders).
         * Null = skill not acquired; value = proficiency level.
         */
        private List<ProficiencyLevel> proficiencies;
        /**
         * Required proficiency for the team's dominant job title role.
         * Null if not required by any role.
         */
        private ProficiencyLevel requiredLevel;
        /** Count of members who have this skill at or above required level. */
        private int metCount;
        /** Count of members missing this skill entirely. */
        private int missingCount;
        /** Count of members with skill but below required level. */
        private int belowRequiredCount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MemberSkillSummaryDTO {
        private Long userId;
        private String fullName;
        private String jobTitle;
        private String location;
        private String orgUnit;
        private int tenureMonths;
        private int totalSkills;
        private int requiredSkillsMet;
        private int requiredSkillsMissing;
        private double skillReadinessPercent;
        private int completedCourses;
        private long activeCertifications;
        /** Top 3 missing skills for this member. */
        private List<String> topGaps;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class GapClusterDTO {
        private Long skillId;
        private String skillName;
        private String skillCategory;
        /** Number of team members who share this gap. */
        private int affectedMemberCount;
        /** Names of affected members. */
        private List<String> affectedMembers;
        /** Severity: HIGH (>50% of team), MEDIUM (25-50%), LOW (<25%). */
        private String severity;
        /** Suggested courses to close this gap cluster. */
        private List<SuggestedCourseDTO> suggestedCourses;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SuggestedCourseDTO {
        private Long courseId;
        private String courseTitle;
        private String category;
        private String modality;
        private int durationHours;
        private double rating;
        /** Reason why this course is suggested for this cluster. */
        private String reason;
    }
}
