package com.enterprise.auth.service;

import com.enterprise.auth.config.KafkaConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Kafka consumer that processes booking-related notifications.
 * Sends real-time WebSocket updates and triggers email notifications.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookingNotificationService {

    private final SimpMessagingTemplate messagingTemplate;
    private final EmailService emailService;

    @KafkaListener(topics = KafkaConfig.TOPIC_NOTIFICATION, groupId = "notification-service")
    public void handleNotification(Map<String, Object> message, Acknowledgment ack) {
        try {
            String action = (String) message.get("action");
            String userId = (String) message.get("userId");
            String reservationId = (String) message.get("reservationId");

            log.info("Processing notification: {} for reservation {}", action, reservationId);

            switch (action) {
                case "CONFIRMED" -> {
                    // Send WebSocket notification
                    messagingTemplate.convertAndSendToUser(userId,
                            "/queue/booking-status",
                            Map.of("reservationId", reservationId, "status", "CONFIRMED",
                                    "message", "Your tickets are confirmed!"));

                    // TODO: Send confirmation email via EmailService
                    log.info("Booking confirmed notification sent to user {}", userId);
                }
                case "EXPIRED" -> {
                    messagingTemplate.convertAndSendToUser(userId,
                            "/queue/booking-status",
                            Map.of("reservationId", reservationId, "status", "EXPIRED",
                                    "message", "Your reservation has expired"));
                    log.info("Booking expired notification sent to user {}", userId);
                }
                default -> log.warn("Unknown notification action: {}", action);
            }

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error processing notification: {}", e.getMessage(), e);
            ack.acknowledge(); // Ack to prevent infinite retry loop
        }
    }

    @KafkaListener(topics = KafkaConfig.TOPIC_RESERVATION, groupId = "reservation-events")
    public void handleReservationEvents(Map<String, Object> message, Acknowledgment ack) {
        try {
            String action = (String) message.get("action");
            String reservationId = (String) message.get("reservationId");

            log.info("Processing reservation event: {} for {}", action, reservationId);

            // Forward to WebSocket for real-time UI updates
            String eventId = (String) message.get("eventId");
            if (eventId != null) {
                messagingTemplate.convertAndSend("/topic/events/" + eventId + "/reservations",
                        Map.of("reservationId", reservationId, "action", action));
            }

            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error processing reservation event: {}", e.getMessage(), e);
            ack.acknowledge();
        }
    }
}
