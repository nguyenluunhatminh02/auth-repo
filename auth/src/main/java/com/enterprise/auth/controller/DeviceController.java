package com.enterprise.auth.controller;

import com.enterprise.auth.config.swagger.CommonApiResponses.*;
import com.enterprise.auth.dto.response.ApiResponse;
import com.enterprise.auth.dto.response.DeviceResponse;
import com.enterprise.auth.dto.response.ErrorResponse;
import com.enterprise.auth.entity.UserDevice;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.DeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST Controller for device management.
 * Allows users to view, remove, and trust devices across their sessions.
 * 
 * <p>Uses composite Swagger annotations from {@code CommonApiResponses} to reduce code duplication.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
@Tag(name = "Devices", description = "Multi-device session management endpoints - view, remove, and trust devices")
@SecurityRequirement(name = "Bearer Authentication")
public class DeviceController {

    private final DeviceService deviceService;

    @GetMapping
    @Operation(
        summary = "List All Devices",
        description = "Get a list of all active devices/sessions for the current user. Shows device info, browser, OS, location, and last activity."
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Unauthorized - invalid or missing token",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "List of devices retrieved successfully",
        content = @Content(
            mediaType = "application/json",
            array = @ArraySchema(schema = @Schema(implementation = DeviceResponse.class)),
            examples = @ExampleObject(
                value = "{\"success\":true,\"data\":[{\"id\":\"550e8400-e29b-41d4-a716-446655440000\",\"deviceId\":\"device-123\",\"deviceName\":\"Chrome on Windows\",\"deviceType\":\"WEB\",\"browser\":\"Chrome 120\",\"operatingSystem\":\"Windows 11\",\"ipAddress\":\"192.168.1.1\",\"location\":\"New York, US\",\"currentDevice\":true,\"trusted\":true,\"lastActiveAt\":\"2024-01-15T10:30:00Z\",\"createdAt\":\"2024-01-01T00:00:00Z\"}]}"
            )
        )
    )
    public ResponseEntity<ApiResponse<List<DeviceResponse>>> getDevices(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Parameter(description = "Current device ID from header")
            @RequestHeader(value = "X-Device-Id", required = false) String currentDeviceId) {
        
        log.debug("Getting devices for user: {}", userPrincipal.getEmail());
        List<UserDevice> devices = deviceService.getActiveDevices(userPrincipal.getId());
        List<DeviceResponse> response = devices.stream()
                .map(device -> mapToDeviceResponse(device, currentDeviceId))
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @DeleteMapping("/{deviceId}")
    @Operation(
        summary = "Remove Device",
        description = "Remove a specific device and invalidate its session. The user will be logged out from that device."
    )
    @DeviceEndpoint  // Replaces 400, 401, 404 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Device removed successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> removeDevice(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Parameter(description = "Device ID to remove", required = true)
            @PathVariable String deviceId) {
        
        log.info("Removing device {} for user: {}", deviceId, userPrincipal.getEmail());
        deviceService.deactivateDevice(userPrincipal.getId(), deviceId);
        return ResponseEntity.ok(ApiResponse.success("Device removed successfully"));
    }

    @DeleteMapping("/others")
    @Operation(
        summary = "Remove All Other Devices",
        description = "Remove all devices except the current one. The user will be logged out from all other devices."
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "All other devices removed successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> removeOtherDevices(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Parameter(description = "Current device ID to keep", required = true)
            @RequestHeader("X-Device-Id") String currentDeviceId) {
        
        log.info("Removing all other devices for user: {}", userPrincipal.getEmail());
        deviceService.deactivateOtherDevices(userPrincipal.getId(), currentDeviceId);
        return ResponseEntity.ok(ApiResponse.success("All other devices removed"));
    }

    @PostMapping("/{deviceId}/trust")
    @Operation(
        summary = "Trust Device",
        description = "Mark a device as trusted. Trusted devices may have enhanced permissions or skip certain security checks like MFA on subsequent logins."
    )
    @DeviceEndpoint  // Replaces 400, 401, 404 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Device marked as trusted",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> trustDevice(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Parameter(description = "Device ID to trust", required = true)
            @PathVariable String deviceId) {
        
        log.info("Trusting device {} for user: {}", deviceId, userPrincipal.getEmail());
        deviceService.trustDevice(userPrincipal.getId(), deviceId);
        return ResponseEntity.ok(ApiResponse.success("Device marked as trusted"));
    }

    /**
     * Map UserDevice entity to DeviceResponse DTO.
     */
    private DeviceResponse mapToDeviceResponse(UserDevice device, String currentDeviceId) {
        return DeviceResponse.builder()
                .id(device.getId().toString())
                .deviceId(device.getDeviceId())
                .deviceName(device.getDeviceName())
                .deviceType(device.getDeviceType())
                .browser(device.getBrowser())
                .operatingSystem(device.getOperatingSystem())
                .ipAddress(device.getIpAddress())
                .location(device.getLocation())
                .currentDevice(device.getDeviceId().equals(currentDeviceId))
                .trusted(device.isTrusted())
                .lastActiveAt(device.getLastActiveAt())
                .createdAt(device.getCreatedAt())
                .build();
    }
}
