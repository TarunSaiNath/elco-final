package com.elco.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Entity
@Table(name = "cost_attributions")
@Getter @Setter @NoArgsConstructor
public class CostAttribution extends BaseEntity {
    @Column(name = "department", nullable = false, length = 100)
    private String department;
    @Column(name = "cost_center", length = 50)
    private String costCenter;
    @Column(name = "project_code", length = 50)
    private String projectCode;
    @Column(name = "course_id")
    private Long courseId;
    @Column(name = "session_id")
    private Long sessionId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal cost;
    @Column(name = "report_year", nullable = false)
    private int year;
    @Column(name = "report_month", nullable = false)
    private int month;
    @Column(name = "description", length = 500)
    private String description;
}
