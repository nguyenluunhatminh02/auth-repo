package com.enterprise.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Ticket tier response")
public class TicketTierResponse {

    private UUID id;
    private String name;
    private String description;
    private BigDecimal price;
    private String currency;
    private Integer totalQuantity;
    private Integer availableQuantity;
    private Integer maxPerUser;
    private Integer sortOrder;
}
