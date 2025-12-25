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
public class DeviceExplosionSignal implements AbuseSignal {

    private static final int LOOKBACK_DAYS = 7;

    @Override
    public SignalResult evaluate(AbuseContext context) {
        Set<String> uniqueDevices = context.getUniqueDevicesInWindow(LOOKBACK_DAYS);
        int deviceCount = uniqueDevices.size();
        int allowed = context.getSubscription().getMaxDevices();

        if (deviceCount <= allowed) {
            return SignalResult.safe(0.0);
        }

        int excess = deviceCount - allowed;
        double score = 0.0;
        AbuseEvent.Severity severity;

        if (excess <= 2) {
            score = 10.0; // User might have upgraded devices
            severity = AbuseEvent.Severity.LOW;
        } else if (excess <= 5) {
            score = 25.0; // Likely sharing
            severity = AbuseEvent.Severity.MEDIUM;
        } else {
            score = 50.0; // Definite abuse
            severity = AbuseEvent.Severity.HIGH;
        }

        return SignalResult.builder()
                .signalType("DEVICE_EXPLOSION")
                .score(BigDecimal.valueOf(score))
                .severity(severity)
                .details(Map.of(
                        "device_count", deviceCount,
                        "allowed", allowed,
                        "excess", excess,
                        "window_days", LOOKBACK_DAYS
                ))
                .build();
    }

    @Override
    public String getSignalName() {
        return "DEVICE_EXPLOSION";
    }
}
