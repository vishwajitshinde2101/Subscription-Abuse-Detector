package com.saas.abusedetector.abuse;

import com.saas.abusedetector.domain.model.Device;
import com.saas.abusedetector.domain.model.LoginSession;
import com.saas.abusedetector.domain.model.Subscription;
import com.saas.abusedetector.domain.repository.DeviceRepository;
import com.saas.abusedetector.domain.repository.LoginSessionRepository;
import com.saas.abusedetector.domain.repository.SubscriptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class AbuseScoreCalculator {

    private final List<AbuseSignal> signals; // Auto-injected by Spring
    private final SubscriptionRepository subscriptionRepository;
    private final DeviceRepository deviceRepository;
    private final LoginSessionRepository loginSessionRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${abuse.detection.suspicious-threshold:30.0}")
    private double suspiciousThreshold;

    @Value("${abuse.detection.abusive-threshold:70.0}")
    private double abusiveThreshold;

    private static final String ABUSE_SCORE_CACHE = "abuse:score:";
    private static final Duration CACHE_TTL = Duration.ofHours(1);

    /**
     * Calculate abuse score for a user
     * @param userId The user to analyze
     * @return Complete abuse score result
     */
    public AbuseScoreResult calculate(Long userId) {
        // Check cache first
        String cacheKey = ABUSE_SCORE_CACHE + userId;
        String cached = redisTemplate.opsForValue().get(cacheKey);

        if (cached != null) {
            try {
                return objectMapper.readValue(cached, AbuseScoreResult.class);
            } catch (Exception e) {
                log.warn("Failed to deserialize cached abuse score for user {}", userId, e);
            }
        }

        // Build context
        AbuseContext context = buildContext(userId);

        // Evaluate all signals
        List<SignalResult> signalResults = signals.stream()
                .map(signal -> {
                    try {
                        SignalResult result = signal.evaluate(context);
                        result.setSignalType(signal.getSignalName());
                        return result;
                    } catch (Exception e) {
                        log.error("Signal evaluation failed: {}", signal.getSignalName(), e);
                        return SignalResult.safe(0.0);
                    }
                })
                .collect(Collectors.toList());

        // Sum scores
        BigDecimal rawScore = signalResults.stream()
                .map(SignalResult::getScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Apply trust modifier
        double trustModifier = context.getTrustModifier();
        BigDecimal finalScore = rawScore.multiply(BigDecimal.valueOf(trustModifier));

        // Determine level
        AbuseLevel level = determineLevel(finalScore.doubleValue());

        AbuseScoreResult result = AbuseScoreResult.builder()
                .userId(userId)
                .rawScore(rawScore)
                .trustModifier(BigDecimal.valueOf(trustModifier))
                .finalScore(finalScore)
                .level(level)
                .signalResults(signalResults)
                .calculatedAt(Instant.now())
                .build();

        // Cache for 1 hour
        try {
            String json = objectMapper.writeValueAsString(result);
            redisTemplate.opsForValue().set(cacheKey, json, CACHE_TTL);
        } catch (Exception e) {
            log.error("Failed to cache abuse score for user {}", userId, e);
        }

        return result;
    }

    /**
     * Quick check for login-time validation (< 50ms)
     */
    public AbuseCheckResult quickCheck(Long userId) {
        // Count active sessions from Redis
        String pattern = "session:" + userId + ":*";
        var keys = redisTemplate.keys(pattern);
        int activeSessions = keys != null ? keys.size() : 0;

        // Get subscription limits
        Subscription subscription = subscriptionRepository.findActiveByUserId(userId)
                .orElse(null);

        if (subscription == null) {
            return AbuseCheckResult.ALLOW;
        }

        int allowed = subscription.getMaxConcurrentStreams();

        if (activeSessions > allowed * 1.5) {
            return AbuseCheckResult.BLOCK; // Clear violation
        }

        if (activeSessions > allowed) {
            return AbuseCheckResult.WARN; // Soft warning
        }

        return AbuseCheckResult.ALLOW;
    }

    /**
     * Clear cache for a user (after admin action)
     */
    public void clearCache(Long userId) {
        String cacheKey = ABUSE_SCORE_CACHE + userId;
        redisTemplate.delete(cacheKey);
        log.info("Cleared abuse score cache for user {}", userId);
    }

    private AbuseContext buildContext(Long userId) {
        Subscription subscription = subscriptionRepository.findActiveByUserId(userId)
                .orElseThrow(() -> new IllegalStateException("No active subscription for user " + userId));

        List<Device> devices = deviceRepository.findByUserId(userId);

        Instant sevenDaysAgo = Instant.now().minus(Duration.ofDays(7));
        List<LoginSession> recentSessions = loginSessionRepository
                .findByUserIdAndLoggedInAtAfter(userId, sevenDaysAgo);

        int activeSessions = loginSessionRepository.countActiveSessionsByUserId(userId);

        return AbuseContext.builder()
                .userId(userId)
                .subscription(subscription)
                .devices(devices)
                .recentSessions(recentSessions)
                .activeSessionCount(activeSessions)
                .build();
    }

    private AbuseLevel determineLevel(double score) {
        if (score < suspiciousThreshold) {
            return AbuseLevel.SAFE;
        } else if (score < abusiveThreshold) {
            return AbuseLevel.SUSPICIOUS;
        } else {
            return AbuseLevel.ABUSIVE;
        }
    }

    public enum AbuseCheckResult {
        ALLOW, WARN, BLOCK
    }
}
