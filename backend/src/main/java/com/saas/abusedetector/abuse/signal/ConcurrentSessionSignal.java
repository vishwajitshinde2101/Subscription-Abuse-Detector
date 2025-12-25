package com.saas.abusedetector.abuse.signal;

import com.saas.abusedetector.abuse.AbuseContext;
import com.saas.abusedetector.abuse.AbuseSignal;
import com.saas.abusedetector.abuse.SignalResult;
import com.saas.abusedetector.domain.model.AbuseEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class ConcurrentSessionSignal implements AbuseSignal {

    @Override
    public SignalResult evaluate(AbuseContext context) {
        int activeSessions = context.getActiveSessionCount();
        int allowed = context.getSubscription().getMaxConcurrentStreams();

        if (activeSessions <= allowed) {
            return SignalResult.safe(0.0);
        }

        int excess = activeSessions - allowed;
        double score = 0.0;
        AbuseEvent.Severity severity;

        if (excess == 1) {
            score = 15.0; // Soft violation
            severity = AbuseEvent.Severity.MEDIUM;
        } else if (excess <= 3) {
            score = 35.0; // Clear violation
            severity = AbuseEvent.Severity.HIGH;
        } else {
            score = 60.0; // Extreme abuse
            severity = AbuseEvent.Severity.CRITICAL;
        }

        return SignalResult.builder()
                .signalType("CONCURRENT_SESSIONS_EXCEEDED")
                .score(BigDecimal.valueOf(score))
                .severity(severity)
                .details(Map.of(
                        "active_sessions", activeSessions,
                        "allowed", allowed,
                        "excess", excess
                ))
                .build();
    }

    @Override
    public String getSignalName() {
        return "CONCURRENT_SESSIONS_EXCEEDED";
    }
}
