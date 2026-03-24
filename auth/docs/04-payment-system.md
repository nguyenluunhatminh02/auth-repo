# 04 - Payment System (Stripe Integration)

## Tổng quan

Payment system tích hợp Stripe PaymentIntents API cho secure payment processing. Sử dụng Stripe webhook để xác nhận payment completion, với distributed lock cho idempotency.

## 1. Payment Flow

```
┌────────┐    initiate    ┌──────────┐   client_secret   ┌──────────┐
│Frontend│──────────────→│  Payment  │─────────────────→│ Stripe   │
│        │               │ Controller│                   │ Elements │
│        │               └──────────┘                   │(Frontend)│
│        │                                              └────┬─────┘
│        │                                                   │
│        │               ┌──────────┐    webhook        ┌────▼─────┐
│        │←──────────────│  Payment  │←─────────────────│  Stripe  │
│        │  confirmed    │  Service  │                   │ Servers  │
└────────┘               └──────────┘                   └──────────┘
```

## 2. Initiate Payment

**Endpoint**: `POST /api/v1/payments/initiate`

**Request:**
```json
{
  "reservationId": "reservation-uuid"
}
```

### Validation Steps

```java
1. Load reservation with details (JOIN FETCH event, items, seats)
2. Validate ownership: reservation.user.id == currentUser.id
3. Validate status: reservation.status == PENDING
4. Validate not expired: reservation.expiresAt.isAfter(now)
5. Check duplicate: no existing PROCESSING or COMPLETED payment
```

### Stripe PaymentIntent Creation

```java
long amountInCents = totalAmount.multiply(100).longValueExact();

PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
    .setAmount(amountInCents)          // Stripe uses smallest currency unit
    .setCurrency("usd")                // lowercase
    .setDescription("Tickets for {eventName}")
    .putMetadata("reservationId", reservationId)
    .putMetadata("userId", userId)
    .putMetadata("eventId", eventId)
    .putMetadata("idempotencyKey", reservationId)  // prevent duplicate intents
    .setAutomaticPaymentMethods(
        AutomaticPaymentMethods.builder()
            .setEnabled(true).build())
    .build();

PaymentIntent intent = PaymentIntent.create(params);
```

### Payment Record

```java
Payment payment = Payment.builder()
    .reservation(reservation)
    .user(user)
    .amount(totalAmount)
    .currency(currency)
    .provider("stripe")
    .providerPaymentId(intent.getId())         // pi_xxx
    .providerClientSecret(intent.getClientSecret()) // pi_xxx_secret_xxx
    .status(PaymentStatus.PROCESSING)
    .build();
```

### Response

```json
{
  "id": "payment-uuid",
  "reservationId": "reservation-uuid",
  "amount": 250.00,
  "currency": "USD",
  "status": "PROCESSING",
  "clientSecret": "pi_xxx_secret_xxx",
  "providerPaymentId": "pi_xxx",
  "createdAt": "2026-02-11T10:30:00Z"
}
```

Frontend sử dụng `clientSecret` với Stripe Elements/PaymentSheet.

## 3. Stripe Webhook Handler

**Endpoint**: `POST /api/v1/payments/webhook/stripe`

```
Headers:
  Content-Type: application/json
  Stripe-Signature: t=timestamp,v1=signature
```

### Security: No Authentication Required
- Webhook endpoint bypass JWT authentication
- Verified bằng **Stripe signature** (HMAC)
- Config: `ticket.payment.stripe-webhook-secret`

### Signature Verification

```java
com.stripe.model.Event stripeEvent = Webhook.constructEvent(
    payload, sigHeader, webhookSecret);
// Throws SignatureVerificationException nếu invalid
```

### Handled Events

| Stripe Event | Action |
|-------------|--------|
| `payment_intent.succeeded` | Confirm reservation, mark seats SOLD |
| `payment_intent.payment_failed` | Record failure reason |

### Payment Success Handler (Idempotent)

```java
private void handlePaymentSucceeded(Event stripeEvent) {
    PaymentIntent intent = deserialize(stripeEvent);
    
    // 1. Distributed lock for webhook idempotency
    RLock lock = redissonClient.getLock("lock:payment:webhook:" + intent.getId());
    lock.tryLock(5, 30, TimeUnit.SECONDS);
    
    // 2. Find payment record
    Payment payment = paymentRepository.findByProviderPaymentId(intent.getId());
    
    // 3. Idempotency check: skip if already completed
    if (payment.getStatus() == PaymentStatus.COMPLETED) {
        log.info("Already completed, skipping duplicate webhook");
        return;
    }
    
    // 4. Mark payment completed
    payment.setStatus(PaymentStatus.COMPLETED);
    payment.setCompletedAt(Instant.now());
    paymentRepository.save(payment);
    
    // 5. Confirm reservation (seats → SOLD)
    try {
        reservationService.confirmReservation(reservationId);
    } catch (Exception e) {
        // Payment OK but confirmation failed → needs manual intervention
        payment.setFailureReason("CONFIRMATION_FAILED: " + e.getMessage());
        paymentRepository.save(payment);
        return;
    }
    
    // 6. Kafka notification
    kafkaTemplate.send(TOPIC_PAYMENT, intentId, {
        paymentId, reservationId, status: "COMPLETED"
    });
}
```

