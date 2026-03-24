package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Create ticket tier request")
public class CreateTicketTierRequest {

    @NotBlank(message = "Tier name is required")
    @Schema(description = "Tier name", example = "VIP Floor")
    private String name;

    @Schema(description = "Tier description")
    private String description;

    @NotNull(message = "Price is required")
    @Schema(description = "Ticket price", example = "299.99")
    private BigDecimal price;

    @Schema(description = "Currency code", example = "USD")
    @Builder.Default
    private String currency = "USD";

    @NotNull(message = "Total quantity is required")
    @Schema(description = "Total number of tickets in this tier")
    private Integer totalQuantity;

    @Schema(description = "Max tickets per user for this tier", example = "4")
    @Builder.Default
    private Integer maxPerUser = 4;

    @Schema(description = "Sort order for display", example = "1")
    @Builder.Default
    private Integer sortOrder = 0;
}
