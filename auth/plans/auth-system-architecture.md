# Enterprise Authentication System Architecture

## Overview

This document outlines the architecture for an enterprise-grade authentication system built with Spring Boot 3.x, featuring JWT + OAuth2 with refresh token rotation, PostgreSQL for persistence, Redis for caching/session management, and full security features including MFA, brute force protection, and SSO integration.

## Requirements Summary

| Requirement | Detail |
|-------------|--------|
| Authentication | JWT + OAuth2 with refresh token rotation |
| Database | PostgreSQL |
| Cache/Session | Redis |
| Scale | 10K+ concurrent users |
| SSO | Google, Microsoft |
| Security | MFA, brute force protection, password policies, audit logging, account lockout, IP whitelisting |
| Multi-device | Max 3 devices, selective/full logout |
| Email Verification | Required during registration before account activation |

## Technology Stack

| Component | Technology | Version |
|-----------|------------|---------|
| Framework | Spring Boot | 3.2.x |
| Security | Spring Security 6 | 6.2.x |
| Database | PostgreSQL | 16.x |
| Cache/Session | Redis | 7.x |
| JWT Library | jjwt | 0.12.x |
| MFA/TOTP | GoogleAuth | 1.5.x |
| OAuth2 | Spring OAuth2 Client | 6.2.x |
| Email | Spring Mail + Thymeleaf | 3.2.x |
| API Docs | SpringDoc OpenAPI | 2.3.x |
| Build Tool | Maven/Gradle | Latest |

## System Architecture

```mermaid
flowchart TB
    subgraph Client
        WEB[Web App]
        MOBILE[Mobile App]
    end
    
    subgraph LoadBalancer
        LB[Nginx/AWS ALB]
    end
    
    subgraph AuthService[Auth Service - Spring Boot]
        SEC[Spring Security Filter Chain]
        JWT[JWT Service]
        MFA[MFA Service]
        OAUTH[OAuth2 Handler]
        RATE[Rate Limiter]
        AUDIT[Audit Logger]
        DEVICE[Device Manager]
        EMAIL[Email Service]
    end
    
    subgraph DataLayer
        PG[(PostgreSQL)]
        RD[(Redis)]
    end
    
    subgraph ExternalProviders
        GOOGLE[Google OAuth2]
        MS[Microsoft OAuth2]
        SMTP[SMTP Server]
    end
    
    WEB --> LB
    MOBILE --> LB
    LB --> SEC
    SEC --> JWT
    SEC --> MFA
    SEC --> OAUTH
    SEC --> RATE
    SEC --> DEVICE
    JWT --> AUDIT
    MFA --> AUDIT
    DEVICE --> RD
    OAUTH --> GOOGLE
    OAUTH --> MS
    JWT --> RD
    RATE --> RD
    SEC --> PG
    AUDIT --> PG
    EMAIL --> SMTP
```

## Redis Integration Strategy

Redis will be used for multiple critical functions:

```mermaid
flowchart LR
    subgraph RedisUseCases[Redis Use Cases]
        RT[Refresh Token Store]
        BL[Token Blacklist]
        RL[Rate Limiting]
        FL[Failed Login Tracker]
        SC[Session Cache]
        IP[IP Whitelist Cache]
        DV[Device Sessions]
        EV[Email Verification Tokens]
        PR[Password Reset Tokens]
    end
    
    subgraph Benefits
        B1[Fast Token Validation]
        B2[Distributed Sessions]
        B3[Real-time Rate Control]
        B4[Horizontal Scaling]
        B5[Multi-device Management]
    end
    
    RT --> B1
    BL --> B1
    RL --> B3
    FL --> B3
    SC --> B2
    IP --> B4
    DV --> B5
```

### 1. Refresh Token Storage
- Store refresh tokens in Redis with TTL
- Enable token rotation by invalidating old tokens
- Support for device/session management

### 2. Token Blacklist
- Blacklist revoked access tokens until expiry
- Instant logout across all services
- Memory-efficient with automatic expiration

