package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Reserve tickets request")
public class ReserveTicketsRequest {

    @NotNull(message = "Event ID is required")
    @Schema(description = "Event ID")
    private UUID eventId;

    @NotNull(message = "Tier ID is required")
    @Schema(description = "Ticket tier ID")
    private UUID tierId;

    @Schema(description = "Specific seat IDs (for assigned seating). If empty, general admission tickets are reserved.")
    private List<UUID> seatIds;

    @Min(value = 1, message = "Quantity must be at least 1")
    @Schema(description = "Number of tickets for general admission (ignored if seatIds provided)", example = "2")
    @Builder.Default
    private Integer quantity = 1;
}
