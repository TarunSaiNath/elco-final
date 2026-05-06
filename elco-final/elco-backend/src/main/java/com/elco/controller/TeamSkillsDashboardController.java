package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.dashboard.TeamSkillsDashboardDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.TeamSkillsDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/team-skills")
@RequiredArgsConstructor
@Tag(name = "Team Skills Dashboard", description = "US10 — Skills heatmap, filters, gap clusters")
@SecurityRequirement(name = "bearerAuth")
public class TeamSkillsDashboardController {

    private final TeamSkillsDashboardService teamSkillsService;

    /**
     * US10 AC1+AC2+AC3: Full team skills dashboard.
     *
     * AC1 — Returns heatmapRows (skill × proficiency per member) + memberHeaders + memberSummaries
     * AC2 — Optional filters: location, project (orgUnit), tenureBand (<1y / 1-3y / 3-5y / 5y+)
     * AC3 — Returns gapClusters with suggestedCourses per cluster
     */
    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(
        summary = "Team skills dashboard — heatmap, filters and gap clusters (US10)",
        description = "AC1: Returns skills × proficiency heatmap for every team member. " +
                      "AC2: Optionally filter by location, project/orgUnit, tenure band. " +
                      "AC3: Returns gap clusters shared across members, each with up to 3 suggested courses."
    )
    public ResponseEntity<ApiResponse<TeamSkillsDashboardDTO>> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal,
            @Parameter(description = "Filter by team member location (e.g. 'HQ', 'NYC')")
            @RequestParam(required = false) String location,
            @Parameter(description = "Filter by project / org unit (e.g. 'Operations', 'Technology')")
            @RequestParam(required = false) String project,
            @Parameter(description = "Filter by tenure band: <1y | 1-3y | 3-5y | 5y+")
            @RequestParam(required = false) String tenureBand) {

        TeamSkillsDashboardDTO dashboard =
                teamSkillsService.getDashboard(principal.getId(), location, project, tenureBand);
        return ResponseEntity.ok(ApiResponse.success(dashboard));
    }

    /**
     * US10 AC2: Admin can view any manager's team dashboard.
     */
    @GetMapping("/dashboard/manager/{managerId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Team skills dashboard for a specific manager — admin view (US10 AC2)")
    public ResponseEntity<ApiResponse<TeamSkillsDashboardDTO>> getDashboardForManager(
            @PathVariable Long managerId,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String project,
            @RequestParam(required = false) String tenureBand) {

        TeamSkillsDashboardDTO dashboard =
                teamSkillsService.getDashboard(managerId, location, project, tenureBand);
        return ResponseEntity.ok(ApiResponse.success(dashboard));
    }

    /**
     * US10 AC2: Get available filter options for this manager's team.
     * Returns distinct locations, projects, and tenure bands.
     */
    @GetMapping("/filters")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Get filter options for the team (US10 AC2)")
    public ResponseEntity<ApiResponse<Map<String, List<String>>>> getFilterOptions(
            @AuthenticationPrincipal UserPrincipal principal) {
        Map<String, List<String>> opts = teamSkillsService.getFilterOptions(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(opts));
    }
}
