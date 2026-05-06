package com.elco.dto.skill;

import com.elco.dto.course.CourseDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillGapDTO {

    private Long userId;
    private String userName;
    private String jobTitle;
    private List<SkillDTO> acquiredSkills;
    private List<SkillDTO> missingSkills;
    private List<SkillDTO> partialSkills;
    private List<CourseDTO> recommendedCourses;
    private int totalRequired;
    private int totalAcquired;
    private int gapCount;
    private double completionPercentage;
}
