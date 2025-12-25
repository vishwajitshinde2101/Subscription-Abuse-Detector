package com.saas.abusedetector.domain.repository;

import com.saas.abusedetector.domain.model.LoginSession;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoginSessionRepository extends JpaRepository<LoginSession, Long> {

    Optional<LoginSession> findBySessionId(UUID sessionId);

    @Query("SELECT ls FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedOutAt IS NULL ORDER BY ls.loggedInAt DESC")
    List<LoginSession> findActiveByUserId(@Param("userId") Long userId);

    @Query("SELECT ls FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedOutAt IS NULL ORDER BY ls.loggedInAt ASC")
    List<LoginSession> findActiveByUserIdOrderByLoggedInAtAsc(@Param("userId") Long userId);

    @Query("SELECT ls FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedInAt >= :since ORDER BY ls.loggedInAt DESC")
    List<LoginSession> findByUserIdAndLoggedInAtAfter(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT ls FROM LoginSession ls WHERE ls.userId = :userId ORDER BY ls.loggedInAt DESC")
    List<LoginSession> findByUserIdOrderByLoggedInAtDesc(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT COUNT(ls) FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedOutAt IS NULL")
    int countActiveSessionsByUserId(@Param("userId") Long userId);

    @Query("SELECT DISTINCT ls.deviceId FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedInAt >= :since")
    List<String> findUniqueDeviceIdsByUserIdAndSince(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT DISTINCT ls.ipAddress FROM LoginSession ls WHERE ls.userId = :userId AND ls.loggedInAt >= :since")
    List<String> findUniqueIpAddressesByUserIdAndSince(@Param("userId") Long userId, @Param("since") Instant since);
}
