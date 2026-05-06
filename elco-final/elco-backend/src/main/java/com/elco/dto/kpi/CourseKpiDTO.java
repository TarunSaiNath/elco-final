package com.elco.dto.kpi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseKpiDTO {
    private Long courseId;
    private String courseTitle;
    private long enrollmentCount;
    private long completionCount;
    private double completionRate;
}
