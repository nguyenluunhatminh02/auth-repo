# 06 - API Reference

## Base URL

```
Development: http://localhost:8080/api/v1
Production:  https://api.yourdomain.com/api/v1
```

## Authentication

Hầu hết endpoints yêu cầu JWT Bearer token:
```
Authorization: Bearer <access_token>
```

## Summary

| Controller | Base Path | Endpoints | Public | Auth | Admin |
|------------|-----------|-----------|--------|------|-------|
| Auth | `/api/v1/auth` | 10 | 5 | 5 | 0 |
| Booking | `/api/v1/bookings` | 4 | 0 | 4 | 0 |
| Payment | `/api/v1/payments` | 3 | 1 | 2 | 0 |
| Queue | `/api/v1/queue` | 3 | 0 | 3 | 0 |
| Event | `/api/v1/events` | 9 | 5 | 0 | 4 |
| Device | `/api/v1/devices` | 4 | 0 | 4 | 0 |
| MFA | `/api/v1/mfa` | 4 | 0 | 4 | 0 |
| User | `/api/v1/users` | 2 | 0 | 1 | 1 |
| **Total** | | **39** | **11** | **23** | **5** |

---

## 1. Authentication — `/api/v1/auth`

### 1.1 Login

```
POST /api/v1/auth/login
```

**Auth**: None (public)

**Request Body**:
```json
{
  "email": "user@example.com",       // @NotBlank @Email
  "password": "MyP@ssw0rd",          // @NotBlank
  "deviceId": "browser-uuid",        // optional
  "deviceName": "Chrome on Windows", // optional
  "deviceType": "WEB",               // optional: WEB, MOBILE_IOS, MOBILE_ANDROID, DESKTOP
  "rememberMe": false                // optional, default false
}
```

**Response** `200 OK`:
```json
{
  "accessToken": "eyJhbG...",
  "refreshToken": "eyJhbG...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": {
    "id": "uuid",
    "email": "user@example.com",
    "firstName": "John",
    "lastName": "Doe",
    "profilePicture": null,
    "roles": ["ROLE_USER"],
    "mfaEnabled": false
  },
  "mfaRequired": false,
  "mfaToken": null
}
```

**MFA Required Response** `200`:
```json
{
  "accessToken": null,
  "refreshToken": null,
  "mfaRequired": true,
  "mfaToken": "temporary-mfa-token"
}
```

**Errors**: `401` Invalid credentials, `423` Account locked (brute force protection)

---

### 1.2 Register

```
POST /api/v1/auth/register
```

**Auth**: None (public)

**Request Body**:
```json
{
  "firstName": "John",            // @NotBlank @Size(2-50)
  "lastName": "Doe",              // @NotBlank @Size(2-50)
  "email": "user@example.com",   // @NotBlank @Email
  "password": "MyP@ssw0rd!",     // @NotBlank @Size(8-100)
  "confirmPassword": "MyP@ssw0rd!",  // @NotBlank
  "phoneNumber": "+84912345678"   // optional
}
```

**Response** `201 Created`:
```json
{
  "success": true,
  "message": "Registration successful. Please check your email to verify your account.",
  "data": { /* AuthResponse */ }
}
```

**Errors**: `409` Email already registered, `400` Passwords don't match

---

### 1.3 Verify MFA

```
POST /api/v1/auth/verify-mfa
```

**Auth**: None (public, requires MFA token from login)

**Request Body**:
```json
{
  "mfaToken": "temp-mfa-token",   // @NotBlank
  "totpCode": "123456",           // @NotBlank @Size(6, 6)
  "deviceId": "browser-uuid",     // optional
  "deviceName": "Chrome",         // optional
  "deviceType": "WEB"             // optional
}
```

**Response** `200`: Full `AuthResponse` with tokens

---

### 1.4 Refresh Token

```
POST /api/v1/auth/refresh-token
```

**Auth**: Authenticated

