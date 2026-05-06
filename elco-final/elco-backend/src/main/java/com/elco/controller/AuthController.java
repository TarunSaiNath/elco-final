package com.elco.controller;

import com.elco.common.ApiResponse;
import com.elco.dto.auth.LoginRequest;
import com.elco.dto.auth.LoginResponse;
import com.elco.dto.auth.RegisterRequest;
import com.elco.entity.User;
import com.elco.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Login and registration endpoints")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "User login", description = "Authenticate and receive JWT token")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest req) {
        LoginResponse response = authService.login(req);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

    @PostMapping("/register")
    @Operation(summary = "Register new user")
    public ResponseEntity<ApiResponse<String>> register(@Valid @RequestBody RegisterRequest req) {
        User user = authService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("User registered successfully",
                        "User ID: " + user.getId()));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user info")
    public ResponseEntity<ApiResponse<Object>> getCurrentUser() {
        var principal = authService.getCurrentUser();
        var info = new java.util.HashMap<String, Object>();
        info.put("id", principal.getId());
        info.put("username", principal.getUsername());
        info.put("email", principal.getEmail());
        info.put("roles", principal.getAuthorities().stream()
                .map(a -> a.getAuthority()).toList());
        return ResponseEntity.ok(ApiResponse.success(info));
    }
}
