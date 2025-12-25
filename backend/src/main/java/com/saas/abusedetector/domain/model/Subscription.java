package com.saas.abusedetector.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "subscriptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_type", nullable = false, length = 50)
    private PlanType planType;

    @Column(name = "max_devices", nullable = false)
    @Builder.Default
    private Integer maxDevices = 1;

    @Column(name = "max_concurrent_streams", nullable = false)
    @Builder.Default
    private Integer maxConcurrentStreams = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private SubscriptionStatus status = SubscriptionStatus.ACTIVE;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private Instant startedAt = Instant.now();

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
        if (startedAt == null) {
            startedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public enum PlanType {
        BASIC(1, 1),
        PREMIUM(3, 2),
        FAMILY(5, 4);

        private final int defaultMaxDevices;
        private final int defaultMaxStreams;

        PlanType(int defaultMaxDevices, int defaultMaxStreams) {
            this.defaultMaxDevices = defaultMaxDevices;
            this.defaultMaxStreams = defaultMaxStreams;
        }

        public int getDefaultMaxDevices() {
            return defaultMaxDevices;
        }

        public int getDefaultMaxStreams() {
            return defaultMaxStreams;
        }
    }

    public enum SubscriptionStatus {
        ACTIVE, EXPIRED, CANCELLED
    }
}