**Request Body**:
```json
{
  "refreshToken": "eyJhbG..."    // @NotBlank
}
```

**Response** `200`: New `AuthResponse` with rotated tokens

---

### 1.5 Logout

```
POST /api/v1/auth/logout
```

**Auth**: Bearer token (required)

**Headers**: `Authorization: Bearer <token>`, `X-Device-Id: <device-id>` (optional)

**Response** `200`:
```json
{
  "success": true,
  "message": "Logged out successfully"
}
```

---

### 1.6 Logout All Devices

```
POST /api/v1/auth/logout-all
```

**Auth**: Bearer token

**Response** `200`:
```json
{
  "success": true,
  "message": "Logged out from all devices"
}
```

---

### 1.7 Verify Email

```
GET /api/v1/auth/verify-email?token={token}
```

**Auth**: None (public)

**Query Params**: `token` (required) — email verification token

**Response** `200`:
```json
{
  "success": true,
  "message": "Email verified successfully"
}
```

---

### 1.8 Forgot Password

```
POST /api/v1/auth/forgot-password
```

**Auth**: None (public)

**Request Body**:
```json
{
  "email": "user@example.com"    // @NotBlank @Email
}
```

**Response** `200`:
```json
{
  "success": true,
  "message": "Password reset instructions sent to your email"
}
```

---

### 1.9 Reset Password

```
POST /api/v1/auth/reset-password
```

**Auth**: None (public)

**Request Body**:
```json
{
  "token": "reset-token",            // @NotBlank
  "newPassword": "NewP@ssw0rd!",     // @NotBlank @Size(8-100)
  "confirmPassword": "NewP@ssw0rd!"  // @NotBlank
}
```

---

### 1.10 Change Password

```
POST /api/v1/auth/change-password
```

**Auth**: Bearer token

**Request Body**:
```json
{
  "currentPassword": "OldP@ss",       // @NotBlank
  "newPassword": "NewP@ssw0rd!",      // @NotBlank @Size(8-100)
  "confirmPassword": "NewP@ssw0rd!",  // @NotBlank
  "logoutAllDevices": true             // optional, default false
}
```

---

## 2. Events — `/api/v1/events`

### 2.1 List Events (Public)

```
GET /api/v1/events?page=0&size=20&sort=eventDate,asc
```

**Auth**: None (public)

**Query Params**:
| Param | Type | Default | Description |
|-------|------|---------|-------------|
| `page` | int | 0 | Page number |
| `size` | int | 20 | Page size |
| `sort` | string | — | Sort field and direction |

**Response** `200`: `Page<EventResponse>`
```json
{
  "content": [
    {
      "id": "event-uuid",
      "name": "Taylor Swift - Eras Tour",
      "description": "The Eras Tour 2026",
      "venue": {
        "id": "venue-uuid",
        "name": "National Stadium",
        "city": "Ho Chi Minh",
        "state": null,
        "country": "VN",
        "capacity": 50000,
        "imageUrl": null
      },
      "artistName": "Taylor Swift",
      "category": "CONCERT",
      "eventDate": "2026-06-15T19:00:00Z",
      "doorsOpenAt": "2026-06-15T17:00:00Z",
      "status": "ON_SALE",
      "totalTickets": 50000,
      "availableTickets": 12345,
      "maxTicketsPerUser": 4,
      "queueEnabled": true,
      "ticketTiers": [ /* TicketTierResponse[] */ ],
      "createdAt": "2026-01-01T00:00:00Z"
    }
  ],
  "totalElements": 42,
  "totalPages": 3,
  "number": 0,
  "size": 20
}
```

---

### 2.2 Search Events (Public)

```
GET /api/v1/events/search?q=taylor&page=0&size=20
```

**Auth**: None (public)

**Query Params**: `q` (required) — search keyword

---

### 2.3 Get Event Detail (Public)

```
GET /api/v1/events/{eventId}
```

**Response** `200`: `EventResponse`

---

### 2.4 Get Ticket Tiers (Public)

