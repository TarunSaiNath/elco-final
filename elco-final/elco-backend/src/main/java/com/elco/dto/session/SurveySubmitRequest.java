package com.elco.dto.session;

import lombok.Data;

@Data
public class SurveySubmitRequest {
    private String surveyToken;
    private int overallRating;
    private Integer contentRating;
    private Integer instructorRating;
    private Integer paceRating;
    private Boolean wouldRecommend;
    private String openFeedback;
}
