package com.elco.repository;

import com.elco.entity.Quiz;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QuizRepository extends JpaRepository<Quiz, Long> {
    List<Quiz> findByCourseIdAndActiveTrue(Long courseId);
    Page<Quiz> findByActiveTrue(Pageable pageable);
    Optional<Quiz> findByIdAndActiveTrue(Long id);

    @Query("SELECT COUNT(q) FROM Question q WHERE q.quiz.id = :quizId AND q.active = true")
    int countActiveQuestions(@Param("quizId") Long quizId);
}