### 3. Rate Limiting
- Sliding window rate limiting per user/IP
- Configurable limits per endpoint
- Protection against DDoS attacks

### 4. Failed Login Tracking
- Track failed login attempts per username/IP
- Implement progressive delays
- Automatic account lockout

### 5. Session Cache
- Cache user permissions/roles
- Reduce database queries
- Quick permission checks

### 6. Multi-Device Session Management
- Track active devices per user
- Enforce maximum 3 devices limit
- Enable selective device logout

### 7. Email Verification Tokens
- Store verification tokens with TTL (24 hours)
- Fast token lookup and validation
- Automatic expiration of unused tokens

### 8. Password Reset Tokens
- Store password reset tokens with TTL (1 hour)
- Secure token generation and validation
- One-time use - deleted after successful reset
- Rate limiting for reset requests

## Multi-Device Session Management

### Device Session Flow

```mermaid
sequenceDiagram
    participant C as Client Device
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    
    Note over C,P: Login with Device Limit Check
    C->>A: POST /auth/login with device info
    A->>R: Get active sessions for user
    R-->>A: List of active devices
    
    alt Less than 3 devices
        A->>R: Store new device session
        A->>P: Log device login
        A-->>C: Tokens + Device ID
    else Already 3 devices
        A-->>C: Error: Max devices reached
        Note over C: User must logout from another device
    end
    
    Note over C,P: Get Active Devices
    C->>A: GET /auth/devices
    A->>R: Get all device sessions
    R-->>A: Device list with info
    A-->>C: List of active devices
    
    Note over C,P: Logout Specific Device
    C->>A: DELETE /auth/devices/device-id
    A->>R: Remove device session
    A->>R: Blacklist device tokens
    A->>P: Log device logout
    A-->>C: Success
    
    Note over C,P: Logout All Devices
    C->>A: POST /auth/logout-all
    A->>R: Remove all device sessions
    A->>R: Blacklist all user tokens
    A->>P: Log full logout
    A-->>C: Success
    
    Note over C,P: Logout Current Only
    C->>A: POST /auth/logout
    A->>R: Remove current device only
    A->>R: Blacklist current token
    A->>P: Log logout
    A-->>C: Success - other devices remain
```

### Device Session Data Structure in Redis

```
Key: user_sessions:{user_id}
Type: Hash
Fields:
  {device_id_1}: {
    "deviceName": "Chrome on Windows",
    "deviceType": "WEB",
    "ipAddress": "192.168.1.1",
    "location": "Ho Chi Minh City, VN",
    "refreshToken": "hashed_token",
    "lastActive": "2024-01-15T10:30:00Z",
    "createdAt": "2024-01-10T08:00:00Z"
  }
  {device_id_2}: {...}
  {device_id_3}: {...}
TTL: 7 days (matches refresh token expiry)
```

### Device Management APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/api/auth/devices` | List all active devices/sessions | Yes |
| GET | `/api/auth/devices/current` | Get current device info | Yes |
| DELETE | `/api/auth/devices/{deviceId}` | Logout specific device | Yes |
| POST | `/api/auth/logout` | Logout current device only | Yes |
| POST | `/api/auth/logout-all` | Logout from all devices | Yes |
| POST | `/api/auth/logout-others` | Logout all except current | Yes |

