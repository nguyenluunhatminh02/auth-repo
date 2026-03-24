package com.enterprise.auth.service;

import com.enterprise.auth.config.KafkaConfig;
import com.enterprise.auth.config.TicketProperties;
import com.enterprise.auth.dto.request.InitiatePaymentRequest;
import com.enterprise.auth.dto.response.PaymentResponse;
import com.enterprise.auth.entity.Payment;
import com.enterprise.auth.entity.Reservation;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.entity.enums.PaymentStatus;
import com.enterprise.auth.entity.enums.ReservationStatus;
import com.enterprise.auth.exception.BookingException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.PaymentRepository;
import com.enterprise.auth.repository.ReservationRepository;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;
import com.stripe.param.PaymentIntentCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Payment service integrating with Stripe for secure payment processing.
 * Creates PaymentIntents and handles webhooks for payment confirmation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final RedissonClient redissonClient;
    private final TicketProperties ticketProperties;

    @PostConstruct
    void initStripe() {
        String key = ticketProperties.getPayment().getStripeSecretKey();
        if (key != null && !key.isBlank()) {
            Stripe.apiKey = key;
            log.info("Stripe API initialized");
        } else {
            log.warn("Stripe API key not configured — payments will fail");
        }
    }

    // ── Create Payment Intent ───────────────────────────────────────────

    /**
     * Create a Stripe PaymentIntent for a pending reservation.
     * Returns client_secret for frontend Stripe Elements integration.
     */
    @Transactional
    public PaymentResponse initiatePayment(InitiatePaymentRequest request, User user) {
        Reservation reservation = reservationRepository.findByIdWithDetails(request.getReservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", "id", request.getReservationId()));

        // Validate ownership and status
        if (!reservation.getUser().getId().equals(user.getId())) {
            throw new BookingException("Not authorized to pay for this reservation", HttpStatus.FORBIDDEN);
        }
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new BookingException("Reservation is not in PENDING state", HttpStatus.BAD_REQUEST);
        }
        if (reservation.getExpiresAt().isBefore(Instant.now())) {
            throw new BookingException("Reservation has expired", HttpStatus.GONE, "RESERVATION_EXPIRED");
        }

        // Check for existing payment
        paymentRepository.findByReservationId(reservation.getId())
                .filter(p -> p.getStatus() == PaymentStatus.PROCESSING || p.getStatus() == PaymentStatus.COMPLETED)
                .ifPresent(p -> {
                    throw new BookingException("Payment already in progress", HttpStatus.CONFLICT);
                });

        try {
            // Convert to cents for Stripe
            long amountInCents = reservation.getTotalAmount()
                    .multiply(BigDecimal.valueOf(100)).longValueExact();

            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(amountInCents)
                    .setCurrency(reservation.getCurrency().toLowerCase())
                    .setDescription("Tickets for " + reservation.getEvent().getName())
                    .putMetadata("reservationId", reservation.getId().toString())
                    .putMetadata("userId", user.getId().toString())
                    .putMetadata("eventId", reservation.getEvent().getId().toString())
                    .putMetadata("idempotencyKey", reservation.getId().toString())
                    .setAutomaticPaymentMethods(
                            PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true).build())
                    .build();

            PaymentIntent intent = PaymentIntent.create(params);

            // Save payment record
            Payment payment = Payment.builder()
                    .reservation(reservation)
                    .user(user)
                    .amount(reservation.getTotalAmount())
                    .currency(reservation.getCurrency())
                    .provider("stripe")
                    .providerPaymentId(intent.getId())
                    .providerClientSecret(intent.getClientSecret())
                    .status(PaymentStatus.PROCESSING)
                    .build();
            payment = paymentRepository.save(payment);

            log.info("PaymentIntent {} created for reservation {}", intent.getId(), reservation.getId());

            return mapToResponse(payment);

        } catch (StripeException e) {
            log.error("Stripe error for reservation {}: {}", reservation.getId(), e.getMessage());
            throw new BookingException("Payment processing failed: " + e.getMessage(),
                    HttpStatus.BAD_GATEWAY, "PAYMENT_FAILED");
        }
    }

    // ── Stripe Webhook Handler ──────────────────────────────────────────

    /**
     * Process Stripe webhook events for payment confirmation/failure.
     */
    @Transactional
    public void handleStripeWebhook(String payload, String sigHeader) {
        String webhookSecret = ticketProperties.getPayment().getStripeWebhookSecret();

        com.stripe.model.Event stripeEvent;
        try {
            stripeEvent = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.error("Stripe webhook signature verification failed: {}", e.getMessage());
            throw new BookingException("Invalid webhook signature", HttpStatus.BAD_REQUEST);
        }

        String type = stripeEvent.getType();
        log.info("Stripe webhook received: {}", type);

        if ("payment_intent.succeeded".equals(type)) {
            handlePaymentSucceeded(stripeEvent);
        } else if ("payment_intent.payment_failed".equals(type)) {
            handlePaymentFailed(stripeEvent);
        }
    }

    private void handlePaymentSucceeded(com.stripe.model.Event stripeEvent) {
        PaymentIntent intent = (PaymentIntent) stripeEvent.getDataObjectDeserializer()
                .getObject().orElse(null);
        if (intent == null) return;

        // Distributed lock to prevent duplicate webhook processing
        String lockKey = "lock:payment:webhook:" + intent.getId();
        RLock lock = redissonClient.getLock(lockKey);

        try {
            if (!lock.tryLock(5, 30, TimeUnit.SECONDS)) {
                log.warn("Could not acquire lock for payment webhook: {}", intent.getId());
                return;
            }

            paymentRepository.findByProviderPaymentId(intent.getId()).ifPresent(payment -> {
                // Idempotency: skip if already completed
                if (payment.getStatus() == PaymentStatus.COMPLETED) {
                    log.info("Payment {} already completed, skipping duplicate webhook", payment.getId());
                    return;
                }

                payment.setStatus(PaymentStatus.COMPLETED);
                payment.setCompletedAt(Instant.now());
                paymentRepository.save(payment);

                // Confirm the reservation and lock seats as SOLD
                try {
                    reservationService.confirmReservation(payment.getReservation().getId());
                } catch (Exception e) {
                    log.error("Failed to confirm reservation {} after payment {}: {}",
                            payment.getReservation().getId(), payment.getId(), e.getMessage());
                    // Payment succeeded but reservation confirmation failed
                    // This needs manual intervention - mark for retry
                    payment.setFailureReason("CONFIRMATION_FAILED: " + e.getMessage());
                    paymentRepository.save(payment);
                    return;
                }

                kafkaTemplate.send(KafkaConfig.TOPIC_PAYMENT, intent.getId(), Map.of(
                        "paymentId", payment.getId().toString(),
                        "reservationId", payment.getReservation().getId().toString(),
                        "status", "COMPLETED"
                ));

                log.info("Payment {} completed for reservation {}",
                        payment.getId(), payment.getReservation().getId());
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Interrupted while processing payment webhook: {}", intent.getId());
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private void handlePaymentFailed(com.stripe.model.Event stripeEvent) {
        PaymentIntent intent = (PaymentIntent) stripeEvent.getDataObjectDeserializer()
                .getObject().orElse(null);
        if (intent == null) return;

        paymentRepository.findByProviderPaymentId(intent.getId()).ifPresent(payment -> {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(intent.getLastPaymentError() != null
                    ? intent.getLastPaymentError().getMessage() : "Payment failed");
            paymentRepository.save(payment);

            log.warn("Payment {} failed for reservation {}: {}",
                    payment.getId(), payment.getReservation().getId(), payment.getFailureReason());
        });
    }

    // ── Get Payment Status ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByReservation(UUID reservationId, UUID userId) {
        Payment payment = paymentRepository.findByReservationId(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "reservationId", reservationId));
        if (!payment.getUser().getId().equals(userId)) {
            throw new BookingException("Not authorized", HttpStatus.FORBIDDEN);
        }
        return mapToResponse(payment);
    }

    // ── Mapper ──────────────────────────────────────────────────────────

    private PaymentResponse mapToResponse(Payment p) {
        return PaymentResponse.builder()
                .id(p.getId())
                .reservationId(p.getReservation().getId())
                .amount(p.getAmount())
                .currency(p.getCurrency())
                .status(p.getStatus())
                .clientSecret(p.getProviderClientSecret())
                .providerPaymentId(p.getProviderPaymentId())
                .createdAt(p.getCreatedAt())
                .completedAt(p.getCompletedAt())
                .build();
    }
}
