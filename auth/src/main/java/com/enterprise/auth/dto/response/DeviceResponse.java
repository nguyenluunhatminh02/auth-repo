package com.enterprise.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Device response DTO for multi-device management.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Device/session information for multi-device management")
public class DeviceResponse {

    @Schema(description = "Device record unique identifier (UUID)", example = "550e8400-e29b-41d4-a716-446655440000")
    private String id;

    @Schema(description = "Device identifier used for session management", example = "device-abc-123")
    private String deviceId;

    @Schema(description = "Human-readable device name", example = "Chrome on Windows 11")
    private String deviceName;

    @Schema(description = "Device type", example = "WEB", allowableValues = {"WEB", "MOBILE_IOS", "MOBILE_ANDROID", "DESKTOP"})
    private String deviceType;

    @Schema(description = "Browser name and version", example = "Chrome 120")
    private String browser;

    @Schema(description = "Operating system name", example = "Windows 11")
    private String operatingSystem;

    @Schema(description = "IP address of the device", example = "192.168.1.1")
    private String ipAddress;

    @Schema(description = "Approximate location based on IP", example = "New York, US")
    private String location;

    @Schema(description = "Whether this is the current device making the request", example = "true")
    private boolean currentDevice;

    @Schema(description = "Whether this device is marked as trusted", example = "true")
    private boolean trusted;

    @Schema(description = "Last activity timestamp", example = "2024-01-15T10:30:00Z")
    private Instant lastActiveAt;

    @Schema(description = "Device registration timestamp", example = "2024-01-01T00:00:00Z")
    private Instant createdAt;
}
