package com.enterprise.auth.dto.response;

import com.enterprise.auth.entity.enums.ReservationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Reservation response")
public class ReservationResponse {

    private UUID id;
    private UUID eventId;
    private String eventName;
    private String venueName;
    private Instant eventDate;
    private ReservationStatus status;
    private BigDecimal totalAmount;
    private String currency;
    private Integer ticketCount;
    private Instant expiresAt;
    private Instant confirmedAt;
    private List<ItemInfo> items;
    private Long remainingSeconds;
    private Instant createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ItemInfo {
        private UUID id;
        private String tierName;
        private BigDecimal price;
        private String seatLabel;
        private String status;
    }
}
