package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MFA setup confirmation request DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "MFA setup confirmation request")
public class MfaSetupConfirmRequest {

    @NotBlank(message = "TOTP code is required")
    @Size(min = 6, max = 6, message = "TOTP code must be 6 digits")
    @Schema(description = "6-digit TOTP code from authenticator app to verify setup", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
    private String totpCode;

    @NotBlank(message = "Secret is required")
    @Schema(description = "MFA secret key received from /mfa/setup endpoint", example = "JBSWY3DPEHPK3PXP", requiredMode = Schema.RequiredMode.REQUIRED)
    private String secret;
}
