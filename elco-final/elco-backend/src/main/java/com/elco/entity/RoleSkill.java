package com.elco.entity;

import com.elco.entity.enums.ProficiencyLevel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "role_skills",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_role_skill",
        columnNames = {"role_name", "skill_id"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class RoleSkill extends BaseEntity {

    @Column(name = "role_name", nullable = false, length = 100)
    private String roleName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_level", nullable = false, length = 20)
    private ProficiencyLevel requiredLevel;
}
