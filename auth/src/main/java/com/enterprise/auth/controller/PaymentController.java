package com.enterprise.auth.controller;

import com.enterprise.auth.dto.request.InitiatePaymentRequest;
import com.enterprise.auth.dto.response.PaymentResponse;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for payment operations.
 * Integrates with Stripe PaymentIntents for secure checkout.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Payment processing and Stripe integration")
public class PaymentController {

    private final PaymentService paymentService;
    private final UserRepository userRepository;

    @PostMapping("/initiate")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Create payment intent",
            description = "Creates a Stripe PaymentIntent. Returns client_secret for frontend Stripe Elements.")
    public ResponseEntity<PaymentResponse> initiatePayment(
            @Valid @RequestBody InitiatePaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", principal.getId()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.initiatePayment(request, user));
    }

    @GetMapping("/reservation/{reservationId}")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Get payment status", description = "Get payment status for a reservation")
    public ResponseEntity<PaymentResponse> getPaymentByReservation(
            @PathVariable UUID reservationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                paymentService.getPaymentByReservation(reservationId, principal.getId()));
    }

    /**
     * Stripe webhook endpoint. No authentication — verified by Stripe signature.
     */
    @PostMapping("/webhook/stripe")
    @Operation(summary = "Stripe webhook", description = "Handles Stripe webhook events (payment_intent.succeeded/failed)")
    public ResponseEntity<String> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        paymentService.handleStripeWebhook(payload, sigHeader);
        return ResponseEntity.ok("OK");
    }
}
