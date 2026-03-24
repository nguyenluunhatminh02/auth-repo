package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Login request DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Login request with email, password, and optional device information")
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Schema(description = "User email address", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    private String email;

    @NotBlank(message = "Password is required")
    @Schema(description = "User password", example = "SecurePassword123!", requiredMode = Schema.RequiredMode.REQUIRED)
    private String password;

    /**
     * Device identifier for multi-device session management.
     * If not provided, a new device ID will be generated.
     */
    @Schema(description = "Device identifier for session management. Auto-generated if not provided.", example = "device-abc-123")
    private String deviceId;

    /**
     * Device name for display purposes (e.g., "Chrome on Windows").
     */
    @Schema(description = "Human-readable device name for display", example = "Chrome on Windows 11")
    private String deviceName;

    /**
     * Device type (WEB, MOBILE_IOS, MOBILE_ANDROID, DESKTOP).
     */
    @Schema(description = "Device type", example = "WEB", allowableValues = {"WEB", "MOBILE_IOS", "MOBILE_ANDROID", "DESKTOP"})
    private String deviceType;

    /**
     * Remember me option for extended session.
     */
    @Schema(description = "If true, extends session duration", example = "false", defaultValue = "false")
    private boolean rememberMe;
}
