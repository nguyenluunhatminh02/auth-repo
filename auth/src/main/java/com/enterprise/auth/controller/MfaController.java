package com.enterprise.auth.controller;

import com.enterprise.auth.config.swagger.CommonApiResponses.*;
import com.enterprise.auth.dto.request.MfaSetupConfirmRequest;
import com.enterprise.auth.dto.response.ApiResponse;
import com.enterprise.auth.dto.response.ErrorResponse;
import com.enterprise.auth.dto.response.MfaSetupResponse;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.MfaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Multi-Factor Authentication (MFA) management.
 * Allows users to setup, confirm, disable, and check MFA status.
 * 
 * <p>Uses composite Swagger annotations from {@code CommonApiResponses} to reduce code duplication.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/mfa")
@RequiredArgsConstructor
@Tag(name = "MFA", description = "Multi-Factor Authentication (TOTP-based 2FA) management endpoints")
@SecurityRequirement(name = "Bearer Authentication")
public class MfaController {

    private final MfaService mfaService;

    @PostMapping("/setup")
    @Operation(
        summary = "Initialize MFA Setup",
        description = "Start MFA setup process. Returns a secret key, QR code for authenticator apps, and backup codes. The setup must be confirmed with /setup/confirm before MFA is active."
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "MFA setup initialized - save the backup codes securely",
        content = @Content(
            mediaType = "application/json",
            schema = @Schema(implementation = MfaSetupResponse.class),
            examples = @ExampleObject(
                value = "{\"secret\":\"JBSWY3DPEHPK3PXP\",\"qrCodeImage\":\"data:image/png;base64,iVBORw0KGgoAAAANSUhEUgA...\",\"manualEntryKey\":\"JBSW Y3DP EHPK 3PXP\",\"backupCodes\":[\"A1B2C3D4\",\"E5F6G7H8\",\"I9J0K1L2\",\"M3N4O5P6\",\"Q7R8S9T0\"]}"
            )
        )
    )
    public ResponseEntity<MfaSetupResponse> setupMfa(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        
        log.info("MFA setup initiated for user: {}", userPrincipal.getEmail());
        MfaSetupResponse response = mfaService.setupMfa(userPrincipal.getId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/setup/confirm")
    @Operation(
        summary = "Confirm MFA Setup",
        description = "Complete MFA setup by verifying a TOTP code from the authenticator app. This confirms the user has successfully configured their authenticator."
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "MFA enabled successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> confirmMfaSetup(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody MfaSetupConfirmRequest request) {
        
        log.info("MFA setup confirmation for user: {}", userPrincipal.getEmail());
        mfaService.confirmMfaSetup(userPrincipal.getId(), request.getSecret(), request.getTotpCode());
        return ResponseEntity.ok(ApiResponse.success("MFA enabled successfully"));
    }

    @DeleteMapping("/disable")
    @Operation(
        summary = "Disable MFA",
        description = "Disable MFA for the current user account. Requires current TOTP code for security."
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "MFA disabled successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> disableMfa(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam String totpCode) {
        
        log.info("MFA disable request for user: {}", userPrincipal.getEmail());
        mfaService.disableMfa(userPrincipal.getId(), totpCode);
        return ResponseEntity.ok(ApiResponse.success("MFA disabled successfully"));
    }

    @GetMapping("/status")
    @Operation(
        summary = "Get MFA Status",
        description = "Check if MFA is enabled for the current user account"
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Unauthorized",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "MFA status retrieved",
        content = @Content(
            mediaType = "application/json",
            schema = @Schema(implementation = ApiResponse.class),
            examples = {
                @ExampleObject(name = "Enabled", value = "{\"success\":true,\"data\":true}"),
                @ExampleObject(name = "Disabled", value = "{\"success\":true,\"data\":false}")
            }
        )
    )
    public ResponseEntity<ApiResponse<Boolean>> getMfaStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        
        boolean enabled = mfaService.isMfaEnabled(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success(enabled));
    }
}
