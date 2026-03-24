package com.enterprise.auth.dto.response;

import com.enterprise.auth.entity.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Payment response")
public class PaymentResponse {

    private UUID id;
    private UUID reservationId;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
    private String clientSecret;
    private String providerPaymentId;
    private Instant createdAt;
    private Instant completedAt;
}
