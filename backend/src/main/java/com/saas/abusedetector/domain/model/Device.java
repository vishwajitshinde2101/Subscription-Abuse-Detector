package com.saas.abusedetector.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "devices", uniqueConstraints = {
        @UniqueConstraint(name = "unique_user_device", columnNames = {"user_id", "device_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Device {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Column(name = "device_name", length = 100)
    private String deviceName;

    // Device classification
    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 50)
    private LoginSession.DeviceType deviceType;

    @Column(name = "os_name", length = 50)
    private String osName;

    @Column(name = "browser_name", length = 50)
    private String browserName;

    // Trust signals
    @Column(name = "is_trusted")
    @Builder.Default
    private Boolean isTrusted = false;

    @Column(name = "trust_score", precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal trustScore = BigDecimal.valueOf(50.0);

    // Lifecycle
    @Column(name = "first_seen_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant firstSeenAt = Instant.now();

    @Column(name = "last_seen_at", nullable = false)
    @Builder.Default
    private Instant lastSeenAt = Instant.now();

    @Column(name = "last_ip")
    private String lastIp;

    @Column(name = "last_country_code", length = 2)
    private String lastCountryCode;

    // Metadata for fingerprint stability
    @Column(name = "fingerprint_change_count")
    @Builder.Default
    private Integer fingerprintChangeCount = 0;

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
        if (firstSeenAt == null) {
            firstSeenAt = Instant.now();
        }
        if (lastSeenAt == null) {
            lastSeenAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    /**
     * Increases trust score based on usage history
     */
    public void increaseTrustScore(BigDecimal amount) {
        this.trustScore = this.trustScore.add(amount);
        if (this.trustScore.compareTo(BigDecimal.valueOf(100)) > 0) {
            this.trustScore = BigDecimal.valueOf(100);
        }
    }

    /**
     * Decreases trust score (e.g., when fingerprint changes)
     */
    public void decreaseTrustScore(BigDecimal amount) {
        this.trustScore = this.trustScore.subtract(amount);
        if (this.trustScore.compareTo(BigDecimal.ZERO) < 0) {
            this.trustScore = BigDecimal.ZERO;
        }
    }
}
