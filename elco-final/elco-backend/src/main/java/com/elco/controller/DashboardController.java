package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.dashboard.DashboardDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Learner and team dashboard (US10)")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/my")
    @Operation(summary = "Get my dashboard (US10)")
    public ResponseEntity<ApiResponse<DashboardDTO>> getMyDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getDashboard(principal.getId())));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get dashboard for a specific user (Admin / Manager)")
    public ResponseEntity<ApiResponse<DashboardDTO>> getUserDashboard(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.success(dashboardService.getDashboard(userId)));
    }
}
