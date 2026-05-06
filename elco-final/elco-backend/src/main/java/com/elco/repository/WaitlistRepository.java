package com.elco.repository;

import com.elco.entity.Waitlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WaitlistRepository extends JpaRepository<Waitlist, Long> {

    Optional<Waitlist> findByUserIdAndSessionId(Long userId, Long sessionId);

    boolean existsByUserIdAndSessionId(Long userId, Long sessionId);

    List<Waitlist> findBySessionIdOrderByPositionAsc(Long sessionId);

    @Query("SELECT MAX(w.position) FROM Waitlist w WHERE w.session.id = :sessionId")
    Optional<Integer> findMaxPositionBySessionId(@Param("sessionId") Long sessionId);

    long countBySessionId(Long sessionId);

    void deleteByUserIdAndSessionId(Long userId, Long sessionId);
}
