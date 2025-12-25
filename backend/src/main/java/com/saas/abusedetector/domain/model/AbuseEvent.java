package com.saas.abusedetector.domain.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "abuse_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AbuseEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Severity severity;

    // Abuse score contribution
    @Column(name = "score_contribution", nullable = false, precision = 5, scale = 2)
    private BigDecimal scoreContribution;

    @Column(name = "total_score_after_event", nullable = false, precision = 5, scale = 2)
    private BigDecimal totalScoreAfterEvent;

    // Context
    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(name = "ip_address")
    private String ipAddress;

    // Event details (JSON for flexibility)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> details;

    // Auto vs manual flag
    @Column(name = "detected_by", length = 50)
    @Builder.Default
    private String detectedBy = "SYSTEM";

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    // Retention: Keep critical events forever, low severity for 30 days
    @Column(name = "expires_at")
    private Instant expiresAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }

        // Set expiration for low severity events
        if (severity == Severity.LOW && expiresAt == null) {
            expiresAt = createdAt.plusSeconds(30 * 24 * 60 * 60); // 30 days
        }
    }

    public enum Severity {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }
}