## Database Schema

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : has
    ROLES ||--o{ ROLE_PERMISSIONS : has
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : has
    USERS ||--o{ USER_DEVICES : has
    USERS ||--o{ MFA_SECRETS : has
    USERS ||--o{ AUDIT_LOGS : generates
    USERS ||--o{ LOGIN_ATTEMPTS : has
    USERS ||--o{ OAUTH_ACCOUNTS : has
    USERS ||--o{ PASSWORD_HISTORY : has
    
    USERS {
        uuid id PK
        string email UK
        string password_hash
        string first_name
        string last_name
        boolean enabled
        boolean email_verified
        boolean account_locked
        boolean mfa_enabled
        int max_devices
        timestamp email_verified_at
        timestamp locked_until
        timestamp password_changed_at
        timestamp created_at
        timestamp updated_at
    }
    
    ROLES {
        uuid id PK
        string name UK
        string description
        timestamp created_at
    }
    
    PERMISSIONS {
        uuid id PK
        string name UK
        string resource
        string action
        timestamp created_at
    }
    
    USER_ROLES {
        uuid user_id FK
        uuid role_id FK
    }
    
    ROLE_PERMISSIONS {
        uuid role_id FK
        uuid permission_id FK
    }
    
    USER_DEVICES {
        uuid id PK
        uuid user_id FK
        string device_id UK
        string device_name
        string device_type
        string ip_address
        string location
        string user_agent
        boolean is_trusted
        timestamp last_active_at
        timestamp created_at
    }
    
    MFA_SECRETS {
        uuid id PK
        uuid user_id FK
        string secret_encrypted
        boolean verified
        string backup_codes_encrypted
        timestamp created_at
    }
    
    AUDIT_LOGS {
        uuid id PK
        uuid user_id FK
        string device_id
        string action
        string resource
        string ip_address
        string user_agent
        string details
        boolean success
        timestamp created_at
    }
    
    LOGIN_ATTEMPTS {
        uuid id PK
        uuid user_id FK
        string ip_address
        string device_info
        boolean success
        string failure_reason
        timestamp attempted_at
    }
    
    IP_WHITELIST {
        uuid id PK
        string ip_address UK
        string description
        boolean enabled
        timestamp created_at
    }
    
    VERIFICATION_TOKENS {
        uuid id PK
        uuid user_id FK
        string token_hash UK
        string type
        timestamp expires_at
        timestamp created_at
    }
    
    OAUTH_ACCOUNTS {
        uuid id PK
        uuid user_id FK
        string provider
        string provider_user_id
        string email
        timestamp created_at
    }
    
    PASSWORD_HISTORY {
        uuid id PK
        uuid user_id FK
        string password_hash
        timestamp created_at
    }
```

## Authentication Flow

### JWT Authentication with Refresh Token Rotation

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    
    Note over C,P: Login Flow
    C->>A: POST /auth/login with credentials + device info
    A->>R: Check rate limit and failed attempts
    R-->>A: OK or BLOCKED
    A->>P: Validate credentials
    P-->>A: User data
    A->>R: Check device count < 3
    R-->>A: OK or MAX_REACHED
    A->>R: Clear failed attempts
    A->>R: Store refresh token with device info
    A->>P: Log audit event
    A-->>C: Access Token + Refresh Token + Device ID
    
    Note over C,P: Token Refresh Flow
    C->>A: POST /auth/refresh with refresh token
    A->>R: Validate refresh token exists
    R-->>A: Token valid
    A->>R: Delete old refresh token
    A->>R: Store new refresh token - Rotation
    A->>R: Update device last_active
    A-->>C: New Access Token + New Refresh Token
    
    Note over C,P: Logout Current Device Flow
    C->>A: POST /auth/logout with access token
    A->>R: Add access token to blacklist
    A->>R: Delete current device session
    A->>P: Log audit event
    A-->>C: Success - other devices unaffected
```

### MFA/2FA Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    
    Note over C,P: MFA Setup
    C->>A: POST /auth/mfa/setup
    A->>A: Generate TOTP secret
    A->>P: Store encrypted secret as unverified
    A-->>C: QR Code + Secret + Backup Codes
    
    C->>A: POST /auth/mfa/verify with TOTP code
    A->>P: Get secret and validate code
    A->>P: Mark MFA as verified
    A-->>C: MFA Enabled
    
    Note over C,P: MFA Login
    C->>A: POST /auth/login with credentials
    A->>P: Validate credentials
    A-->>C: MFA Required + Temp Token
    
    C->>A: POST /auth/mfa/validate with TOTP
    A->>P: Validate TOTP code
    A->>R: Check device limit
    A->>R: Store refresh token
    A-->>C: Access Token + Refresh Token
```

### OAuth2 SSO Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant G as Google/Microsoft
    participant P as PostgreSQL
    participant R as Redis
    
    C->>A: GET /oauth2/authorize/google
    A-->>C: Redirect to Google
    C->>G: Authorize
    G-->>C: Redirect with auth code
    C->>A: GET /oauth2/callback/google with code + device info
    A->>G: Exchange code for tokens
    G-->>A: User info + tokens
    A->>P: Find or create user
    A->>R: Check device limit
    A->>R: Store refresh token with device
    A->>P: Log audit event
    A-->>C: Access Token + Refresh Token + Device ID
```

### Email Verification Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    participant E as Email Service
    participant S as SMTP Server
    
    Note over C,S: Registration with Email Verification
    C->>A: POST /auth/register with user data
    A->>P: Check if email exists
    P-->>A: Email available
    A->>A: Validate password policy
    A->>P: Create user with email_verified=false
    A->>A: Generate verification token
    A->>R: Store token with TTL 24h
    A->>E: Send verification email
    E->>S: SMTP send
    A-->>C: Success - Check email for verification link
    
    Note over C,S: Email Verification
    C->>A: GET /auth/verify-email?token=xxx
    A->>R: Validate token exists and not expired
    R-->>A: Token valid
    A->>P: Update user email_verified=true
    A->>R: Delete verification token
    A->>P: Log audit event
    A-->>C: Email verified - You can now login
    
    Note over C,S: Resend Verification Email
    C->>A: POST /auth/resend-verification with email
    A->>P: Find unverified user
    A->>R: Check rate limit for resend
    R-->>A: OK or RATE_LIMITED
    A->>R: Delete old token if exists
    A->>A: Generate new verification token
    A->>R: Store new token with TTL 24h
    A->>E: Send verification email
    E->>S: SMTP send
    A-->>C: Verification email sent
    
    Note over C,S: Login Attempt with Unverified Email
    C->>A: POST /auth/login
    A->>P: Validate credentials
    P-->>A: User data with email_verified=false
    A-->>C: Error 403 - Email not verified
```

### Password Reset Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    participant E as Email Service
    participant S as SMTP Server
    
    Note over C,S: Request Password Reset
    C->>A: POST /auth/forgot-password with email
    A->>R: Check rate limit for password reset requests
    R-->>A: OK or RATE_LIMITED
    A->>P: Find user by email
    P-->>A: User exists
    A->>A: Generate secure reset token
    A->>R: Store reset token with TTL 1h
    A->>E: Send password reset email
    E->>S: SMTP send
    A->>P: Log audit event
    A-->>C: Success - Check email for reset link
    
    Note over C,S: Password reset email not sent if user not found - security
    
    Note over C,S: Reset Password with Token
    C->>A: POST /auth/reset-password with token + new password
    A->>R: Validate reset token exists and not expired
    R-->>A: Token valid + user_id
    A->>A: Validate new password policy
    A->>P: Check password not in last 5 used
    P-->>A: Password OK
    A->>P: Update password hash
    A->>P: Update password_changed_at
    A->>R: Delete reset token
    A->>R: Blacklist all user refresh tokens
    A->>R: Remove all device sessions
    A->>P: Log audit event
    A-->>C: Password reset successful - Please login
    
    Note over C,S: User forced to re-login on all devices
    
    Note over C,S: Expired or Invalid Token
    C->>A: POST /auth/reset-password with invalid token
    A->>R: Validate reset token
    R-->>A: Token not found or expired
    A-->>C: Error 400 - Invalid or expired token
```

### Password Reset Token Structure in Redis

```
Key: password_reset:{token_hash}
Type: String
Value: {
  "userId": "uuid",
  "email": "user@example.com",
  "createdAt": "2024-01-15T10:30:00Z"
}
TTL: 1 hour
```

### Change Password Flow (Authenticated Users)

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth Service
    participant R as Redis
    participant P as PostgreSQL
    
    Note over C,P: Change Password - Authenticated User
    C->>A: POST /auth/change-password with current + new password
    A->>A: Verify JWT token is valid
    A->>P: Get user by ID from token
    P-->>A: User data with password_hash
    A->>A: Verify current password matches
    
    alt Current password incorrect
        A->>P: Log failed attempt
        A-->>C: Error 401 - Current password is incorrect
    else Current password correct
        A->>A: Validate new password policy
        A->>P: Check new password not in last 5 used
        P-->>A: Password history check OK
        A->>P: Update password_hash
        A->>P: Add old password to history
        A->>P: Update password_changed_at
        A->>P: Log audit event
        
        alt Logout from other devices enabled
            A->>R: Blacklist all other device tokens
            A->>R: Remove other device sessions
            A-->>C: Password changed - Other devices logged out
        else Keep other sessions
            A-->>C: Password changed successfully
        end
    end
```

### Change Password Request/Response

```json
// Request: POST /api/auth/change-password
{
  "currentPassword": "oldPassword123!",
  "newPassword": "newSecurePassword456!",
  "confirmPassword": "newSecurePassword456!",
  "logoutOtherDevices": true  // Optional, default: false
}

// Success Response: 200 OK
{
  "message": "Password changed successfully",
  "loggedOutDevices": 2,  // Number of other devices logged out
  "passwordChangedAt": "2024-01-15T10:30:00Z"
}

// Error Response: 400 Bad Request
{
  "error": "VALIDATION_ERROR",
  "message": "New password does not meet requirements",
  "details": [
    "Password must be at least 12 characters",
    "Password must contain at least one special character"
  ]
}
```

## Project Structure

```
auth-service/
├── src/main/java/com/enterprise/auth/
│   ├── AuthApplication.java
│   ├── config/
│   │   ├── SecurityConfig.java
│   │   ├── RedisConfig.java
│   │   ├── JwtConfig.java
│   │   ├── OAuth2Config.java
│   │   └── AuditConfig.java
│   ├── controller/
│   │   ├── AuthController.java
│   │   ├── DeviceController.java
│   │   ├── MfaController.java
│   │   ├── UserController.java
│   │   └── AdminController.java
│   ├── dto/
│   │   ├── request/
│   │   │   ├── LoginRequest.java
│   │   │   ├── RegisterRequest.java
│   │   │   ├── RefreshTokenRequest.java
│   │   │   ├── DeviceInfoRequest.java
│   │   │   ├── ForgotPasswordRequest.java
│   │   │   ├── ResetPasswordRequest.java
│   │   │   ├── ChangePasswordRequest.java
│   │   │   └── MfaVerifyRequest.java
│   │   └── response/
│   │       ├── AuthResponse.java
│   │       ├── DeviceResponse.java
│   │       ├── UserResponse.java
│   │       └── MfaSetupResponse.java
│   ├── entity/
│   │   ├── User.java
│   │   ├── Role.java
│   │   ├── Permission.java
│   │   ├── UserDevice.java
│   │   ├── VerificationToken.java
│   │   ├── MfaSecret.java
│   │   ├── AuditLog.java
│   │   ├── LoginAttempt.java
│   │   ├── IpWhitelist.java
│   │   └── OAuthAccount.java
│   ├── repository/
│   │   ├── UserRepository.java
│   │   ├── RoleRepository.java
│   │   ├── UserDeviceRepository.java
│   │   ├── AuditLogRepository.java
│   │   └── IpWhitelistRepository.java
│   ├── service/
│   │   ├── AuthService.java
│   │   ├── JwtService.java
│   │   ├── MfaService.java
│   │   ├── UserService.java
│   │   ├── DeviceService.java
│   │   ├── EmailService.java
│   │   ├── VerificationService.java
│   │   ├── AuditService.java
│   │   └── OAuth2UserService.java
│   ├── security/
│   │   ├── JwtAuthenticationFilter.java
│   │   ├── JwtTokenProvider.java
│   │   ├── CustomUserDetailsService.java
│   │   ├── OAuth2AuthenticationSuccessHandler.java
│   │   └── CustomAuthenticationEntryPoint.java
│   ├── redis/
│   │   ├── TokenBlacklistService.java
│   │   ├── RateLimiterService.java
│   │   ├── LoginAttemptService.java
│   │   ├── DeviceSessionService.java
│   │   ├── VerificationTokenRedisService.java
│   │   ├── PasswordResetTokenService.java
│   │   └── RefreshTokenRedisService.java
│   ├── validator/
│   │   ├── PasswordPolicyValidator.java
│   │   ├── DeviceLimitValidator.java
│   │   └── IpWhitelistValidator.java
│   ├── exception/
│   │   ├── GlobalExceptionHandler.java
│   │   ├── AuthenticationException.java
│   │   ├── TokenExpiredException.java
│   │   ├── MaxDevicesReachedException.java
│   │   └── RateLimitExceededException.java
│   └── util/
│       ├── SecurityUtils.java
│       ├── DeviceUtils.java
│       └── IpUtils.java
├── src/main/resources/
│   ├── application.yml
│   ├── application-dev.yml
│   ├── application-prod.yml
│   └── db/migration/
│       ├── V1__init_schema.sql
│       └── V2__add_device_management.sql
├── src/test/java/com/enterprise/auth/
│   ├── controller/
│   ├── service/
│   └── integration/
├── docker-compose.yml
├── Dockerfile
└── pom.xml
```

## API Endpoints

### Authentication APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| POST | `/api/auth/register` | Register new user - sends verification email | No |
| GET | `/api/auth/verify-email` | Verify email with token | No |
| POST | `/api/auth/resend-verification` | Resend verification email | No |
| POST | `/api/auth/login` | Login with credentials - requires verified email | No |
| POST | `/api/auth/refresh` | Refresh access token | No |
| POST | `/api/auth/logout` | Logout current device only | Yes |
| POST | `/api/auth/logout-all` | Logout from all devices | Yes |
| POST | `/api/auth/logout-others` | Logout all except current | Yes |
| POST | `/api/auth/forgot-password` | Request password reset | No |
| POST | `/api/auth/reset-password` | Reset password with token | No |
| POST | `/api/auth/change-password` | Change password | Yes |

### Device Management APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/api/auth/devices` | List all active devices | Yes |
| GET | `/api/auth/devices/current` | Get current device info | Yes |
| DELETE | `/api/auth/devices/{deviceId}` | Logout specific device | Yes |
| PUT | `/api/auth/devices/{deviceId}/trust` | Mark device as trusted | Yes |

### MFA APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| POST | `/api/auth/mfa/setup` | Generate MFA secret | Yes |
| POST | `/api/auth/mfa/verify` | Verify and enable MFA | Yes |
| POST | `/api/auth/mfa/validate` | Validate MFA code during login | Partial |
| POST | `/api/auth/mfa/disable` | Disable MFA | Yes |
| GET | `/api/auth/mfa/backup-codes` | Get backup codes | Yes |
| POST | `/api/auth/mfa/backup-codes/regenerate` | Regenerate backup codes | Yes |

### OAuth2 APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/oauth2/authorize/{provider}` | Initiate OAuth2 flow | No |
| GET | `/oauth2/callback/{provider}` | OAuth2 callback | No |
| POST | `/api/auth/oauth/link` | Link OAuth to existing account | Yes |
| DELETE | `/api/auth/oauth/unlink/{provider}` | Unlink OAuth provider | Yes |

### User Management APIs

| Method | Endpoint | Description | Auth Required |
|--------|----------|-------------|---------------|
| GET | `/api/users/me` | Get current user profile | Yes |
| PUT | `/api/users/me` | Update current user profile | Yes |
| GET | `/api/users/{id}` | Get user by ID | Admin |
| GET | `/api/users` | List all users | Admin |
| PUT | `/api/users/{id}/lock` | Lock user account | Admin |
| PUT | `/api/users/{id}/unlock` | Unlock user account | Admin |

## Security Features Implementation

### 1. Password Policy

```java
// Password requirements
- Minimum 12 characters
- At least 1 uppercase letter
- At least 1 lowercase letter
- At least 1 digit
- At least 1 special character
- Not in common password list
- Not similar to email/username
- Password history check - last 5 passwords
```

### 2. Brute Force Protection with Redis

```java
// Configuration
- Max 5 failed attempts before lockout
- Progressive delays: 1s, 2s, 4s, 8s, 16s
- Account lockout duration: 30 minutes
- IP-based rate limiting: 100 requests/minute
- Redis TTL for attempt tracking: 1 hour
```

### 3. JWT Token Configuration

```java
// Access Token
- Algorithm: RS256 with asymmetric keys
- Expiry: 15 minutes
- Claims: userId, email, roles, permissions, deviceId

// Refresh Token
- Algorithm: RS256
- Expiry: 7 days
- Stored in Redis with device info
- Rotation on each use
- Bound to specific device
```

### 4. Rate Limiting Strategy

| Endpoint Pattern | Limit | Window |
|-----------------|-------|--------|
| `/api/auth/login` | 5 | 1 minute |
| `/api/auth/register` | 3 | 1 hour |
| `/api/auth/forgot-password` | 3 | 1 hour |
| `/api/**` | 100 | 1 minute |
| `/api/admin/**` | 50 | 1 minute |

### 5. Multi-Device Limits

```java
// Device management configuration
- Default max devices: 3
- Premium users: 5 devices (configurable per user)
- Oldest session eviction option
- Trusted device feature
```

## Configuration Examples

### application.yml

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/auth_db
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  
  data:
    redis:
      host: localhost
      port: 6379
      password: ${REDIS_PASSWORD}
  
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
            scope: openid,email,profile
          microsoft:
            client-id: ${MS_CLIENT_ID}
            client-secret: ${MS_CLIENT_SECRET}
            scope: openid,email,profile
  
  mail:
    host: ${SMTP_HOST:smtp.gmail.com}
    port: ${SMTP_PORT:587}
    username: ${SMTP_USERNAME}
    password: ${SMTP_PASSWORD}
    properties:
      mail:
        smtp:
          auth: true
          starttls:
            enable: true

jwt:
  access-token:
    expiration: 900000  # 15 minutes
    private-key: ${JWT_PRIVATE_KEY}
    public-key: ${JWT_PUBLIC_KEY}
  refresh-token:
    expiration: 604800000  # 7 days

security:
  password:
    min-length: 12
    require-uppercase: true
    require-lowercase: true
    require-digit: true
    require-special: true
    history-count: 5
  
  rate-limit:
    enabled: true
    default-limit: 100
    default-window: 60
  
  brute-force:
    max-attempts: 5
    lockout-duration: 1800  # 30 minutes
  
  device:
    max-devices: 3
    session-timeout: 604800  # 7 days in seconds
  
  email-verification:
    enabled: true
    token-expiry: 86400  # 24 hours in seconds
    resend-cooldown: 60  # 1 minute between resends
    base-url: ${APP_BASE_URL:http://localhost:8080}
  
  password-reset:
    token-expiry: 3600  # 1 hour in seconds
    request-cooldown: 60  # 1 minute between requests
    force-logout-on-reset: true  # Logout from all devices after reset

app:
  name: Enterprise Auth Service
  support-email: ${SUPPORT_EMAIL:support@example.com}
```

## Docker Compose for Development

```yaml
version: '3.8'
services:
  auth-service:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=dev
      - DB_HOST=postgres
      - REDIS_HOST=redis
    depends_on:
      - postgres
      - redis
  
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: auth_db
      POSTGRES_USER: auth_user
      POSTGRES_PASSWORD: auth_password
    ports:
      - "5432:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data
  
  redis:
    image: redis:7-alpine
    command: redis-server --requirepass redis_password
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data

volumes:
  postgres_data:
  redis_data:
```

## Maven Dependencies

```xml
<dependencies>
    <!-- Spring Boot Starters -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-redis</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-oauth2-client</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-mail</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-thymeleaf</artifactId>
    </dependency>
    
    <!-- Database -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>org.flywaydb</groupId>
        <artifactId>flyway-core</artifactId>
    </dependency>
    
    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>0.12.5</version>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-impl</artifactId>
        <version>0.12.5</version>
        <scope>runtime</scope>
    </dependency>
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-jackson</artifactId>
        <version>0.12.5</version>
        <scope>runtime</scope>
    </dependency>
    
    <!-- MFA/TOTP -->
    <dependency>
        <groupId>com.warrenstrange</groupId>
        <artifactId>googleauth</artifactId>
        <version>1.5.0</version>
    </dependency>
    
    <!-- API Documentation -->
    <dependency>
        <groupId>org.springdoc</groupId>
        <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
        <version>2.3.0</version>
    </dependency>
    
    <!-- Utilities -->
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <optional>true</optional>
    </dependency>
    <dependency>
        <groupId>org.mapstruct</groupId>
        <artifactId>mapstruct</artifactId>
        <version>1.5.5.Final</version>
    </dependency>
    <dependency>
        <groupId>com.github.ua-parser</groupId>
        <artifactId>uap-java</artifactId>
        <version>1.5.4</version>
    </dependency>
    
    <!-- Testing -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-test</artifactId>
        <scope>test</scope>
    </dependency>
    <dependency>
        <groupId>org.springframework.security</groupId>
        <artifactId>spring-security-test</artifactId>
        <scope>test</scope>
    </dependency>
    <dependency>
        <groupId>org.testcontainers</groupId>
        <artifactId>postgresql</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

## Additional Recommendations

### 1. Security Enhancements
- Use **HTTPS** only in production
- Implement **CORS** properly for frontend apps
- Add **CSP headers** for additional security
- Use **HTTP-only, Secure, SameSite cookies** for refresh tokens in web apps
- Implement **request signing** for sensitive operations
- **Device fingerprinting** for enhanced security

### 2. Monitoring and Observability
- Add **Spring Actuator** for health checks
- Integrate with **Prometheus/Grafana** for metrics
- Use **structured logging** with correlation IDs
- Set up **alerting** for suspicious activities
- Monitor **device session counts** per user

### 3. Scalability Considerations
- Use **Redis Cluster** for high availability
- Implement **database connection pooling** with HikariCP
- Consider **read replicas** for PostgreSQL
- Use **async processing** for audit logs
- **Horizontal scaling** with stateless JWT

### 4. DevOps
- Use **Kubernetes** for container orchestration
- Implement **CI/CD pipelines** with GitHub Actions
- Use **HashiCorp Vault** for secrets management
- Set up **Blue/Green deployments** for zero-downtime updates

## Implementation Priority

### Phase 1: Core Authentication
1. Project setup with Spring Boot
2. Database entities and repositories
3. JWT authentication with Spring Security
4. Basic login/logout APIs
5. Email service setup with Thymeleaf templates

### Phase 2: Registration and Email Verification
6. User registration endpoint
7. Email verification token generation
8. Verification email sending
9. Email verification endpoint
10. Resend verification email

### Phase 3: Password Reset
11. Forgot password endpoint
12. Password reset token generation and storage
13. Password reset email sending
14. Reset password endpoint with token validation
15. Force logout from all devices after reset

### Phase 4: Redis Integration
16. Redis configuration
17. Refresh token storage in Redis
18. Token blacklist for logout
19. Rate limiting
20. Email verification and password reset tokens in Redis

### Phase 5: Multi-Device Management
21. Device session tracking
22. Max device limit enforcement
23. Selective logout APIs
24. Device management endpoints

### Phase 6: Security Features
25. Brute force protection
26. Password policies
27. Account lockout
28. Audit logging

### Phase 7: MFA and OAuth
29. TOTP MFA implementation
30. Google OAuth2 integration
31. Microsoft OAuth2 integration

### Phase 8: Polish
32. IP whitelisting
33. Comprehensive testing
34. API documentation
35. Performance optimization
