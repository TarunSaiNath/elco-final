package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.skill.AddSkillRequest;
import com.elco.dto.skill.SkillDTO;
import com.elco.dto.skill.SkillGapDTO;
import com.elco.security.UserPrincipal;
import com.elco.service.SkillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
@Tag(name = "Skills", description = "Skill management and gap analysis (US09)")
@SecurityRequirement(name = "bearerAuth")
public class SkillController {

    private final SkillService skillService;

    @GetMapping
    @Operation(summary = "Get all available skills")
    public ResponseEntity<ApiResponse<List<SkillDTO>>> getAllSkills() {
        return ResponseEntity.ok(ApiResponse.success(skillService.getAllSkills()));
    }

    @GetMapping("/my")
    @Operation(summary = "Get my skills")
    public ResponseEntity<ApiResponse<List<SkillDTO>>> getMySkills(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(skillService.getUserSkills(principal.getId())));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get skills for a user")
    public ResponseEntity<ApiResponse<List<SkillDTO>>> getUserSkills(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.success(skillService.getUserSkills(userId)));
    }

    @PostMapping("/my")
    @Operation(summary = "Add a skill to my profile")
    public ResponseEntity<ApiResponse<SkillDTO>> addMySkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddSkillRequest req) {
        return ResponseEntity.ok(ApiResponse.success("Skill added",
                skillService.addUserSkill(principal.getId(), req)));
    }

    @GetMapping("/gap")
    @Operation(summary = "Get my skill gap analysis (US09)")
    public ResponseEntity<ApiResponse<SkillGapDTO>> getMySkillGap(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                skillService.getSkillGap(principal.getId())));
    }

    @GetMapping("/gap/user/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN')")
    @Operation(summary = "Get skill gap analysis for a specific user (Admin)")
    public ResponseEntity<ApiResponse<SkillGapDTO>> getUserSkillGap(@PathVariable Long userId) {
        return ResponseEntity.ok(ApiResponse.success(skillService.getSkillGap(userId)));
    }

    @PostMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a new skill (Admin)")
    public ResponseEntity<ApiResponse<Object>> createSkill(@RequestBody Map<String, String> req) {
        var skill = skillService.createSkill(req.get("name"), req.get("category"), req.get("description"));
        return ResponseEntity.ok(ApiResponse.success("Skill created",
                Map.of("id", skill.getId(), "name", skill.getName())));
    }
}
