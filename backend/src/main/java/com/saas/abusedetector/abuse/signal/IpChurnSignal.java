package com.saas.abusedetector.abuse.signal;

import com.saas.abusedetector.abuse.AbuseContext;
import com.saas.abusedetector.abuse.AbuseSignal;
import com.saas.abusedetector.abuse.SignalResult;
import com.saas.abusedetector.domain.model.AbuseEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

@Component
public class IpChurnSignal implements AbuseSignal {

    @Override
    public SignalResult evaluate(AbuseContext context) {
        Set<String> uniqueIps = context.getUniqueIpsInLastDays(7);
        int ipCount = uniqueIps.size();

        double score = 0.0;
        AbuseEvent.Severity severity = AbuseEvent.Severity.LOW;

        if (ipCount <= 3) {
            score = 0.0; // Normal (home, work, mobile)
        } else if (ipCount <= 6) {
            score = 5.0; // Slightly suspicious
            severity = AbuseEvent.Severity.LOW;
        } else if (ipCount <= 10) {
            score = 15.0; // Likely VPN or sharing
            severity = AbuseEvent.Severity.MEDIUM;
        } else {
            score = 30.0; // Extreme churn
            severity = AbuseEvent.Severity.HIGH;
        }

        return SignalResult.builder()
                .signalType("IP_CHURN")
                .score(BigDecimal.valueOf(score))
                .severity(severity)
                .details(Map.of(
                        "unique_ip_count", ipCount,
                        "window_days", 7
                ))
                .build();
    }

    @Override
    public String getSignalName() {
        return "IP_CHURN";
    }
}