```
GET /api/v1/events/{eventId}/tiers
```

**Response** `200`:
```json
[
  {
    "id": "tier-uuid",
    "name": "VIP",
    "description": "Front row access",
    "price": 299.99,
    "currency": "USD",
    "totalQuantity": 500,
    "availableQuantity": 123,
    "maxPerUser": 2,
    "sortOrder": 1
  }
]
```

---

### 2.5 Get Seat Map (Public)

```
GET /api/v1/events/{eventId}/seats
```

**Response** `200`:
```json
{
  "eventId": "event-uuid",
  "sections": [
    {
      "section": "A",
      "availableCount": 42,
      "seats": [
        {
          "id": "seat-uuid",
          "section": "A",
          "rowName": "1",
          "seatNumber": 15,
          "status": "AVAILABLE",
          "price": 299.99,
          "tierName": "VIP",
          "tierId": "tier-uuid"
        }
      ]
    }
  ],
  "totalAvailable": 12345,
  "totalSeats": 50000
}
```

**SeatStatus enum**: `AVAILABLE`, `RESERVED`, `SOLD`, `BLOCKED`

---

### 2.6 Create Event (Admin)

```
POST /api/v1/events
```

**Auth**: `ROLE_ADMIN` required

**Request Body**: `CreateEventRequest` (xem Section Request DTOs)

---

### 2.7 Add Ticket Tier (Admin)

```
POST /api/v1/events/{eventId}/tiers
```

**Auth**: `ROLE_ADMIN` required

---

### 2.8 Publish Event (Admin)

```
POST /api/v1/events/{eventId}/publish
```

**Auth**: `ROLE_ADMIN`

**Response**: Updated `EventResponse` with `status: "PUBLISHED"`

---

### 2.9 Open Sales (Admin)

```
POST /api/v1/events/{eventId}/open-sales
```

**Auth**: `ROLE_ADMIN`

**Response**: Updated `EventResponse` with `status: "ON_SALE"`

---

## 3. Bookings — `/api/v1/bookings`

### 3.1 Reserve Tickets

```
POST /api/v1/bookings/reserve
```

**Auth**: Bearer token

**Request Body**:
```json
{
  "eventId": "event-uuid",    // @NotNull
  "tierId": "tier-uuid",      // @NotNull
  "seatIds": ["seat-1", "seat-2"],  // optional (for assigned seating)
  "quantity": 2                // @Min(1), default 1
}
```

**Response** `201 Created`:
```json
{
  "id": "reservation-uuid",
  "eventId": "event-uuid",
  "eventName": "Taylor Swift - Eras Tour",
  "venueName": "National Stadium",
  "eventDate": "2026-06-15T19:00:00Z",
  "status": "PENDING",
  "totalAmount": 599.98,
  "currency": "USD",
  "ticketCount": 2,
  "expiresAt": "2026-02-11T10:15:00Z",
  "items": [
    {
      "id": "item-uuid",
      "tierName": "VIP",
      "price": 299.99,
      "seatLabel": "A-1-15",
      "status": "RESERVED"
    }
  ],
  "remainingSeconds": 895,
  "createdAt": "2026-02-11T10:00:05Z"
}
```

**Errors**:
| Code | Description |
|------|-------------|
| `409` | `SEAT_ALREADY_RESERVED` — Ghế đã bị đặt |
| `409` | `INSUFFICIENT_TICKETS` — Hết vé |
| `400` | `MAX_TICKETS_EXCEEDED` — Vượt quá giới hạn/user |
| `409` | `EVENT_NOT_ON_SALE` — Event chưa mở bán |

---

### 3.2 List My Reservations

```
GET /api/v1/bookings
```

**Auth**: Bearer token

**Response** `200`: `List<ReservationResponse>`

---

### 3.3 Get Reservation Detail

```
GET /api/v1/bookings/{reservationId}
```

**Auth**: Bearer token (owner only)

---

### 3.4 Cancel Reservation

