package com.enterprise.auth.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Change password request DTO for authenticated users.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Change password request for authenticated users")
public class ChangePasswordRequest {

    @NotBlank(message = "Current password is required")
    @Schema(description = "Current password for verification", example = "OldPassword123!", requiredMode = Schema.RequiredMode.REQUIRED)
    private String currentPassword;

    @NotBlank(message = "New password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    @Schema(
        description = "New password (must meet password policy requirements)",
        example = "NewSecurePassword123!",
        minLength = 8,
        maxLength = 100,
        requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String newPassword;

    @NotBlank(message = "Password confirmation is required")
    @Schema(description = "New password confirmation (must match newPassword)", example = "NewSecurePassword123!", requiredMode = Schema.RequiredMode.REQUIRED)
    private String confirmPassword;

    /**
     * If true, logout from all other devices after password change.
     */
    @Schema(description = "If true, logout from all other devices after password change", example = "false", defaultValue = "false")
    private boolean logoutAllDevices;
}
