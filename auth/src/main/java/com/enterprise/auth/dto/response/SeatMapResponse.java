package com.enterprise.auth.dto.response;

import com.enterprise.auth.entity.enums.SeatStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Seat map response for an event")
public class SeatMapResponse {

    private UUID eventId;
    private List<SectionInfo> sections;
    private Long totalAvailable;
    private Long totalSeats;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SectionInfo {
        private String section;
        private List<SeatInfo> seats;
        private Long availableCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeatInfo {
        private UUID id;
        private String section;
        private String rowName;
        private Integer seatNumber;
        private SeatStatus status;
        private BigDecimal price;
        private String tierName;
        private UUID tierId;
    }
}
