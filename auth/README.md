# Enterprise Authentication System

A comprehensive, enterprise-grade authentication system built with Spring Boot 3.2.5 and Spring Security 6. This system provides robust security features including JWT authentication, OAuth2 SSO, Multi-Factor Authentication (MFA), and advanced session management.

## 🚀 Features

### Authentication & Authorization
- **JWT Authentication** with RS256 signing (asymmetric keys)
- **Access/Refresh Token Rotation** for enhanced security
- **OAuth2 SSO** support for Google and Microsoft
- **Role-Based Access Control (RBAC)** with permissions
- **Email Verification** for new registrations

### Security Features
- **Multi-Factor Authentication (MFA/2FA)** with TOTP (Google Authenticator compatible)
- **Brute Force Protection** with progressive delays and account lockout
- **Rate Limiting** per IP address using Redis
- **Password Policies** with complexity requirements
- **Password History** (prevents reuse of last 5 passwords)
- **Account Lockout** after failed attempts (30-minute lockout)

### Session Management
- **Multi-Device Support** (max 3 concurrent sessions per user)
- **Device Tracking** with browser/OS detection
- **Trusted Device** management
- **Remote Logout** from specific or all devices

### Audit & Compliance
- **Comprehensive Audit Logging** of all security events
- **IP Whitelisting** for admin access
- **Security Event Notifications** via email

## 🛠 Tech Stack

- **Framework:** Spring Boot 3.2.5
- **Security:** Spring Security 6
- **Database:** PostgreSQL 15+
- **Caching:** Redis 7+
- **ORM:** Hibernate / Spring Data JPA
- **Migration:** Flyway
- **Email:** Spring Mail with Thymeleaf templates
- **Documentation:** OpenAPI 3.0 / Swagger UI
- **Build:** Maven
- **Container:** Docker & Docker Compose

## 📋 Prerequisites

- Java 17+
- Docker & Docker Compose
- Maven 3.8+ (for local development)
- PostgreSQL 15+ (or use Docker)
- Redis 7+ (or use Docker)

## 🚀 Quick Start

### Using Docker Compose (Recommended)

1. Clone the repository:
```bash
git clone <repository-url>
cd auth
```

2. Generate RSA keys for JWT signing:
```bash
mkdir -p keys
openssl genrsa -out keys/private.pem 2048
openssl rsa -in keys/private.pem -pubout -out keys/public.pem
```

3. Start the services:
```bash
docker-compose up -d
```

The application will be available at `http://localhost:8080`

### Local Development

1. Start PostgreSQL and Redis:
```bash
docker-compose up -d postgres redis
```

2. Configure environment variables or `application-dev.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/auth_db
    username: postgres
    password: postgres
  redis:
    host: localhost
    port: 6379
```

3. Run the application:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## 📖 API Documentation

### Swagger UI
Interactive API documentation is available at:
- **Development:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI Spec:** `http://localhost:8080/v3/api-docs`

### API Endpoints Overview

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| POST | `/api/v1/auth/login` | User login | No |
| POST | `/api/v1/auth/register` | User registration | No |
| POST | `/api/v1/auth/verify-mfa` | MFA verification | No |
| POST | `/api/v1/auth/refresh-token` | Refresh access token | No |
| POST | `/api/v1/auth/logout` | Logout current device | Yes |
| POST | `/api/v1/auth/logout-all` | Logout all devices | Yes |
| GET | `/api/v1/auth/verify-email` | Verify email | No |
| POST | `/api/v1/auth/forgot-password` | Request password reset | No |
| POST | `/api/v1/auth/reset-password` | Reset password | No |
| POST | `/api/v1/auth/change-password` | Change password | Yes |
| POST | `/api/v1/mfa/setup` | Initialize MFA setup | Yes |
| POST | `/api/v1/mfa/setup/confirm` | Confirm MFA setup | Yes |
| DELETE | `/api/v1/mfa/disable` | Disable MFA | Yes |
| GET | `/api/v1/mfa/status` | Get MFA status | Yes |
| GET | `/api/v1/devices` | List all devices | Yes |
| DELETE | `/api/v1/devices/{deviceId}` | Remove device | Yes |
| DELETE | `/api/v1/devices/others` | Remove other devices | Yes |
| POST | `/api/v1/devices/{deviceId}/trust` | Trust device | Yes |

For detailed API documentation, see [docs/API.md](docs/API.md).

## 🔐 Security Configuration

### JWT Token Configuration
```yaml
jwt:
  access-token-expiration: 15m
  refresh-token-expiration: 7d
  private-key-path: classpath:keys/private.pem
  public-key-path: classpath:keys/public.pem
```

### Password Policy
```yaml
security:
  password:
    min-length: 8
    max-length: 100
    require-uppercase: true
    require-lowercase: true
    require-digit: true
    require-special-character: true
    history-count: 5
```

### Rate Limiting
```yaml
security:
  rate-limit:
    requests-per-minute: 60
    login-attempts: 5
    lockout-duration: 30m
```

## 🏗 Project Structure

```
src/
├── main/
│   ├── java/com/enterprise/auth/
│   │   ├── config/          # Configuration classes
│   │   ├── controller/      # REST controllers
│   │   ├── dto/             # Data transfer objects
│   │   ├── entity/          # JPA entities
│   │   ├── exception/       # Custom exceptions
│   │   ├── repository/      # Spring Data repositories
│   │   ├── security/        # Security components
│   │   └── service/         # Business logic
│   └── resources/
│       ├── db/migration/    # Flyway migrations
│       ├── templates/email/ # Email templates
│       └── application.yml  # Configuration
└── test/
    └── java/com/enterprise/auth/
        ├── config/          # Test configuration
        ├── controller/      # Controller tests
        ├── integration/     # Integration tests
        ├── repository/      # Repository tests
        ├── security/        # Security tests
        └── service/         # Service tests
```

## 🧪 Testing

### Run All Tests
```bash
mvn test
```

### Run Specific Test Categories
```bash
# Unit tests only
mvn test -Dtest="*Test"

# Integration tests
mvn test -Dtest="*IntegrationTest"
```

### Test Coverage
```bash
mvn jacoco:report
# Report available at target/site/jacoco/index.html
```

## 🐳 Docker

### Build Image
```bash
docker build -t auth-service .
```

### Docker Compose Services
```bash
# Start all services
docker-compose up -d

# View logs
docker-compose logs -f auth-service

# Stop services
docker-compose down
```

## 📧 Email Templates

The following email templates are available in `src/main/resources/templates/email/`:

- `verification.html` - Email verification
- `password-reset.html` - Password reset link
- `password-changed.html` - Password change confirmation
- `new-device-login.html` - New device login notification
- `account-locked.html` - Account lockout notification

## 🔄 Database Migrations

Flyway migrations are located in `src/main/resources/db/migration/`:

- `V1__init_schema.sql` - Initial database schema
- `V2__seed_data.sql` - Seed data (roles, permissions)

## 📊 Monitoring

### Health Check
```bash
curl http://localhost:8080/actuator/health
```

### Metrics
```bash
curl http://localhost:8080/actuator/metrics
```

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 📞 Support

For support and questions, please contact:
- Email: support@enterprise.com
- Documentation: [docs/API.md](docs/API.md)
