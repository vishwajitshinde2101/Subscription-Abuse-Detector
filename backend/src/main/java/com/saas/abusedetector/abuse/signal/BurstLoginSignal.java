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
public class BurstLoginSignal implements AbuseSignal {

    @Override
    public SignalResult evaluate(AbuseContext context) {
        List<LoginSession> last30Min = context.getSessionsInLastMinutes(30);

        if (last30Min.size() <= 3) {
            return SignalResult.safe(0.0);
        }

        // Abnormal: 5+ logins in 30 minutes
        double score = Math.min(25.0, (last30Min.size() - 3) * 5.0);

        // Check if from different IPs (credential stuffing attack)
        Set<String> uniqueIps = last30Min.stream()
                .map(LoginSession::getIpAddress)
                .filter(ip -> ip != null)
                .collect(Collectors.toSet());

        if (uniqueIps.size() > last30Min.size() / 2) {
            score += 15.0; // Multiple IPs = bot attack
        }

        return SignalResult.builder()
                .signalType("BURST_LOGIN")
                .score(BigDecimal.valueOf(score))
                .severity(AbuseEvent.Severity.HIGH)
                .details(Map.of(
                        "login_count_30min", last30Min.size(),
                        "unique_ips", uniqueIps.size()
                ))
                .build();
    }

    @Override
    public String getSignalName() {
        return "BURST_LOGIN";
    }
}
