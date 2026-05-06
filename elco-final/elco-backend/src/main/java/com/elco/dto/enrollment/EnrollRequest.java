package com.elco.dto.enrollment;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class EnrollRequest {

    @NotNull(message = "Session ID is required")
    private Long sessionId;

    private Long userId;
}
