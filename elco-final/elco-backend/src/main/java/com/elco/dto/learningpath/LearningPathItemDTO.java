package com.elco.dto.learningpath;

import com.elco.dto.course.CourseDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LearningPathItemDTO {

    private Long id;
    private int orderIndex;
    private boolean mandatory;
    private CourseDTO course;
}
