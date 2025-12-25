-- =====================================================
-- SUBSCRIPTION ABUSE DETECTOR - DATABASE SCHEMA
-- Production-Grade PostgreSQL Schema
-- =====================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- =====================================================
-- TABLE: users
-- Core user authentication and profile data
-- =====================================================
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, SUSPENDED, BLOCKED
    email_verified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_login_at TIMESTAMP,
    failed_login_attempts INT DEFAULT 0,
    locked_until TIMESTAMP,
    deleted_at TIMESTAMP
);

CREATE INDEX idx_users_email ON users(email) WHERE deleted_at IS NULL;
CREATE INDEX idx_users_status ON users(status) WHERE status != 'ACTIVE';
CREATE INDEX idx_users_last_login ON users(last_login_at DESC);

-- =====================================================
-- TABLE: subscriptions
-- User subscription plans and device limits
-- =====================================================
CREATE TABLE IF NOT EXISTS subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plan_type VARCHAR(50) NOT NULL, -- BASIC, PREMIUM, FAMILY
    max_devices INT NOT NULL DEFAULT 1,
    max_concurrent_streams INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, EXPIRED, CANCELLED
    started_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_max_devices CHECK (max_devices > 0 AND max_devices <= 10),
    CONSTRAINT chk_max_concurrent CHECK (max_concurrent_streams > 0 AND max_concurrent_streams <= 10)
);

CREATE UNIQUE INDEX idx_subscriptions_user_active
    ON subscriptions(user_id)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_subscriptions_expires ON subscriptions(expires_at)
    WHERE status = 'ACTIVE';

-- =====================================================
-- TABLE: login_sessions
-- Complete login session history
-- NOTE: In production, consider partitioning by month
-- =====================================================
CREATE TABLE IF NOT EXISTS login_sessions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    session_id UUID NOT NULL UNIQUE DEFAULT uuid_generate_v4(),
    device_id VARCHAR(64) NOT NULL,

    -- Network metadata
    ip_address INET NOT NULL,
    ip_hash VARCHAR(64),
    country_code CHAR(2),
    city VARCHAR(100),
    latitude DECIMAL(9,6),
    longitude DECIMAL(9,6),

    -- Session lifecycle
    logged_in_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_activity_at TIMESTAMP NOT NULL DEFAULT NOW(),
    logged_out_at TIMESTAMP,
    logout_reason VARCHAR(50), -- USER_INITIATED, TIMEOUT, ADMIN_FORCED, ABUSE_DETECTED

    -- User agent & device info
    user_agent TEXT,
    device_type VARCHAR(50), -- DESKTOP, MOBILE, TABLET, SMART_TV
    os_name VARCHAR(50),
    browser_name VARCHAR(50),

    -- Abuse correlation
    abuse_score_at_login DECIMAL(5,2) DEFAULT 0.0,
    flagged_as_abuse BOOLEAN DEFAULT FALSE
);

CREATE INDEX idx_login_sessions_user_id ON login_sessions(user_id, logged_in_at DESC);
CREATE INDEX idx_login_sessions_device_id ON login_sessions(device_id, logged_in_at DESC);
CREATE INDEX idx_login_sessions_session_id ON login_sessions(session_id);
CREATE INDEX idx_login_sessions_active
    ON login_sessions(user_id, last_activity_at)
    WHERE logged_out_at IS NULL;
CREATE INDEX idx_login_sessions_ip ON login_sessions USING HASH(ip_address);
CREATE INDEX idx_login_sessions_flagged ON login_sessions(user_id) WHERE flagged_as_abuse = TRUE;

-- =====================================================
-- TABLE: devices
-- Device registry with trust scores
-- =====================================================
CREATE TABLE IF NOT EXISTS devices (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_id VARCHAR(64) NOT NULL,
    device_name VARCHAR(100),

    -- Device classification
    device_type VARCHAR(50) NOT NULL,
    os_name VARCHAR(50),
    browser_name VARCHAR(50),

    -- Trust signals
    is_trusted BOOLEAN DEFAULT FALSE,
    trust_score DECIMAL(5,2) DEFAULT 50.0,

    -- Lifecycle
    first_seen_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMP NOT NULL DEFAULT NOW(),
    last_ip INET,
    last_country_code CHAR(2),

    -- Metadata for fingerprint stability
    fingerprint_change_count INT DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT unique_user_device UNIQUE(user_id, device_id),
    CONSTRAINT chk_trust_score CHECK (trust_score >= 0 AND trust_score <= 100)
);

CREATE INDEX idx_devices_user_id ON devices(user_id, last_seen_at DESC);
CREATE INDEX idx_devices_device_id ON devices(device_id);
CREATE INDEX idx_devices_trusted ON devices(user_id) WHERE is_trusted = TRUE;

-- =====================================================
-- TABLE: abuse_events
-- Detailed audit trail of all abuse signals triggered
-- =====================================================
CREATE TABLE IF NOT EXISTS abuse_events (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_type VARCHAR(50) NOT NULL, -- CONCURRENT_SESSIONS, DEVICE_EXPLOSION, etc.
    severity VARCHAR(20) NOT NULL, -- LOW, MEDIUM, HIGH, CRITICAL

    -- Abuse score contribution
    score_contribution DECIMAL(5,2) NOT NULL,
    total_score_after_event DECIMAL(5,2) NOT NULL,

    -- Context
    session_id UUID REFERENCES login_sessions(session_id),
    device_id VARCHAR(64),
    ip_address INET,

    -- Event details (JSON for flexibility)
    details JSONB,

    -- Auto vs manual flag
    detected_by VARCHAR(50) DEFAULT 'SYSTEM', -- SYSTEM, ADMIN, ML_MODEL

    created_at TIMESTAMP NOT NULL DEFAULT NOW(),

    -- Retention: Keep critical events forever, low severity for 30 days
    expires_at TIMESTAMP
);

