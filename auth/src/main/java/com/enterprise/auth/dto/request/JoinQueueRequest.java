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
@Schema(description = "Join queue request")
public class JoinQueueRequest {

    @NotNull(message = "Event ID is required")
    @Schema(description = "Event ID to join queue for")
    private UUID eventId;
}
