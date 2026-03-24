package com.enterprise.auth.dto.response;

import com.enterprise.auth.entity.enums.EventCategory;
import com.enterprise.auth.entity.enums.EventStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Event response")
public class EventResponse {

    private UUID id;
    private String name;
    private String description;
    private VenueInfo venue;
    private String artistName;
    private EventCategory category;
    private Instant eventDate;
    private Instant doorsOpenAt;
    private EventStatus status;
    private String coverImageUrl;
    private Integer totalTickets;
    private Integer availableTickets;
    private Instant onSaleAt;
    private Instant presaleAt;
    private Integer maxTicketsPerUser;
    private Boolean queueEnabled;
    private List<TicketTierResponse> ticketTiers;
    private Instant createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class VenueInfo {
        private UUID id;
        private String name;
        private String city;
        private String state;
        private String country;
        private Integer capacity;
        private String imageUrl;
    }
}
