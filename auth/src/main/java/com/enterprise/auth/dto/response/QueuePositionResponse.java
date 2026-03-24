package com.enterprise.auth.dto.response;

import com.enterprise.auth.entity.enums.QueueStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Queue position response")
public class QueuePositionResponse {

    private UUID eventId;
    private String eventName;
    private QueueStatus status;
    private Integer position;
    private Long aheadOfYou;
    private Long totalInQueue;
    private String queueToken;
    private Long estimatedWaitSeconds;
    private Instant joinedAt;
    private Instant activatedAt;
    private Instant expiresAt;
}
