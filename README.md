# Subscription Abuse & Account Sharing Detector

## Production-Grade SaaS Abuse Detection System

A comprehensive, enterprise-ready subscription abuse detection system built with Java 17, Spring Boot, PostgreSQL, Redis, and React.

---

## 🎯 System Overview

This system detects and prevents subscription abuse through:
- **6 Rule-Based Abuse Signals**: Concurrent sessions, device explosion, impossible travel, IP churn, suspicious user agents, burst logins
- **Real-Time Detection**: Sub-50ms abuse checks during login
- **Async Deep Analysis**: Background workers for complex pattern matching
- **Auto-Remediation**: Automatic session termination and cooldown periods
- **Admin Dashboard**: React-based UI for manual review and override
- **Audit Trail**: Complete compliance logging for GDPR/SOC2

---

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         CLIENT LAYER                             │
├──────────────────────┬──────────────────────────────────────────┤
│   User Application   │         Admin Dashboard (React)          │
│   (Mobile/Web/TV)    │                                          │
└──────────┬───────────┴──────────────────┬───────────────────────┘
           │                               │
           │ JWT Token                     │ Admin JWT
           │ Device Fingerprint            │
           │                               │
┌──────────▼───────────────────────────────▼───────────────────────┐
│                    SPRING BOOT APPLICATION                        │
│  ┌─────────────────────────────────────────────────────────┐    │
│  │        ABUSE DETECTION ENGINE (6 Signals)                │    │
│  │  • ConcurrentSessionSignal                               │    │
│  │  • DeviceExplosionSignal                                 │    │
│  │  • ImpossibleTravelSignal                                │    │
│  │  • IpChurnSignal                                         │    │
│  │  • UserAgentPatternSignal                                │    │
│  │  • BurstLoginSignal                                      │    │
│  └───────────────────────────────────────────────────────────┘    │
└──────────┬──────────────────────┬────────────────────────────────┘
           │                      │
┌──────────▼──────────┐  ┌────────▼──────────┐
│   REDIS CLUSTER     │  │   POSTGRESQL      │
│ - Active Sessions   │  │ - Users           │
│ - Device Cache      │  │ - Subscriptions   │
│ - Abuse Scores      │  │ - Login Sessions  │
│ - Rate Limits       │  │ - Devices         │
│ - Temp Blocks       │  │ - Abuse Events    │
└─────────────────────┘  └───────────────────┘
```

---

## 📊 Database Schema

### Core Tables
- **users**: Authentication & profile data
- **subscriptions**: Plan details & device limits
- **login_sessions**: Complete session history with geo data
- **devices**: Device registry with trust scores
- **abuse_events**: Audit trail of all abuse flags
- **admin_actions**: Admin interventions log
- **audit_logs**: Generic event sourcing

### Key Indexes
- Partial indexes on `users.email` (WHERE deleted_at IS NULL)
- Composite index on `login_sessions(user_id, logged_in_at DESC)`
- GIN index on `abuse_events.details` (JSONB)
- Hash index on `login_sessions.ip_address`

---

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose
- PostgreSQL 14+
- Redis 7+
- Node.js 18+ (for React admin dashboard)

### 1. Clone & Setup

```bash
cd subscription-abuse-detector

# Start PostgreSQL & Redis
docker-compose up -d postgres redis

# Initialize database
psql -h localhost -U postgres -d abuse_detector -f backend/src/main/resources/schema.sql
```

### 2. Configure Application

Edit `backend/src/main/resources/application.properties`:

```properties
# Database
spring.datasource.url=jdbc:postgresql://localhost:5432/abuse_detector
spring.datasource.username=postgres
spring.datasource.password=your_password

# Redis
spring.data.redis.host=localhost
spring.data.redis.port=6379

# JWT Secret (change this!)
jwt.secret=YourSuperSecretKeyThatShouldBeAtLeast256BitsLong

# Email (configure SMTP)
spring.mail.host=smtp.gmail.com
spring.mail.username=your-email@gmail.com
spring.mail.password=your-app-password
```

### 3. Build & Run Backend

```bash
cd backend
mvn clean install
mvn spring-boot:run
```

Backend runs at: `http://localhost:8080`

### 4. Build & Run Frontend

```bash
cd frontend
npm install
npm start
```

Frontend runs at: `http://localhost:3000`

---

## 📡 API Endpoints

### Authentication

