package com.saas.abusedetector.abuse;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AbuseScoreResult {

    private Long userId;
    private BigDecimal rawScore;
    private BigDecimal trustModifier;
    private BigDecimal finalScore;
    private AbuseLevel level;
    private List<SignalResult> signalResults;
    private Instant calculatedAt;
}
