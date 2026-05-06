package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.kpi.*;
import com.elco.dto.kpi.KpiTrendDTOs.*;
import com.elco.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/kpi")
@RequiredArgsConstructor
@Tag(name = "KPI & Reporting", description = "US13 + US14 — KPI snapshot, time-series trends, scheduled email reports, ROI")
@SecurityRequirement(name = "bearerAuth")
public class KpiController {

    private final KpiService              kpiService;
    private final KpiTrendService         kpiTrendService;
    private final RoiService              roiService;
    private final ScheduledReportService  scheduledReportService;

    // ── Snapshot ──────────────────────────────────────────────────────────────
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Platform KPI snapshot (US13)")
    public ResponseEntity<ApiResponse<KpiDTO>> getKpis() {
        return ResponseEntity.ok(ApiResponse.success(kpiService.getKpis()));
    }

    // ── US13 AC1: Time-series trend ───────────────────────────────────────────
    @GetMapping("/trend")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
        summary = "Monthly KPI time-series with targets & variance (US13 AC1)",
        description = "Returns 12-month series for enrollments, completions, certifications and " +
                      "spend — each point has actual, target, variance, variancePct. " +
                      "Also returns segmentation by dept, category, and role."
    )
    public ResponseEntity<ApiResponse<KpiTrendDTO>> getTrend(
            @RequestParam(defaultValue = "0") int year) {
        if (year == 0) year = LocalDate.now().getYear();
        return ResponseEntity.ok(ApiResponse.success(kpiTrendService.getTrend(year)));
    }

    // ── US13 AC2: On-demand CSV download ──────────────────────────────────────
    @GetMapping("/export/csv")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Download full KPI CSV report (US13 AC2)")
    public ResponseEntity<byte[]> downloadCsv(
            @RequestParam(defaultValue = "0") int year) {
        if (year == 0) year = LocalDate.now().getYear();
        byte[] bytes = kpiTrendService.generateCsvReport(year)
                .getBytes(StandardCharsets.UTF_8);
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        h.setContentDisposition(ContentDisposition.attachment()
                .filename("elco-kpi-" + year + ".csv").build());
        h.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, h, HttpStatus.OK);
    }

    // ── US13 AC2: Scheduled report management ─────────────────────────────────
    @GetMapping("/reports")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all scheduled report configs (US13 AC2)")
    public ResponseEntity<ApiResponse<List<ScheduledReportConfigDTO>>> listReports() {
        return ResponseEntity.ok(ApiResponse.success(scheduledReportService.getAll()));
    }

    @PostMapping("/reports")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a scheduled KPI email report (US13 AC2)",
               description = "schedule: WEEKLY | MONTHLY. Sends CSV attachment to recipientEmail.")
    public ResponseEntity<ApiResponse<ScheduledReportConfigDTO>> createReport(
            @RequestBody CreateReportConfigRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Report schedule created",
                        scheduledReportService.create(req)));
    }

    @PutMapping("/reports/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Toggle a scheduled report on/off (US13 AC2)")
    public ResponseEntity<ApiResponse<ScheduledReportConfigDTO>> toggleReport(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Toggled",
                scheduledReportService.toggle(id)));
    }

    @DeleteMapping("/reports/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a scheduled report (US13 AC2)")
    public ResponseEntity<ApiResponse<Void>> deleteReport(@PathVariable Long id) {
        scheduledReportService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Deleted", null));
    }

    @PostMapping("/reports/{id}/send-now")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Send a KPI report immediately (US13 AC2)")
    public ResponseEntity<ApiResponse<Void>> sendNow(@PathVariable Long id) {
        scheduledReportService.sendNow(id);
        return ResponseEntity.ok(ApiResponse.success("Report sent", null));
    }

    // ── US14 AC3: ROI ─────────────────────────────────────────────────────────
    @GetMapping("/roi")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Portfolio ROI summary (US14 AC3)")
    public ResponseEntity<ApiResponse<RoiSummaryDTO>> getRoiSummary(
            @RequestParam(defaultValue = "0") int year) {
        if (year == 0) year = LocalDate.now().getYear();
        return ResponseEntity.ok(ApiResponse.success(roiService.getRoiSummary(year)));
    }

    @GetMapping("/roi/course/{courseId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Single-course ROI (US14 AC3)")
    public ResponseEntity<ApiResponse<CourseRoiDTO>> getCourseRoi(
            @PathVariable Long courseId,
            @RequestParam(defaultValue = "0") int year) {
        if (year == 0) year = LocalDate.now().getYear();
        CourseRoiDTO dto = roiService.getCourseRoi(courseId, year);
        if (dto == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(ApiResponse.success(dto));
    }
}
