package com.elco.repository;

import com.elco.entity.QuizAttempt;
import com.elco.entity.enums.AttemptStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, Long> {

    List<QuizAttempt> findByUserIdAndQuizId(Long userId, Long quizId);

    long countByUserIdAndQuizId(Long userId, Long quizId);

    Optional<QuizAttempt> findByUserIdAndQuizIdAndStatus(
            Long userId, Long quizId, AttemptStatus status);

    Page<QuizAttempt> findByQuizId(Long quizId, Pageable pageable);

    Page<QuizAttempt> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT a FROM QuizAttempt a WHERE a.quiz.id = :quizId AND a.hasIncident = true")
    List<QuizAttempt> findFlaggedByQuizId(@Param("quizId") Long quizId);

    @Query("SELECT a FROM QuizAttempt a WHERE a.hasIncident = true ORDER BY a.submittedAt DESC")
    Page<QuizAttempt> findAllFlagged(Pageable pageable);

    @Query("SELECT AVG(a.scorePercent) FROM QuizAttempt a WHERE a.quiz.id = :quizId AND a.status = :status")
    Double avgScoreByQuizId(@Param("quizId") Long quizId, @Param("status") AttemptStatus status);

    @Query("SELECT COUNT(a) FROM QuizAttempt a WHERE a.quiz.id = :quizId AND a.passed = true")
    long countPassedByQuizId(@Param("quizId") Long quizId);

    /*
     * FIX: Use Spring Data method-name queries instead of JPQL string enum literals.
     * JPQL @Query("... WHERE a.status = 'GRADED'") fails on H2 because the string
     * 'GRADED' is not auto-coerced to the enum — H2 does a strict type check.
     * Spring Data derived methods (countByStatus) use a bind parameter internally
     * which works on all databases including H2.
     */
    long countByStatus(AttemptStatus status);

    long countByHasIncidentTrue();

    // Convenience wrappers used by AssessmentService.getSummary()
    default long countGraded()      { return countByStatus(AttemptStatus.GRADED); }
    default long countFlagged()     { return countByHasIncidentTrue(); }
    default long countInvalidated() { return countByStatus(AttemptStatus.INVALIDATED); }
}
