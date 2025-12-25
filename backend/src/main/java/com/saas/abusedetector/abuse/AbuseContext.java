package com.saas.abusedetector.abuse;

import com.saas.abusedetector.domain.model.Device;
import com.saas.abusedetector.domain.model.LoginSession;
import com.saas.abusedetector.domain.model.Subscription;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AbuseContext {

    private Long userId;
    private Subscription subscription;
    private List<Device> devices;
    private List<LoginSession> recentSessions;
    private int activeSessionCount;

    /**
     * Get unique device IDs in the lookback window
     */
    public Set<String> getUniqueDevicesInWindow(int days) {
        Instant cutoff = Instant.now().minus(Duration.ofDays(days));
        return recentSessions.stream()
                .filter(session -> session.getLoggedInAt().isAfter(cutoff))
                .map(LoginSession::getDeviceId)
                .collect(Collectors.toSet());
    }

    /**
     * Get unique IP addresses in the lookback window
     */
    public Set<String> getUniqueIpsInLastDays(int days) {
        Instant cutoff = Instant.now().minus(Duration.ofDays(days));
        return recentSessions.stream()
                .filter(session -> session.getLoggedInAt().isAfter(cutoff))
                .map(LoginSession::getIpAddress)
                .collect(Collectors.toSet());
    }

    /**
     * Get sessions in the last N hours
     */
    public List<LoginSession> getSessionsInLastHours(int hours) {
        Instant cutoff = Instant.now().minus(Duration.ofHours(hours));
        return recentSessions.stream()
                .filter(session -> session.getLoggedInAt().isAfter(cutoff))
                .sorted((a, b) -> a.getLoggedInAt().compareTo(b.getLoggedInAt()))
                .collect(Collectors.toList());
    }

    /**
     * Get sessions in the last N minutes
     */
    public List<LoginSession> getSessionsInLastMinutes(int minutes) {
        Instant cutoff = Instant.now().minus(Duration.ofMinutes(minutes));
        return recentSessions.stream()
                .filter(session -> session.getLoggedInAt().isAfter(cutoff))
                .collect(Collectors.toList());
    }

    /**
     * Calculate trust modifier based on device trust scores
     */
    public double getTrustModifier() {
        if (devices == null || devices.isEmpty()) {
            return 1.0; // No trust boost
        }

        double avgTrustScore = devices.stream()
                .mapToDouble(d -> d.getTrustScore().doubleValue())
                .average()
                .orElse(50.0);

        // Map 0-100 trust score to 0.5-1.0 modifier
        // High trust (100) → 0.5x penalty (more lenient)
        // Low trust (0) → 1.0x penalty (strict)
        return 1.0 - (avgTrustScore / 200.0);
    }
}