```
POST /api/v1/bookings/{reservationId}/cancel
```

**Auth**: Bearer token (owner only)

**Response** `200`: Updated `ReservationResponse` with `status: "CANCELLED"`

---

## 4. Payments — `/api/v1/payments`

### 4.1 Initiate Payment

```
POST /api/v1/payments/initiate
```

**Auth**: Bearer token

**Request Body**:
```json
{
  "reservationId": "reservation-uuid"   // @NotNull
}
```

**Response** `201 Created`:
```json
{
  "id": "payment-uuid",
  "reservationId": "reservation-uuid",
  "amount": 599.98,
  "currency": "usd",
  "status": "PENDING",
  "clientSecret": "pi_xxx_secret_yyy",
  "providerPaymentId": "pi_xxx",
  "createdAt": "2026-02-11T10:01:00Z"
}
```

> **Note**: `clientSecret` is used by Stripe.js on frontend to complete payment.

---

### 4.2 Get Payment by Reservation

```
GET /api/v1/payments/reservation/{reservationId}
```

**Auth**: Bearer token

---

### 4.3 Stripe Webhook

```
POST /api/v1/payments/webhook/stripe
```

**Auth**: None (verified by Stripe-Signature header)

**Headers**: `Stripe-Signature: t=xxx,v1=xxx`

**Request Body**: Raw Stripe event payload (JSON string)

**Response** `200`: `"OK"`

**Handled Events**:
- `payment_intent.succeeded` → Confirm reservation
- `payment_intent.payment_failed` → Mark payment failed

---

## 5. Queue — `/api/v1/queue`

### 5.1 Join Queue

```
POST /api/v1/queue/join/{eventId}
```

**Auth**: Bearer token

**Response** `201 Created`:
```json
{
  "eventId": "event-uuid",
  "eventName": "Taylor Swift - Eras Tour",
  "status": "WAITING",
  "position": 1542,
  "aheadOfYou": 1541,
  "totalInQueue": 5000,
  "queueToken": "token-uuid",
  "estimatedWaitSeconds": 450,
  "joinedAt": "2026-02-11T10:00:00Z",
  "activatedAt": null,
  "expiresAt": null
}
```

---

### 5.2 Get Queue Position

```
GET /api/v1/queue/position/{eventId}
```

**Auth**: Bearer token

---

### 5.3 Validate Queue Token

```
GET /api/v1/queue/token/{queueToken}
```

**Auth**: Bearer token

---

## 6. Devices — `/api/v1/devices`

### 6.1 List Devices

```
GET /api/v1/devices
```

**Auth**: Bearer token

**Headers**: `X-Device-Id` (optional — marks current device)

**Response** `200`:
```json
{
  "success": true,
  "data": [
    {
      "id": "device-uuid",
      "deviceId": "browser-fingerprint",
      "deviceName": "Chrome on Windows",
      "deviceType": "WEB",
      "browser": "Chrome 120",
      "operatingSystem": "Windows 11",
      "ipAddress": "192.168.1.1",
      "location": "Ho Chi Minh, VN",
      "currentDevice": true,
      "trusted": false,
      "lastActiveAt": "2026-02-11T10:00:00Z",
      "createdAt": "2026-01-01T00:00:00Z"
    }
  ]
}
```

---

### 6.2 Remove Device

```
DELETE /api/v1/devices/{deviceId}
```

**Auth**: Bearer token

---

### 6.3 Remove All Other Devices

```
DELETE /api/v1/devices/others
```

**Auth**: Bearer token

**Headers**: `X-Device-Id` (required — identifies current device to keep)

---

### 6.4 Trust Device

```
POST /api/v1/devices/{deviceId}/trust
```

**Auth**: Bearer token

---

## 7. MFA — `/api/v1/mfa`

### 7.1 Setup MFA

```
POST /api/v1/mfa/setup
```

**Auth**: Bearer token

