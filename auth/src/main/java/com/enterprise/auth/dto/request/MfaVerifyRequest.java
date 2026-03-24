package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MFA verification request DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "MFA verification request after login")
public class MfaVerifyRequest {

    @NotBlank(message = "MFA token is required")
    @Schema(description = "Temporary MFA token received from login response", example = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...", requiredMode = Schema.RequiredMode.REQUIRED)
    private String mfaToken;

    @NotBlank(message = "TOTP code is required")
    @Size(min = 6, max = 6, message = "TOTP code must be 6 digits")
    @Schema(description = "6-digit TOTP code from authenticator app", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
    private String totpCode;

    /**
     * Device identifier for session management.
     */
    @Schema(description = "Device identifier for session management", example = "device-abc-123")
    private String deviceId;

    /**
     * Device name for display purposes.
     */
    @Schema(description = "Human-readable device name for display", example = "Chrome on Windows 11")
    private String deviceName;

    /**
     * Device type.
     */
    @Schema(description = "Device type", example = "WEB", allowableValues = {"WEB", "MOBILE_IOS", "MOBILE_ANDROID", "DESKTOP"})
    private String deviceType;
}
