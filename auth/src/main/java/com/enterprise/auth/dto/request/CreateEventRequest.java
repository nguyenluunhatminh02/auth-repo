package com.enterprise.auth.dto.request;

import com.enterprise.auth.entity.enums.EventCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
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
@Schema(description = "Create event request")
public class CreateEventRequest {

    @NotBlank(message = "Event name is required")
    @Size(max = 500)
    @Schema(description = "Event name", example = "Taylor Swift - Eras Tour 2026")
    private String name;

    @Schema(description = "Event description")
    private String description;

    @NotNull(message = "Venue ID is required")
    @Schema(description = "Venue ID")
    private UUID venueId;

    @Schema(description = "Artist or performer name", example = "Taylor Swift")
    private String artistName;

    @NotNull(message = "Category is required")
    @Schema(description = "Event category")
    private EventCategory category;

    @NotNull(message = "Event date is required")
    @Schema(description = "Event date and time")
    private Instant eventDate;

    @Schema(description = "Doors open time")
    private Instant doorsOpenAt;

    @Schema(description = "Cover image URL")
    private String coverImageUrl;

    @Schema(description = "When tickets go on sale")
    private Instant onSaleAt;

    @Schema(description = "When presale starts")
    private Instant presaleAt;

    @Min(1) @Max(20)
    @Schema(description = "Max tickets per user", example = "4")
    @Builder.Default
    private Integer maxTicketsPerUser = 4;

    @Schema(description = "Whether queue system is enabled for flash sales")
    @Builder.Default
    private Boolean queueEnabled = false;
}