**POST** `/api/v1/auth/login`
```json
{
  "email": "user@example.com",
  "password": "password123",
  "deviceFingerprint": {
    "userAgent": "Mozilla/5.0...",
    "screenResolution": "1920x1080",
    "timezone": "America/New_York",
    "canvasHash": "a3f2e1...",
    "webglVendor": "Intel Inc."
  }
}
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIs...",
  "sessionId": "uuid-here",
  "user": {...},
  "abuseWarning": {
    "level": "SUSPICIOUS",
    "message": "We noticed unusual activity. Please verify your account."
  }
}
```

### Session Management

**POST** `/api/v1/session/heartbeat`
```json
{
  "sessionId": "uuid-here"
}
```

**POST** `/api/v1/session/logout`
```json
{
  "sessionId": "uuid-here"
}
```

### Admin Endpoints (Requires ROLE_ADMIN)

**GET** `/api/v1/admin/abuse/flagged-accounts`

**GET** `/api/v1/admin/abuse/user/{userId}`

**POST** `/api/v1/admin/abuse/user/{userId}/unblock`
```json
{
  "reason": "False positive - legitimate business traveler"
}
```

**POST** `/api/v1/admin/abuse/user/{userId}/force-logout`
```json
{
  "reason": "Security investigation"
}
```

---

## 🎮 Abuse Detection Rules

### Threshold Levels
| Score | Level | Action |
|-------|-------|--------|
| 0-29 | SAFE | No action |
| 30-69 | SUSPICIOUS | Email warning, in-app banner |
| 70+ | ABUSIVE | Session termination, 24h cooldown |

### Signal Scoring
| Signal | Max Score | Trigger Condition |
|--------|-----------|-------------------|
| **Concurrent Sessions** | 60 | 4+ sessions over limit |
| **Device Explosion** | 50 | 10+ devices in 7 days |
| **Impossible Travel** | 40 | Paris→Tokyo in 1 hour |
| **IP Churn** | 30 | 10+ IPs in 7 days |
| **Suspicious User Agent** | 50 | Headless browser detected |
| **Burst Login** | 40 | 5+ logins in 30 min from different IPs |

### Cooldown Policy
| Violation # | Cooldown Period | User Experience |
|-------------|-----------------|-----------------|
| 1st | Warning only | Email notification |
| 2nd | 24 hours | Account suspended, can self-verify |
| 3rd | 7 days | Manual admin review required |
| 4th+ | 30 days | Permanent block candidate |

---

## 🔒 Security Features

### JWT Security
- HS256 signing with 256-bit secret
- 24-hour token expiration
- Refresh token rotation (optional)
- Device binding in token claims

### Rate Limiting
- Login: 10 attempts per 15 minutes per IP
- API: 100 requests per minute per user
- Global: 10,000 requests per second

### Device Fingerprinting
- Browser canvas hash
- WebGL vendor fingerprint
- Screen resolution + timezone
- Hardware concurrency
- SHA-256 anonymization

### Privacy Compliance (GDPR)
- IP addresses hashed after 7 days
- User data export API (`/api/v1/user/data-export`)
- Soft delete (preserves referential integrity)
- Audit logs for all admin actions

---

## 📊 Admin Dashboard Features

### Flagged Accounts View
- Real-time list of suspicious/abusive accounts
- Filterable by abuse level (SAFE/SUSPICIOUS/ABUSIVE)
- Sortable by abuse score, last login, device count

### User Abuse Dashboard
- Comprehensive abuse score breakdown
- Signal contribution chart
- Session timeline with geo map
- Device list with trust scores
- Login history (30 days)

### Manual Actions
- **Unblock Account**: Remove temporary block + reset score
- **Force Logout**: Terminate all active sessions
- **Whitelist Device**: Mark device as trusted (score = 100)
- **Whitelist IP**: Bypass geo-based signals
- **Reset Abuse Score**: Fresh start (with audit trail)

### Audit Trail
- Every admin action logged with reason
- IP address + user agent capture
- Reversal tracking (who undid what)
- Exportable for compliance

---

## 🧪 Testing

### Unit Tests

```bash
cd backend
mvn test
```

### Integration Tests

```bash
# Start test containers
docker-compose -f docker-compose.test.yml up -d

# Run integration tests
mvn verify -P integration-tests
```

### Load Testing

```bash
# Install k6
brew install k6

# Run load test
k6 run tests/load/login-load-test.js
```

---

## 🐳 Docker Deployment

### Production Docker Compose

```bash
docker-compose up -d
```

Services:
- **backend**: Spring Boot app (port 8080)
- **frontend**: React app (port 3000)
- **postgres**: PostgreSQL 14 (port 5432)
- **redis**: Redis 7 (port 6379)
- **nginx**: Reverse proxy (port 80)

### Environment Variables

