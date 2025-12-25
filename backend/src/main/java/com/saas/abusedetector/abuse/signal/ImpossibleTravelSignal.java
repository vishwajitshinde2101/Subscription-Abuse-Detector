package com.saas.abusedetector.abuse.signal;

import com.saas.abusedetector.abuse.AbuseContext;
import com.saas.abusedetector.abuse.AbuseSignal;
import com.saas.abusedetector.abuse.SignalResult;
import com.saas.abusedetector.domain.model.AbuseEvent;
import com.saas.abusedetector.domain.model.LoginSession;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class ImpossibleTravelSignal implements AbuseSignal {

    @Override
    public SignalResult evaluate(AbuseContext context) {
        List<LoginSession> recentSessions = context.getSessionsInLastHours(6);

        if (recentSessions.size() < 2) {
            return SignalResult.safe(0.0);
        }

        // Sort by login time
        recentSessions.sort(Comparator.comparing(LoginSession::getLoggedInAt));

        double maxScore = 0.0;
        Map<String, Object> worstViolation = null;

        for (int i = 1; i < recentSessions.size(); i++) {
            LoginSession prev = recentSessions.get(i - 1);
            LoginSession current = recentSessions.get(i);

            // Skip if geo data is missing
            if (prev.getLatitude() == null || current.getLatitude() == null) {
                continue;
            }

            double distanceKm = calculateDistance(
                    prev.getLatitude().doubleValue(),
                    prev.getLongitude().doubleValue(),
                    current.getLatitude().doubleValue(),
                    current.getLongitude().doubleValue()
            );

            long minutesDelta = Duration.between(
                    prev.getLoggedInAt(),
                    current.getLoggedInAt()
            ).toMinutes();

            if (minutesDelta == 0) continue;

            double maxPossibleKm = (minutesDelta / 60.0) * 900; // 900 km/h (plane)

            if (distanceKm > maxPossibleKm + 100) { // 100km error margin
                double impossibilityFactor = distanceKm / maxPossibleKm;
                double score = Math.min(40.0, 20.0 * impossibilityFactor);

                if (score > maxScore) {
                    maxScore = score;
                    worstViolation = Map.of(
                            "from_city", prev.getCity() != null ? prev.getCity() : "Unknown",
                            "to_city", current.getCity() != null ? current.getCity() : "Unknown",
                            "distance_km", distanceKm,
                            "time_delta_minutes", minutesDelta,
                            "impossibility_factor", impossibilityFactor
                    );
                }
            }
        }

        if (maxScore == 0.0) {
            return SignalResult.safe(0.0);
        }

        return SignalResult.builder()
                .signalType("IMPOSSIBLE_TRAVEL")
                .score(BigDecimal.valueOf(maxScore))
                .severity(maxScore > 30 ? AbuseEvent.Severity.HIGH : AbuseEvent.Severity.MEDIUM)
                .details(worstViolation)
                .build();
    }

    @Override
    public String getSignalName() {
        return "IMPOSSIBLE_TRAVEL";
    }

    /**
     * Haversine formula for calculating distance between two geo coordinates
     */
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371; // Earth radius in km

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return R * c;
    }
}
