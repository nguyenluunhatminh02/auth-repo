package com.enterprise.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for the ticket booking system.
 * Bound to the "ticket" prefix in application.yml.
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "ticket")
public class TicketProperties {

    /** Reservation settings */
    private ReservationConfig reservation = new ReservationConfig();

    /** Queue settings */
    private QueueConfig queue = new QueueConfig();

    /** Payment settings */
    private PaymentConfig payment = new PaymentConfig();

    /** Bot protection settings */
    private BotProtectionConfig botProtection = new BotProtectionConfig();

    @Data
    public static class ReservationConfig {
        /** Time in seconds before a pending reservation expires (default: 10 min) */
        private int expirationSeconds = 600;
        
        /** How often to check for expired reservations in ms */
        private long cleanupIntervalMs = 30000;
        
        /** Maximum seats per reservation */
        private int maxSeatsPerReservation = 6;

        /** Lock timeout in seconds for distributed seat lock */
        private int lockTimeoutSeconds = 15;
    }

    @Data
    public static class QueueConfig {
        /** Number of users to release from queue per batch */
        private int batchSize = 100;
        
        /** Interval between queue processing batches in ms */
        private long processIntervalMs = 5000;
        
        /** How long an active queue slot lasts before expiry (seconds) */
        private int activeSlotDurationSeconds = 900;
        
        /** Minimum users in queue before queue mode activates */
        private int activationThreshold = 50;
    }

    @Data
    public static class PaymentConfig {
        /** Stripe API key */
        private String stripeSecretKey;
        
        /** Stripe webhook secret */
        private String stripeWebhookSecret;
        
        /** Payment processing timeout in seconds */
        private int timeoutSeconds = 300;
    }

    @Data
    public static class BotProtectionConfig {
        /** Enable bot protection checks */
        private boolean enabled = true;
        
        /** Maximum reservation requests per user per minute */
        private int maxRequestsPerMinute = 10;
        
        /** Minimum time between seat selection clicks (ms) */
        private long minInteractionDelayMs = 500;
    }
}