**Response** `200`:
```json
{
  "secret": "BASE32ENCODEDKEY",
  "qrCodeImage": "data:image/png;base64,iVBOR...",
  "manualEntryKey": "ABCD EFGH IJKL MNOP",
  "backupCodes": ["12345678", "87654321", "..."]
}
```

---

### 7.2 Confirm MFA Setup

```
POST /api/v1/mfa/setup/confirm
```

**Auth**: Bearer token

**Request Body**:
```json
{
  "totpCode": "123456",          // @NotBlank @Size(6, 6)
  "secret": "BASE32ENCODEDKEY"   // @NotBlank
}
```

---

### 7.3 Disable MFA

```
DELETE /api/v1/mfa/disable?totpCode=123456
```

**Auth**: Bearer token

**Query Params**: `totpCode` (required)

---

### 7.4 MFA Status

```
GET /api/v1/mfa/status
```

**Auth**: Bearer token

**Response** `200`:
```json
{
  "success": true,
  "data": true
}
```

---

## 8. Users — `/api/v1/users`

### 8.1 Get My Profile

```
GET /api/v1/users/me
```

**Auth**: Bearer token

**Response** `200`:
```json
{
  "success": true,
  "data": {
    "id": "user-uuid",
    "email": "user@example.com",
    "firstName": "John",
    "lastName": "Doe",
    "phoneNumber": "+84912345678",
    "profilePicture": null,
    "enabled": true,
    "emailVerified": true,
    "mfaEnabled": false,
    "roles": ["ROLE_USER"],
    "createdAt": "2026-01-01T00:00:00Z",
    "updatedAt": "2026-02-01T00:00:00Z",
    "lastLoginAt": "2026-02-11T10:00:00Z"
  }
}
```

---

### 8.2 Get User by ID (Admin)

```
GET /api/v1/users/{id}
```

**Auth**: `ROLE_ADMIN` required

---

## Error Response Format

Tất cả errors trả về cùng format:

```json
{
  "timestamp": "2026-02-11T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/auth/register",
  "fieldErrors": [
    {
      "field": "email",
      "message": "must be a well-formed email address",
      "rejectedValue": "invalid-email"
    }
  ],
  "details": {}
}
```

### Common HTTP Status Codes

| Code | Meaning |
|------|---------|
| `200` | Success |
| `201` | Created (new resource) |
| `400` | Bad Request (validation failed) |
| `401` | Unauthorized (invalid/missing token) |
| `403` | Forbidden (insufficient role) |
| `404` | Not Found |
| `409` | Conflict (duplicate, seat taken, etc.) |
| `423` | Locked (account locked) |
| `429` | Too Many Requests (rate limited) |
| `500` | Internal Server Error |

---

## Enums Reference

### EventCategory
`CONCERT`, `SPORTS`, `THEATER`, `COMEDY`, `FESTIVAL`, `CONFERENCE`, `OTHER`

### EventStatus
`DRAFT`, `PUBLISHED`, `ON_SALE`, `SOLD_OUT`, `CANCELLED`, `COMPLETED`

### ReservationStatus
`PENDING`, `CONFIRMED`, `CANCELLED`, `EXPIRED`

### PaymentStatus
`PENDING`, `COMPLETED`, `FAILED`, `REFUNDED`, `CONFIRMATION_FAILED`

### QueueStatus
`WAITING`, `ACTIVE`, `COMPLETED`, `EXPIRED`

### SeatStatus
`AVAILABLE`, `RESERVED`, `SOLD`, `BLOCKED`

---

## WebSocket Endpoints

### STOMP Configuration

```
WebSocket URL: ws://localhost:8080/ws
SockJS fallback: http://localhost:8080/ws
```

### Subscribe Channels

| Channel | Auth | Content |
|---------|------|---------|
| `/topic/events/{eventId}/seats` | None | Real-time seat map updates |
| `/topic/events/{eventId}/queue` | None | Queue stats broadcast |
| `/user/{userId}/queue/position` | Bearer | Personal queue position update |
