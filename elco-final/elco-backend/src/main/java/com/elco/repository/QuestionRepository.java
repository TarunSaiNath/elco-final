package com.elco.repository;

import com.elco.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByQuizIdAndActiveTrue(Long quizId);

    /**
     * FIX: Removed ORDER BY FUNCTION('RAND') — H2 does not support this JPQL function.
     * Random selection is now done in Java (Collections.shuffle) in AssessmentService.
     * This query simply returns all active questions; the service shuffles and slices.
     */
    @Query("SELECT q FROM Question q WHERE q.quiz.id = :quizId AND q.active = true")
    List<Question> findRandomByQuizId(@Param("quizId") Long quizId);
}
