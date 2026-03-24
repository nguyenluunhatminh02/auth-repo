package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Initiate payment request")
public class InitiatePaymentRequest {

    @NotNull(message = "Reservation ID is required")
    @Schema(description = "Reservation ID to pay for")
    private UUID reservationId;
}
