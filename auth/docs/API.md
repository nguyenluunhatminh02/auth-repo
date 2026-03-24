# Enterprise Authentication API Documentation

## Overview

This document provides comprehensive documentation for the Enterprise Authentication System API. The API is built with Spring Boot 3.2.5 and provides enterprise-grade authentication features including JWT tokens, OAuth2, MFA, and multi-device session management.

**Base URL:** `/api/v1`
**Version:** 1.0.0
**Authentication:** Bearer JWT Token

## Table of Contents

1. [Authentication](#authentication)
2. [Endpoints](#endpoints)
   - [Auth Controller](#auth-controller)
   - [MFA Controller](#mfa-controller)
   - [Device Controller](#device-controller)
3. [Request/Response Models](#requestresponse-models)
4. [Error Handling](#error-handling)
5. [Security Features](#security-features)

---

## Authentication

The API uses JWT (JSON Web Token) for authentication. Include the access token in the `Authorization` header:

```
Authorization: Bearer <access_token>
```

### Token Types

| Token Type | Purpose | Default Expiry |
|------------|---------|----------------|
| Access Token | API authentication | 15 minutes |
| Refresh Token | Obtain new access token | 7 days |
| MFA Token | Temporary token for MFA verification | 5 minutes |

---

## Endpoints

### Auth Controller

Base path: `/api/v1/auth`

#### POST /login

Authenticate user with email and password.

**Request Body:**
```json
{
  "email": "user@example.com",
  "password": "SecurePassword123!",
  "deviceId": "optional-device-id",
  "deviceName": "Chrome on Windows",
  "deviceType": "WEB",
  "rememberMe": false
}
```

**Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "email": "user@example.com",
    "firstName": "John",
    "lastName": "Doe",
    "profilePicture": null,
    "roles": ["ROLE_USER"],
    "mfaEnabled": false
  }
}
```

**Response (MFA Required):**
```json
{
  "mfaRequired": true,
  "mfaToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Error Responses:**
- `400 Bad Request` - Invalid input
- `401 Unauthorized` - Invalid credentials
- `423 Locked` - Account locked
- `429 Too Many Requests` - Rate limit exceeded

---

#### POST /register

Register a new user account.

**Request Body:**
```json
{
  "firstName": "John",
  "lastName": "Doe",
  "email": "user@example.com",
  "password": "SecurePassword123!",
  "confirmPassword": "SecurePassword123!",
  "phoneNumber": "+1234567890"
}
```

**Response (201 Created):**
```json
{
  "success": true,
  "message": "Registration successful. Please check your email to verify your account."
}
```

**Error Responses:**
- `400 Bad Request` - Validation errors
- `409 Conflict` - Email already exists

---

#### POST /verify-mfa

Verify MFA code after login.

**Request Body:**
```json
{
  "mfaToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "totpCode": "123456"
}
```

**Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": { ... }
}
```

**Error Responses:**
- `401 Unauthorized` - Invalid MFA code

---

#### POST /refresh-token

Refresh access token using refresh token.

**Request Body:**
```json
{
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

**Error Responses:**
- `401 Unauthorized` - Invalid or expired refresh token

---

#### POST /logout

🔒 **Requires Authentication**

Logout from current device.

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Successfully logged out"
}
```

---

#### POST /logout-all

🔒 **Requires Authentication**

Logout from all devices.

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Successfully logged out from all devices"
}
```

---

#### GET /verify-email

Verify email address with token.

**Query Parameters:**
- `token` (required): Email verification token

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Email verified successfully"
}
```

**Error Responses:**
- `400 Bad Request` - Invalid or expired token

---

#### POST /forgot-password

Request password reset email.

**Request Body:**
```json
{
  "email": "user@example.com"
}
```

**Response (200 OK):**
```json
{
  "success": true,
  "message": "If the email exists, a password reset link has been sent"
}
```

---

#### POST /reset-password

Reset password with token.

**Request Body:**
```json
{
  "token": "reset-token-from-email",
  "newPassword": "NewSecurePassword123!",
  "confirmPassword": "NewSecurePassword123!"
}
```

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Password reset successful"
}
```

**Error Responses:**
- `400 Bad Request` - Invalid token or password validation failed

---

#### POST /change-password

🔒 **Requires Authentication**

Change password for authenticated user.

**Request Body:**
```json
{
  "currentPassword": "OldPassword123!",
  "newPassword": "NewSecurePassword123!",
  "confirmPassword": "NewSecurePassword123!",
  "logoutAllDevices": false
}
```

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Password changed successfully"
}
```

**Error Responses:**
- `400 Bad Request` - Invalid current password or password validation failed

---

### MFA Controller

Base path: `/api/v1/mfa`

All endpoints require authentication.

#### POST /setup

🔒 **Requires Authentication**

Initialize MFA setup.

**Response (200 OK):**
```json
{
  "secret": "JBSWY3DPEHPK3PXP",
  "qrCodeImage": "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgA...",
  "manualEntryKey": "JBSW Y3DP EHPK 3PXP",
  "backupCodes": [
    "A1B2C3D4",
    "E5F6G7H8",
    "I9J0K1L2",
    "M3N4O5P6",
    "Q7R8S9T0"
  ]
}
```

---

#### POST /setup/confirm

🔒 **Requires Authentication**

Confirm MFA setup with TOTP code.

**Request Body:**
```json
{
  "totpCode": "123456"
}
```

**Response (200 OK):**
```json
{
  "success": true,
  "message": "MFA enabled successfully"
}
```

**Error Responses:**
- `400 Bad Request` - Invalid TOTP code

---

#### DELETE /disable

🔒 **Requires Authentication**

Disable MFA for the account.

**Response (200 OK):**
```json
{
  "success": true,
  "message": "MFA disabled successfully"
}
```

---

#### GET /status

🔒 **Requires Authentication**

Get MFA status.

**Response (200 OK):**
```json
{
  "success": true,
  "data": true
}
```

---

### Device Controller

Base path: `/api/v1/devices`

All endpoints require authentication.

#### GET /

🔒 **Requires Authentication**

List all devices for the current user.

**Response (200 OK):**
```json
{
  "success": true,
  "data": [
    {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "deviceId": "device-123",
      "deviceName": "Chrome on Windows",
      "deviceType": "WEB",
      "browser": "Chrome 120",
      "operatingSystem": "Windows 11",
      "ipAddress": "192.168.1.1",
      "location": "New York, US",
      "currentDevice": true,
      "trusted": true,
      "lastActiveAt": "2024-01-15T10:30:00Z",
      "createdAt": "2024-01-01T00:00:00Z"
    }
  ]
}
```

---

#### DELETE /{deviceId}

🔒 **Requires Authentication**

Remove a specific device (logout from that device).

**Path Parameters:**
- `deviceId`: Device identifier

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Device removed successfully"
}
```

---

#### DELETE /others

🔒 **Requires Authentication**

Remove all other devices except current.

**Response (200 OK):**
```json
{
  "success": true,
  "message": "All other devices removed"
}
```

---

#### POST /{deviceId}/trust

🔒 **Requires Authentication**

Mark a device as trusted.

**Path Parameters:**
- `deviceId`: Device identifier

**Response (200 OK):**
```json
{
  "success": true,
  "message": "Device marked as trusted"
}
```

---

## Request/Response Models

### Login Request

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| email | string | Yes | User email address |
| password | string | Yes | User password |
| deviceId | string | No | Device identifier (auto-generated if not provided) |
| deviceName | string | No | Human-readable device name |
| deviceType | string | No | Device type (WEB, MOBILE_IOS, MOBILE_ANDROID, DESKTOP) |
| rememberMe | boolean | No | Extended session flag |

### Register Request

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| firstName | string | Yes | First name (2-50 chars) |
| lastName | string | Yes | Last name (2-50 chars) |
| email | string | Yes | Valid email address |
| password | string | Yes | Password (8-100 chars, must meet policy) |
| confirmPassword | string | Yes | Password confirmation |
| phoneNumber | string | No | Phone number |

### Auth Response

| Field | Type | Description |
|-------|------|-------------|
| accessToken | string | JWT access token |
| refreshToken | string | JWT refresh token |
| tokenType | string | Always "Bearer" |
| expiresIn | number | Access token expiry in seconds |
| user | UserInfo | User information object |
| mfaRequired | boolean | If true, MFA verification needed |
| mfaToken | string | Temporary token for MFA verification |

### Error Response

| Field | Type | Description |
|-------|------|-------------|
| timestamp | string | ISO 8601 timestamp |
| status | number | HTTP status code |
| error | string | Error type |
| message | string | Error message |
| path | string | Request path |
| fieldErrors | array | Validation field errors |
| details | object | Additional error details |

---

## Error Handling

The API returns consistent error responses:

### HTTP Status Codes

| Code | Description |
|------|-------------|
| 200 | Success |
| 201 | Created |
| 400 | Bad Request - Invalid input |
| 401 | Unauthorized - Invalid or missing token |
| 403 | Forbidden - Insufficient permissions |
| 404 | Not Found - Resource not found |
| 409 | Conflict - Resource already exists |
| 423 | Locked - Account locked |
| 429 | Too Many Requests - Rate limit exceeded |
| 500 | Internal Server Error |

### Validation Error Example

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 400,
  "error": "Validation Error",
  "message": "Invalid request parameters",
  "path": "/api/v1/auth/register",
  "fieldErrors": [
    {
      "field": "email",
      "message": "Invalid email format",
      "rejectedValue": "invalid-email"
    }
  ]
}
```

### Authentication Error Example

```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "status": 401,
  "error": "Unauthorized",
  "message": "Invalid credentials",
  "path": "/api/v1/auth/login"
}
```

---

## Security Features

### Password Policy

Passwords must meet the following requirements:

- Minimum 8 characters
- Maximum 100 characters
- At least 1 uppercase letter
- At least 1 lowercase letter
- At least 1 digit
- At least 1 special character (!@#$%^&*()_+-=[]{}|;:,.<>?)
- Cannot reuse last 5 passwords

### Brute Force Protection

- Account locked after 5 failed login attempts
- Lock duration: 30 minutes
- Progressive delay between attempts

### Rate Limiting

- IP-based rate limiting
- Maximum requests per minute configurable
- Returns 429 status when exceeded

### Multi-Device Session Management

- Maximum 3 concurrent sessions per user
- Oldest session automatically removed when limit exceeded
- Device tracking with location and browser info

### MFA (Multi-Factor Authentication)

- TOTP-based (compatible with Google Authenticator, Authy, etc.)
- 5 backup codes generated on setup
- QR code for easy setup

---

## OAuth2 / SSO

The API supports OAuth2 authentication with:

- **Google** - `/oauth2/authorization/google`
- **Microsoft** - `/oauth2/authorization/microsoft`

### OAuth2 Flow

1. Redirect user to OAuth2 authorization URL
2. User authenticates with provider
3. Callback redirects to `/api/v1/oauth2/callback/{provider}`
4. Tokens returned in redirect URL

---

## Swagger UI

Interactive API documentation is available at:

- **Development:** `http://localhost:8080/swagger-ui.html`
- **Production:** `https://api.example.com/swagger-ui.html`

OpenAPI specification: `/v3/api-docs`

---

## Examples

### cURL Examples

**Login:**
```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "user@example.com",
    "password": "Password123!"
  }'
```

**Access Protected Resource:**
```bash
curl -X GET http://localhost:8080/api/v1/devices \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**Refresh Token:**
```bash
curl -X POST http://localhost:8080/api/v1/auth/refresh-token \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9..."
  }'
```

---

## Changelog

### v1.0.0 (2024-01)
- Initial release
- JWT authentication with RSA256
- OAuth2 support (Google, Microsoft)
- MFA/2FA with TOTP
- Multi-device session management
- Brute force protection
- Rate limiting
- Password policies
- Audit logging
