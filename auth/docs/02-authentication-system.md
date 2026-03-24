# 02 - Authentication System

## Tổng quan

Hệ thống authentication sử dụng JWT (JSON Web Token) với hỗ trợ cả symmetric (HMAC-HS512) và asymmetric (RSA-256) signing. Tích hợp MFA (TOTP), OAuth2 (Google, Microsoft), brute force protection, và multi-device session management.

## 1. JWT Token Architecture

### Token Types

| Token | Type Claim | Lifetime | Chức năng |
|-------|-----------|----------|-----------|
| **Access Token** | `ACCESS` | 15 phút | Xác thực API requests |
| **Refresh Token** | `REFRESH` | 7 ngày | Lấy access token mới |
| **MFA Token** | `MFA_PENDING` | 5 phút | Pending MFA verification |

### Access Token Claims

```json
{
  "jti": "unique-token-id",
  "sub": "user-uuid",
  "iss": "auth-service",
  "iat": 1707600000,
  "exp": 1707600900,
  "email": "user@example.com",
  "roles": ["ROLE_USER"],
  "authorities": ["ROLE_USER", "PERM_READ_EVENTS"],
  "deviceId": "device-uuid",
  "type": "ACCESS"
}
```

### Signing Strategy

- **Development**: HMAC-HS512 symmetric key (từ `jwt.secret`)
- **Production**: RSA-256 asymmetric keys (từ `jwt.private-key` / `jwt.public-key`)
- `JwtTokenProvider` tự động detect dựa trên config

### File: `JwtTokenProvider.java`

```java
// Constructor auto-detects key type
if (privateKey configured && publicKey configured) {
    useAsymmetricKeys = true;   // RSA-256
} else {
    useAsymmetricKeys = false;  // HMAC-HS512
}
```

## 2. Authentication Flow

### 2.1 Login Flow

```
POST /api/v1/auth/login
{
  "email": "user@example.com",
  "password": "SecureP@ss123",
  "deviceId": "device-uuid",        // optional
  "deviceName": "Chrome on MacOS",  // optional
  "deviceType": "WEB"               // optional  
}
```

**Flow chi tiết:**

```
1. checkBruteForce(email, ip)
   ├── Check Redis: login:locked:<email> → AccountLockedException
   └── Check Redis: login:ip:<ip> → RateLimitExceededException

2. authenticationManager.authenticate(email, password)
   ├── Success → tiếp tục
   └── Failure → recordFailedLogin() → BadCredentialsException

3. Check email verified → EmailNotVerifiedException nếu chưa verify

4. Check account locked → AccountLockedException nếu bị lock

5. recordSuccessfulLogin() → clear failed attempts

6. Check MFA enabled?
   ├── YES → Check trusted device?
   │   ├── Device trusted → generate tokens (skip MFA)
   │   └── Device not trusted → return mfaToken (5 min)
   └── NO → generate tokens

7. Check device limit (max 3 by default)
   ├── Under limit → register device, create session
   └── Over limit → DeviceLimitExceededException

8. Generate accessToken + refreshToken
9. Store refresh token in Redis
10. Update lastLoginAt
11. Audit log: LOGIN_SUCCESS
```

**Response thành công:**
```json
{
  "accessToken": "eyJ...",
  "refreshToken": "eyJ...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": "uuid",
    "email": "user@example.com",
    "firstName": "John",
    "lastName": "Doe",
    "roles": ["ROLE_USER"],
    "mfaEnabled": false
  }
}
```

**Response MFA required:**
```json
{
  "mfaRequired": true,
  "mfaToken": "eyJ..."
}
```

### 2.2 Registration Flow

```
POST /api/v1/auth/register
{
  "email": "user@example.com",
  "password": "SecureP@ss123!",
  "confirmPassword": "SecureP@ss123!",
  "firstName": "John",
  "lastName": "Doe",
  "phoneNumber": "+1234567890"
}
```

**Flow:**
1. Check email uniqueness
2. Validate password == confirmPassword
3. Get default `USER` role
4. Create User entity (emailVerified=false)
5. Save password to history (BCrypt, strength 12)
6. Create email verification token (24h expiry)
7. Send verification email
8. Return user info (no tokens - phải verify email trước)

### 2.3 Token Refresh Flow

```
POST /api/v1/auth/refresh-token
{
  "refreshToken": "eyJ..."
}
```

**Security measures:**
1. Validate JWT signature + expiry
2. Check blacklist (Redis: `token:blacklist:<jti>`)
3. Validate against stored token (Redis: `token:refresh:<userId>:<deviceId>`)
4. Token mismatch → **revoke entire device session** (theft detection)
5. **Rotate refresh token**: blacklist old, generate new
6. Generate new access token

### 2.4 Logout

```
POST /api/v1/auth/logout
Header: Authorization: Bearer <accessToken>
Header: X-Device-Id: <deviceId> (optional)
```

- Blacklist access token trong Redis (TTL = remaining token life)
- Revoke device session (xóa refresh token, deactivate device)

```
POST /api/v1/auth/logout-all
```
- Revoke ALL sessions across ALL devices

## 3. Token Storage (Redis)