```bash
# Database
POSTGRES_USER=postgres
POSTGRES_PASSWORD=secure_password
POSTGRES_DB=abuse_detector

# JWT
JWT_SECRET=your-256-bit-secret-key

# Redis
REDIS_PASSWORD=your-redis-password

# Email
SMTP_HOST=smtp.gmail.com
SMTP_USERNAME=your-email@gmail.com
SMTP_PASSWORD=your-app-password
```

---

## 📈 Monitoring

### Health Check

```bash
curl http://localhost:8080/actuator/health
```

### Metrics

```bash
# Prometheus metrics
curl http://localhost:8080/actuator/metrics
```

### Key Metrics to Monitor
- `abuse.detection.score.average`: Average abuse score
- `abuse.detection.flagged.count`: # of flagged accounts
- `session.active.count`: Total active sessions
- `login.attempts.failed`: Failed login attempts
- `api.latency.p95`: 95th percentile API latency

---

## 🔧 Troubleshooting

### High False Positive Rate

**Symptom**: Legitimate users getting flagged

**Solutions**:
1. Lower `abuse.detection.suspicious-threshold` (default: 30.0 → 40.0)
2. Increase device trust score boost (code change in `Device.java`)
3. Whitelist known travel patterns (admin action)

### Session Tracking Issues

**Symptom**: Active session count incorrect

**Solutions**:
1. Check Redis connection: `redis-cli ping`
2. Verify TTL settings: `application.properties → session.ttl-hours`
3. Ensure heartbeat is being called from client

### Database Performance

**Symptom**: Slow queries on `login_sessions` table

**Solutions**:
1. Implement partitioning (see `schema.sql` comments)
2. Archive old data: `DELETE FROM login_sessions WHERE logged_in_at < NOW() - INTERVAL '90 days'`
3. Run `VACUUM ANALYZE login_sessions`

---

## 🛠️ Configuration Tuning

### For High-Volume SaaS (1M+ users)

```properties
# Increase connection pool
spring.datasource.hikari.maximum-pool-size=20

# Batch operations
spring.jpa.properties.hibernate.jdbc.batch_size=50

# Redis cluster mode
spring.redis.cluster.nodes=redis1:6379,redis2:6379,redis3:6379

# Async abuse detection frequency
abuse.detection.worker.fixed-delay=60000  # 1 minute
```

### For Low-Volume SaaS (<10K users)

```properties
# Reduce pool size
spring.datasource.hikari.maximum-pool-size=5

# Longer abuse score cache
abuse.detection.score.cache-ttl-minutes=60

# Less frequent workers
abuse.detection.worker.fixed-delay=600000  # 10 minutes
```

---

## 📚 Code Structure

```
backend/src/main/java/com/saas/abusedetector/
├── abuse/                     # Abuse detection engine
│   ├── signal/                # 6 abuse signals
│   ├── AbuseScoreCalculator.java
│   ├── AbuseDecisionService.java
│   └── AbuseContext.java
├── api/                       # REST controllers
│   ├── AuthController.java
│   ├── SessionController.java
│   └── AdminController.java
├── domain/                    # Core domain logic
│   ├── model/                 # JPA entities
│   ├── repository/            # Data access
│   └── service/               # Business logic
├── security/                  # JWT & authentication
│   ├── JwtTokenProvider.java
│   └── JwtAuthenticationFilter.java
├── infrastructure/            # External integrations
│   ├── cache/                 # Redis services
│   └── external/              # GeoIP, email
└── scheduler/                 # Background workers
```

---

## 🤝 Contributing

This is a production-grade reference implementation. For custom deployments:

1. Fork the repository
2. Customize abuse signal weights in `abuse/signal/` classes
3. Adjust thresholds in `application.properties`
4. Add company-specific signals (e.g., payment fraud correlation)

---

## 📄 License

MIT License - See LICENSE file for details

---

## 🆘 Support

For enterprise support, custom integrations, or consulting:
- Documentation: [Full API Docs](docs/API.md)
- Issues: GitHub Issues
- Email: support@abusedetector.com

---

## 🎯 Roadmap

### v2.0 (Planned)
- [ ] Machine learning abuse model (XGBoost)
- [ ] Behavioral biometrics (typing patterns, mouse movement)
- [ ] Network graph analysis (detect abuse rings)
- [ ] Real-time admin alerts (Slack/PagerDuty)
- [ ] A/B testing framework for thresholds
- [ ] Payment fraud correlation

### v3.0 (Future)
- [ ] Multi-tenancy support
- [ ] GraphQL API
- [ ] Mobile SDK for device fingerprinting
- [ ] Federated learning (privacy-preserving ML)

---

**Built with ❤️ by Senior SaaS Architects**
