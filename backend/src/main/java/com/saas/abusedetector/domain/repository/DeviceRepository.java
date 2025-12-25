package com.saas.abusedetector.domain.repository;

import com.saas.abusedetector.domain.model.Device;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceRepository extends JpaRepository<Device, Long> {

    Optional<Device> findByUserIdAndDeviceId(Long userId, String deviceId);

    List<Device> findByUserId(Long userId);

    @Query("SELECT d FROM Device d WHERE d.userId = :userId AND d.lastSeenAt >= :since ORDER BY d.lastSeenAt DESC")
    List<Device> findByUserIdAndLastSeenAtAfter(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT COUNT(d) FROM Device d WHERE d.userId = :userId AND d.lastSeenAt >= :since")
    int countByUserIdAndLastSeenAtAfter(@Param("userId") Long userId, @Param("since") Instant since);

    @Query("SELECT d FROM Device d WHERE d.userId = :userId AND d.isTrusted = true")
    List<Device> findTrustedDevicesByUserId(@Param("userId") Long userId);
}
