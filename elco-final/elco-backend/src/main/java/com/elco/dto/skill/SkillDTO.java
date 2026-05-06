package com.elco.dto.skill;

import com.elco.entity.enums.ProficiencyLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillDTO {

    private Long id;
    private String name;
    private String category;
    private String description;
    private ProficiencyLevel userProficiency;
    private ProficiencyLevel requiredLevel;
}
