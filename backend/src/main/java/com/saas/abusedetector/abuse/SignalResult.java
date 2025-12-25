package com.saas.abusedetector.abuse;

import com.saas.abusedetector.domain.model.AbuseEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignalResult {

    private String signalType;
    private BigDecimal score;
    private AbuseEvent.Severity severity;

    @Builder.Default
    private Map<String, Object> details = new HashMap<>();

    public static SignalResult safe(double score) {
        return SignalResult.builder()
                .score(BigDecimal.valueOf(score))
                .severity(AbuseEvent.Severity.LOW)
                .details(new HashMap<>())
                .build();
    }
}
