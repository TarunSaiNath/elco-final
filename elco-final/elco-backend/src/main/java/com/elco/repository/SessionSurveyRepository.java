package com.elco.repository;

import com.elco.entity.SessionSurvey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SessionSurveyRepository extends JpaRepository<SessionSurvey, Long> {

    List<SessionSurvey> findBySessionId(Long sessionId);

    Optional<SessionSurvey> findBySurveyToken(String token);

    boolean existsBySessionIdAndRespondentId(Long sessionId, Long respondentId);

    @Query("SELECT AVG(s.overallRating) FROM SessionSurvey s WHERE s.session.id = :sessionId")
    Double avgOverallRatingBySession(@Param("sessionId") Long sessionId);

    @Query("SELECT COUNT(s) FROM SessionSurvey s WHERE s.session.id = :sessionId")
    int countBySessionId(@Param("sessionId") Long sessionId);
}
