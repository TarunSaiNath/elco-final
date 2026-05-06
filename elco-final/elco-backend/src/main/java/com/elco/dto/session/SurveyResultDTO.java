package com.elco.dto.session;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyResultDTO {
    private Long sessionId;
    private String sessionTitle;
    private int responseCount;
    private double avgOverallRating;
    private double avgContentRating;
    private double avgInstructorRating;
    private double avgPaceRating;
    private long wouldRecommendCount;
    private List<String> openFeedbacks;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SurveyResponseDTO {
        private Long id;
        private Long userId;
        private String userName;
        private int overallRating;
        private Integer contentRating;
        private Integer instructorRating;
        private Integer paceRating;
        private Boolean wouldRecommend;
        private String openFeedback;
        private LocalDateTime submittedAt;
    }
}
