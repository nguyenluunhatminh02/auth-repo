package com.enterprise.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MFA setup response DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "MFA setup response with secret, QR code, and backup codes")
public class MfaSetupResponse {

    /**
     * Base32 encoded secret key.
     */
    @Schema(description = "Base32 encoded secret key for manual entry", example = "JBSWY3DPEHPK3PXP")
    private String secret;

    /**
     * QR code image as base64 encoded string.
     */
    @Schema(description = "QR code image as base64 encoded PNG for easy scanning with authenticator apps", example = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgA...")
    private String qrCodeImage;

    /**
     * Manual entry key for authenticator apps.
     */
    @Schema(description = "Formatted manual entry key (spaced for readability)", example = "JBSW Y3DP EHPK 3PXP")
    private String manualEntryKey;

    /**
     * Backup codes for account recovery.
     */
    @Schema(description = "One-time use backup codes for account recovery. Store these securely!", example = "[\"A1B2C3D4\", \"E5F6G7H8\", \"I9J0K1L2\", \"M3N4O5P6\", \"Q7R8S9T0\"]")
    private String[] backupCodes;
}
