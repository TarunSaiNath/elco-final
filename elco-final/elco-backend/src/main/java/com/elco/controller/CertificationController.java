package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.common.PagedResponse;
import com.elco.dto.certification.BulkCertificationResult;
import com.elco.dto.certification.CertificationDTO;
import com.elco.entity.enums.CertificationStatus;
import com.elco.security.UserPrincipal;
import com.elco.service.CertificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/certifications")
@RequiredArgsConstructor
@Tag(name = "Certifications", description = "Certification tracking and renewal (US04)")
@SecurityRequirement(name = "bearerAuth")
public class CertificationController {

    private final CertificationService certificationService;

    @GetMapping("/my")
    @Operation(summary = "Get my certifications")
    public ResponseEntity<ApiResponse<PagedResponse<CertificationDTO>>> getMyCertifications(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (principal == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("Authentication required"));
        }
        return ResponseEntity.ok(ApiResponse.success(
                certificationService.getUserCertifications(principal.getId(), page, size)));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Get certifications for a specific user")
    public ResponseEntity<ApiResponse<PagedResponse<CertificationDTO>>> getUserCertifications(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                certificationService.getUserCertifications(userId, page, size)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Get all certifications")
    public ResponseEntity<ApiResponse<PagedResponse<CertificationDTO>>> getAllCertifications(
            @RequestParam(required = false) CertificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                certificationService.getAllCertifications(status, page, size)));
    }

    @GetMapping("/expiring-soon")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE', 'MANAGER')")
    @Operation(summary = "Get certifications expiring soon")
    public ResponseEntity<ApiResponse<List<CertificationDTO>>> getExpiringSoon(
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(ApiResponse.success(certificationService.getExpiringSoon(days)));
    }

    @PutMapping("/{id}/renew")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Renew a certification")
    public ResponseEntity<ApiResponse<CertificationDTO>> renewCertification(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                "Certification renewed", certificationService.renewCertification(id)));
    }

    @GetMapping("/verify/{certNumber}")
    @Operation(summary = "Verify a certificate number")
    public ResponseEntity<ApiResponse<CertificationDTO>> verify(@PathVariable String certNumber) {
        return ResponseEntity.ok(ApiResponse.success(
                certificationService.getCertificationByNumber(certNumber)));
    }

    @PostMapping(value = "/bulk-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Bulk upload historical certifications")
    public ResponseEntity<ApiResponse<BulkCertificationResult>> bulkUpload(
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(ApiResponse.success(
                "Bulk certification upload processed", certificationService.bulkUpload(file)));
    }

    @GetMapping("/bulk-upload/template")
    @PreAuthorize("hasAnyRole('ADMIN', 'COMPLIANCE')")
    @Operation(summary = "Download the bulk certification CSV template")
    public ResponseEntity<ByteArrayResource> downloadTemplate() {
        String csv = "email,courseId,issuedDate,expiryDate,score,certNumber,issuer,status\n"
                + "learner1@elco.com,1,2026-01-15,2028-01-15,88,,ELCO Learning Platform,ACTIVE\n";
        ByteArrayResource resource = new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8));

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=certification-upload-template.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .contentLength(resource.contentLength())
                .body(resource);
    }
}
