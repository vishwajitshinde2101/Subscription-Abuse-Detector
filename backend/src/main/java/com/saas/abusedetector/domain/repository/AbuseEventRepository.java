package com.saas.abusedetector.domain.repository;

import com.saas.abusedetector.domain.model.AbuseEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AbuseEventRepository extends JpaRepository<AbuseEvent, Long> {

    @Query("SELECT ae FROM AbuseEvent ae WHERE ae.userId = :userId ORDER BY ae.createdAt DESC")
    List<AbuseEvent> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT ae FROM AbuseEvent ae WHERE ae.userId = :userId AND ae.createdAt >= :since ORDER BY ae.createdAt DESC")
    List<AbuseEvent> findByUserIdAndCreatedAtAfter(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT ae FROM AbuseEvent ae WHERE ae.severity IN ('HIGH', 'CRITICAL') ORDER BY ae.createdAt DESC")
    List<AbuseEvent> findHighSeverityEvents(Pageable pageable);

    @Query("SELECT COUNT(ae) FROM AbuseEvent ae WHERE ae.userId = :userId AND ae.createdAt >= :since")
    int countByUserIdAndCreatedAtAfter(@Param("userId") Long userId, @Param("since") Instant since);
}
