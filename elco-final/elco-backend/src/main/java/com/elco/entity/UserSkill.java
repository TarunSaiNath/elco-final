package com.elco.entity;

import com.elco.entity.enums.ProficiencyLevel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(
    name = "user_skills",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_user_skill",
        columnNames = {"user_id", "skill_id"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class UserSkill extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(name = "proficiency_level", nullable = false, length = 20)
    private ProficiencyLevel proficiencyLevel;

    @Column(name = "acquired_date")
    private LocalDate acquiredDate;

    @Column(name = "validated")
    private boolean validated = false;
}
