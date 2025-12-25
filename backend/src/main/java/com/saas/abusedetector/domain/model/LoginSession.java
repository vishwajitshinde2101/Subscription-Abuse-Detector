package com.saas.abusedetector.domain.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "login_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "session_id", nullable = false, unique = true)
    @Builder.Default
    private UUID sessionId = UUID.randomUUID();

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    // Network metadata
    @Column(name = "ip_address", nullable = false)
    private String ipAddress;

    @Column(name = "ip_hash", length = 64)
    private String ipHash;

    @Column(name = "country_code", length = 2)
    private String countryCode;

    @Column(length = 100)
    private String city;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    // Session lifecycle
    @Column(name = "logged_in_at", nullable = false)
    @Builder.Default
    private Instant loggedInAt = Instant.now();

    @Column(name = "last_activity_at", nullable = false)
    @Builder.Default
    private Instant lastActivityAt = Instant.now();

    @Column(name = "logged_out_at")
    private Instant loggedOutAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "logout_reason", length = 50)
    private LogoutReason logoutReason;

    // User agent & device info
    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", length = 50)
    private DeviceType deviceType;

    @Column(name = "os_name", length = 50)
    private String osName;

    @Column(name = "browser_name", length = 50)
    private String browserName;

    // Abuse correlation
    @Column(name = "abuse_score_at_login", precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal abuseScoreAtLogin = BigDecimal.ZERO;

    @Column(name = "flagged_as_abuse")
    @Builder.Default
    private Boolean flaggedAsAbuse = false;

    @PrePersist
    protected void onCreate() {
        if (loggedInAt == null) {
            loggedInAt = Instant.now();
        }
        if (lastActivityAt == null) {
            lastActivityAt = Instant.now();
        }
        if (sessionId == null) {
            sessionId = UUID.randomUUID();
        }
    }

    public boolean isActive() {
        return loggedOutAt == null;
    }

    public enum LogoutReason {
        USER_INITIATED,
        TIMEOUT,
        ADMIN_FORCED,
        ABUSE_DETECTED,
        SESSION_EXPIRED
    }

    public enum DeviceType {
        DESKTOP,
        MOBILE,
        TABLET,
        SMART_TV,
        UNKNOWN
    }
}