### Payment Failure Handler

```java
private void handlePaymentFailed(Event stripeEvent) {
    PaymentIntent intent = deserialize(stripeEvent);
    
    Payment payment = paymentRepository.findByProviderPaymentId(intent.getId());
    payment.setStatus(PaymentStatus.FAILED);
    payment.setFailureReason(intent.getLastPaymentError().getMessage());
    paymentRepository.save(payment);
    
    // Note: Reservation stays PENDING until expiry
    // User can retry payment with a new initiation
}
```

## 4. Reservation Confirmation (Post-Payment)

Khi payment thành công, `ReservationService.confirmReservation()`:

```java
1. Load reservation with details
2. Idempotency check: skip if already CONFIRMED
3. Validate status == PENDING
4. Validate not expired
5. Set status = CONFIRMED, confirmedAt = now()
6. Update all seats → SeatStatus.SOLD
7. WebSocket broadcast: seats are SOLD
8. Check if event sold out → update EventStatus.SOLD_OUT
9. Kafka notification → email confirmation + WebSocket
```

## 5. Payment Status Lifecycle

```
┌─────────┐   create    ┌───────────┐
│         │────────────→│ PROCESSING│
│ (init)  │             └─────┬─────┘
└─────────┘                   │
                    ┌─────────┼─────────┐
                    │                   │
              succeeded              failed
                    │                   │
               ┌────▼────┐       ┌─────▼────┐
               │COMPLETED│       │  FAILED   │
               └─────────┘       └──────────┘
```

## 6. Payment Entity

```java
@Entity
@Table(name = "payments")
public class Payment {
    UUID id;
    
    @ManyToOne
    Reservation reservation;      // 1:1 relationship
    
    @ManyToOne
    User user;
    
    BigDecimal amount;            // Original amount
    String currency;              // "USD"
    String provider;              // "stripe"
    String providerPaymentId;     // Stripe PaymentIntent ID: pi_xxx
    String providerClientSecret;  // Frontend Stripe Elements secret
    PaymentStatus status;         // PENDING, PROCESSING, COMPLETED, FAILED, REFUNDED
    String failureReason;         // Error message if failed
    Instant createdAt;
    Instant completedAt;
    Instant updatedAt;
}
```

### Indexes

```sql
idx_payments_reservation (reservation_id)
idx_payments_user (user_id)
idx_payments_status (status)
idx_payments_provider_id (provider_payment_id)
```

## 7. Price Calculation

```java
// Price locked at booking time (không bị ảnh hưởng dynamic pricing)
BigDecimal total = seats.stream()
    .map(Seat::getEffectivePrice)   // priceOverride ?? tier.price ?? 0
    .reduce(BigDecimal.ZERO, BigDecimal::add);

// Stripe amount: dollars → cents
long amountInCents = total.multiply(BigDecimal.valueOf(100)).longValueExact();
// longValueExact() throws ArithmeticException if fractional cents
```

## 8. Configuration

```yaml
ticket:
  payment:
    stripe-secret-key: ${STRIPE_SECRET_KEY:}      # sk_test_xxx or sk_live_xxx
    stripe-webhook-secret: ${STRIPE_WEBHOOK_SECRET:}  # whsec_xxx
    timeout-seconds: 300                            # Payment timeout
```

### Stripe Initialization

```java
@PostConstruct
void initStripe() {
    Stripe.apiKey = ticketProperties.getPayment().getStripeSecretKey();
    // Set globally - Stripe SDK uses static API key
}
```

## 9. Security Considerations

### Webhook Security
- ✅ Stripe signature verification (HMAC SHA-256)
- ✅ No JWT required for webhook endpoint
- ✅ Distributed lock for idempotency (prevent duplicate processing)
- ✅ Idempotency check on payment status

### Payment Integrity
- ✅ Amount calculated server-side (not from frontend)
- ✅ Price locked at booking time (`priceAtBooking`)
- ✅ Reservation ownership verified before payment
- ✅ Reservation expiry checked before payment
- ✅ Duplicate payment prevention (check existing PROCESSING/COMPLETED)

### Error Recovery
- ✅ Payment failed → reservation stays PENDING until manual retry or expiry
- ✅ Confirmation failed after payment → flagged for manual intervention
- ✅ Webhook retry: Stripe retries failed webhooks for up to 3 days

## 10. Frontend Integration

```typescript
// 1. Initiate payment
const { clientSecret } = await api.post('/payments/initiate', { reservationId });

// 2. Use Stripe Elements
const stripe = await loadStripe('pk_test_xxx');
const { error } = await stripe.confirmPayment({
  clientSecret,
  confirmParams: {
    return_url: `${window.location.origin}/checkout/success`,
  },
});

// 3. Stripe webhook automatically triggers backend confirmation
// 4. Frontend polls payment status or listens via WebSocket
```

## 11. Error Codes

| Code | HTTP | Meaning |
|------|------|---------|
| `RESERVATION_EXPIRED` | 410 | Reservation đã hết hạn |
| `PAYMENT_FAILED` | 502 | Stripe API error |
| `BOOKING_ERROR` | 409 | Payment already in progress |
| General 400 | 400 | Invalid webhook signature |
| General 403 | 403 | Not authorized for this reservation |
