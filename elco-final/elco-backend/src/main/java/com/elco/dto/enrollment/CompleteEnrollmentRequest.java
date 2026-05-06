package com.elco.dto.enrollment;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class CompleteEnrollmentRequest {

    @Min(value = 0, message = "Score must be 0-100")
    @Max(value = 100, message = "Score must be 0-100")
    private Integer completionScore;

    private String feedback;
}