```
token:blacklist:<jti>           → "1" (TTL = remaining token life)
token:refresh:<userId>:<deviceId> → tokenId (TTL = refresh expiry)
device:token:<deviceId>         → tokenId
user:sessions:<userId>          → Set{deviceId1, deviceId2, ...} (TTL = 30 days)
```

## 4. Brute Force Protection

### Account-Level Protection
- **Max attempts**: 5 (configurable)
- **Lock duration**: 30 minutes
- Tracker: Redis key `login:failed:<email>` (TTL 15 min)
- Lock: Redis key `login:locked:<email>` (TTL = lock duration)
- Also updates DB: `user.accountLocked = true`, `user.lockedUntil = ...`

### IP-Level Protection
- **Max attempts per IP**: 10 (2x account limit)
- **Window**: 1 minute
- Tracker: Redis key `login:ip:<ipAddress>` (TTL 1 min)
- Returns `429 Too Many Requests` with `Retry-After`

### Login Attempt Audit
- Mọi attempt (success/fail) được lưu vào DB table `login_attempts`
- Fields: email, ipAddress, success, attemptTime, failureReason

## 5. Multi-Factor Authentication (MFA)

### Setup Flow
```
POST /api/v1/mfa/setup  →  { secret, qrCodeImage, backupCodes }
POST /api/v1/mfa/confirm →  { secret, totpCode } → enables MFA
```

### Verification Flow
1. Login returns `mfaToken` (5 min TTL)
2. User submits TOTP code:
```
POST /api/v1/auth/verify-mfa
{ "mfaToken": "eyJ...", "totpCode": "123456", "deviceId": "..." }
```
3. Validates MFA token (type=MFA_PENDING)
4. Verifies TOTP against stored secret
5. Returns full auth tokens

### Backup Codes
- 8 alphanumeric codes generated at setup
- Stored in MFA setup response (user must save)

## 6. OAuth2 Integration

### Supported Providers
- **Google**: OpenID Connect
- **Microsoft**: OpenID Connect via Azure AD

### Flow
1. Frontend redirects to `/oauth2/authorization/{provider}`
2. Provider authenticates user
3. Callback to `/oauth2/callback/{provider}`
4. `CustomOAuth2UserService` extracts user info
5. Creates/links `OAuthAccount` entity
6. Generates JWT tokens
7. Redirects to frontend with tokens

## 7. Password Management

### Password Policy (Passay)
- Min 12 chars, Max 128 chars
- Requires: uppercase, lowercase, digit, special char
- Password history: cannot reuse last 5 passwords
- File: `SecurityProperties.Password`

### Password Reset Flow
```
POST /api/v1/auth/forgot-password → { email }
// Sends reset email (always returns 200 for security)

POST /api/v1/auth/reset-password → { token, newPassword, confirmPassword }
// Validates token, changes password, invalidates token
```

### Password Change
```
POST /api/v1/auth/change-password
{
  "currentPassword": "...",
  "newPassword": "...",
  "confirmPassword": "...",
  "logoutOtherDevices": true  // optional
}
```

## 8. Device/Session Management

### Device Registration
- Mỗi login tạo/update `UserDevice` entity
- Fields: deviceId, deviceName, deviceType, browser, os, ipAddress, lastActiveAt
- User-Agent parsing via `uap-java`

### Session Limits
- Default max 3 devices per user
- Configurable via `security.device.max-devices`
- Vượt quá → `DeviceLimitExceededException` (409)

### Device APIs
```
GET    /api/v1/devices          → List all my devices
DELETE /api/v1/devices/{id}     → Revoke specific device
POST   /api/v1/devices/trust    → Mark device as MFA-trusted
DELETE /api/v1/devices/revoke-others → Revoke all except current
```

## 9. Email Verification

```
GET /api/v1/auth/verify-email?token=<uuid>
```
- Token: UUID, 24h expiry, one-time use
- Marks `user.emailVerified = true`
- User cannot login until email is verified

## 10. JWT Authentication Filter

**File**: `JwtAuthenticationFilter.java`

```
Request → Extract Bearer token → Validate (type=ACCESS)
  → Check blacklist (Redis) → Load UserDetails → Set SecurityContext
```

**Bypassed paths** (no JWT required):
- `/api/v1/auth/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password`
- `/api/v1/auth/oauth2/**`
- `/actuator/**`, `/swagger-ui/**`, `/v3/api-docs/**`

## 11. Security Configuration

**File**: `SecurityConfig.java`

### Public Endpoints
- Auth: login, register, verify-email, forgot/reset password, refresh-token
- Events: list, search, details, tiers, seats (read-only)
- Payments: Stripe webhook
- WebSocket: `/ws/**`
- Swagger + Actuator

### Protected Endpoints
- All other endpoints require valid JWT
- Admin endpoints: `@PreAuthorize("hasRole('ADMIN')")`

### CORS Configuration
- Allowed origins: configurable via `security.cors.allowed-origins`
- Default: localhost:3000, 3001, 5173, 8080, 8081
- Credentials allowed, max-age 3600s

### Session Policy
- `STATELESS` - no server-side sessions, JWT only
