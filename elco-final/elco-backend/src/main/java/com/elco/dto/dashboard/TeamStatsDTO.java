package com.elco.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamStatsDTO {

    private int teamSize;
    private long teamEnrollments;
    private long teamCompletions;
    private long teamCertifications;
    private double teamCompletionRate;
    private double teamCertificationRate;
}