CREATE INDEX idx_abuse_events_user_id ON abuse_events(user_id, created_at DESC);
CREATE INDEX idx_abuse_events_severity ON abuse_events(severity, created_at DESC)
    WHERE severity IN ('HIGH', 'CRITICAL');
CREATE INDEX idx_abuse_events_type ON abuse_events(event_type);
CREATE INDEX idx_abuse_events_details ON abuse_events USING GIN(details);
CREATE INDEX idx_abuse_events_session ON abuse_events(session_id) WHERE session_id IS NOT NULL;

-- =====================================================
-- TABLE: admin_actions
-- Audit trail of all admin interventions
-- =====================================================
CREATE TABLE IF NOT EXISTS admin_actions (
    id BIGSERIAL PRIMARY KEY,
    admin_user_id BIGINT NOT NULL REFERENCES users(id),
    target_user_id BIGINT NOT NULL REFERENCES users(id),
    action_type VARCHAR(50) NOT NULL,
    -- UNBLOCK, FORCE_LOGOUT, WHITELIST_DEVICE, WHITELIST_IP,
    -- MANUAL_BLOCK, RESET_ABUSE_SCORE, ADD_NOTE

    reason TEXT NOT NULL,
    details JSONB,

    -- Audit trail
    ip_address INET NOT NULL,
    user_agent TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),

    -- Reversal tracking
    reversed_at TIMESTAMP,
    reversed_by_admin_id BIGINT REFERENCES users(id),
    reversal_reason TEXT
);

CREATE INDEX idx_admin_actions_target_user ON admin_actions(target_user_id, created_at DESC);
CREATE INDEX idx_admin_actions_admin_user ON admin_actions(admin_user_id, created_at DESC);
CREATE INDEX idx_admin_actions_type ON admin_actions(action_type);
CREATE INDEX idx_admin_actions_created ON admin_actions(created_at DESC);

-- =====================================================
-- TABLE: audit_logs
-- Generic event sourcing for compliance
-- =====================================================
CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id),
    entity_type VARCHAR(50) NOT NULL, -- USER, SUBSCRIPTION, SESSION, DEVICE
    entity_id BIGINT,
    action VARCHAR(50) NOT NULL, -- CREATE, UPDATE, DELETE, LOGIN, LOGOUT

    -- Change tracking
    old_values JSONB,
    new_values JSONB,

    -- Context
    ip_address INET,
    user_agent TEXT,
    request_id UUID,

    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_user_id ON audit_logs(user_id, created_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_logs_action ON audit_logs(action, created_at DESC);
CREATE INDEX idx_audit_logs_created ON audit_logs(created_at DESC);

-- =====================================================
-- TRIGGERS FOR AUTOMATIC TIMESTAMP UPDATES
-- =====================================================

-- Function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Apply trigger to tables with updated_at
CREATE TRIGGER update_users_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_subscriptions_updated_at BEFORE UPDATE ON subscriptions
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_devices_updated_at BEFORE UPDATE ON devices
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- =====================================================
-- INITIAL DATA (FOR TESTING)
-- =====================================================

-- Insert admin user (password: admin123 - BCrypt hashed)
INSERT INTO users (email, password_hash, status, email_verified)
VALUES ('admin@abusedetector.com', '$2a$10$N9qo8uLOickgx2ZMRZoMye1YxRYTUjXEwSr.ZbPXU.IlKLOL1uuLq', 'ACTIVE', TRUE)
ON CONFLICT (email) DO NOTHING;

-- Insert test user (password: test123)
INSERT INTO users (email, password_hash, status, email_verified)
VALUES ('test@example.com', '$2a$10$slYQmyNdGzTn7ZLBXBChFOC9f6kFjAqPhccnP6DxlWXx2lPk1C3G6', 'ACTIVE', TRUE)
ON CONFLICT (email) DO NOTHING;

-- Insert subscription for test user
INSERT INTO subscriptions (user_id, plan_type, max_devices, max_concurrent_streams, started_at)
SELECT id, 'PREMIUM', 3, 2, NOW()
FROM users WHERE email = 'test@example.com'
ON CONFLICT DO NOTHING;

-- =====================================================
-- MAINTENANCE QUERIES (Use for production operations)
-- =====================================================

-- Query: Find users with high abuse scores
-- SELECT u.id, u.email, COUNT(ae.id) as abuse_event_count, MAX(ae.total_score_after_event) as max_score
-- FROM users u
-- JOIN abuse_events ae ON u.id = ae.user_id
-- WHERE ae.created_at > NOW() - INTERVAL '7 days'
-- GROUP BY u.id, u.email
-- HAVING MAX(ae.total_score_after_event) > 70
-- ORDER BY max_score DESC;

-- Query: Cleanup old low-severity abuse events (run monthly)
-- DELETE FROM abuse_events
-- WHERE severity = 'LOW'
-- AND created_at < NOW() - INTERVAL '30 days';

-- Query: Find sessions without logout (potential abandoned sessions)
-- SELECT user_id, COUNT(*) as abandoned_count
-- FROM login_sessions
-- WHERE logged_out_at IS NULL
-- AND last_activity_at < NOW() - INTERVAL '24 hours'
-- GROUP BY user_id
-- ORDER BY abandoned_count DESC;
