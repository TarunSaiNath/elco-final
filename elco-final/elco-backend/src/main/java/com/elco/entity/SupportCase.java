package com.elco.entity;
import com.elco.entity.enums.CaseStatus;
import com.elco.entity.enums.Priority;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "support_cases")
@Getter @Setter @NoArgsConstructor
public class SupportCase extends BaseEntity {
    @Column(name = "case_number", unique = true, length = 50)
    private String caseNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(name = "title", nullable = false, length = 200)
    private String title;
    @Column(name = "description", nullable = false, length = 2000)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CaseStatus status = CaseStatus.OPEN;
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private Priority priority = Priority.MEDIUM;
    @Column(name = "category", length = 100)
    private String category;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_id")
    private User assignedTo;
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;
    @Column(name = "sla_deadline")
    private LocalDateTime slaDeadline;
    @Column(name = "sla_breached")
    private boolean slaBreached = false;
    @OneToMany(mappedBy = "supportCase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<CaseComment> comments = new ArrayList<>();
}
