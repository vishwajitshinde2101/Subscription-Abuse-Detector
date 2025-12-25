package com.saas.abusedetector.abuse.signal;

import com.saas.abusedetector.abuse.AbuseContext;
import com.saas.abusedetector.abuse.AbuseSignal;
import com.saas.abusedetector.abuse.SignalResult;
import com.saas.abusedetector.domain.model.AbuseEvent;
import com.saas.abusedetector.domain.model.LoginSession;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class UserAgentPatternSignal implements AbuseSignal {

    @Override
    public SignalResult evaluate(AbuseContext context) {
        List<LoginSession> sessions = context.getRecentSessions();

        if (sessions.isEmpty()) {
            return SignalResult.safe(0.0);
        }

        // Limit to last 20 sessions for performance
        sessions = sessions.stream().limit(20).collect(Collectors.toList());

        Set<String> uniqueUserAgents = sessions.stream()
                .map(LoginSession::getUserAgent)
                .filter(ua -> ua != null)
                .collect(Collectors.toSet());

        // Check for bot patterns
        long botLikeCount = sessions.stream()
                .filter(s -> s.getUserAgent() != null && isBot(s.getUserAgent()))
                .count();

        if (botLikeCount > 5) {
            return SignalResult.builder()
                    .signalType("SUSPICIOUS_USER_AGENT")
                    .score(BigDecimal.valueOf(35.0))
                    .severity(AbuseEvent.Severity.HIGH)
                    .details(Map.of("bot_like_sessions", botLikeCount))
                    .build();
        }

        // Check for headless browser (automation)
        long headlessCount = sessions.stream()
                .filter(s -> s.getUserAgent() != null && s.getUserAgent().contains("Headless"))
                .count();

        if (headlessCount > 0) {
            return SignalResult.builder()
                    .signalType("SUSPICIOUS_USER_AGENT")
                    .score(BigDecimal.valueOf(50.0))
                    .severity(AbuseEvent.Severity.CRITICAL)
                    .details(Map.of("automation_detected", true))
                    .build();
        }

        // Extremely diverse user agents (shared account used by many)
        if (uniqueUserAgents.size() > 10) {
            return SignalResult.builder()
                    .signalType("SUSPICIOUS_USER_AGENT")
                    .score(BigDecimal.valueOf(20.0))
                    .severity(AbuseEvent.Severity.MEDIUM)
                    .details(Map.of("unique_user_agents", uniqueUserAgents.size()))
                    .build();
        }

        return SignalResult.safe(0.0);
    }

    @Override
    public String getSignalName() {
        return "SUSPICIOUS_USER_AGENT";
    }

    private boolean isBot(String ua) {
        String lowerUA = ua.toLowerCase();
        return lowerUA.contains("bot") ||
                lowerUA.contains("crawler") ||
                lowerUA.contains("spider") ||
                lowerUA.length() < 20;
    }
}
