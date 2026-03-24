package com.enterprise.auth.controller;

import com.enterprise.auth.config.swagger.CommonApiResponses.*;
import com.enterprise.auth.dto.request.*;
import com.enterprise.auth.dto.response.ApiResponse;
import com.enterprise.auth.dto.response.AuthResponse;
import com.enterprise.auth.dto.response.ErrorResponse;
import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import com.enterprise.auth.service.AuthenticationService;
import com.enterprise.auth.service.PasswordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for authentication endpoints.
 * Provides user authentication, registration, password management, and session control.
 * 
 * <p>Uses composite Swagger annotations from {@code CommonApiResponses} to reduce code duplication.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "User authentication, registration, and password management endpoints")
public class AuthController {

    private final AuthenticationService authenticationService;
    private final PasswordService passwordService;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    @Operation(
        summary = "User Login",
        description = "Authenticate user with email and password. Returns JWT tokens on success, or MFA challenge if MFA is enabled."
    )
    @LoginResponses  // Replaces 3 separate @ApiResponse annotations (401, 423, 429)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Login successful - returns JWT tokens or MFA challenge",
        content = @Content(
            mediaType = "application/json",
            schema = @Schema(implementation = AuthResponse.class),
            examples = {
                @ExampleObject(
                    name = "Success",
                    value = "{\"accessToken\":\"eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...\",\"refreshToken\":\"eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...\",\"tokenType\":\"Bearer\",\"expiresIn\":900,\"user\":{\"id\":\"550e8400-e29b-41d4-a716-446655440000\",\"email\":\"user@example.com\",\"firstName\":\"John\",\"lastName\":\"Doe\",\"roles\":[\"ROLE_USER\"],\"mfaEnabled\":false}}"
                ),
                @ExampleObject(
                    name = "MFA Required",
                    value = "{\"mfaRequired\":true,\"mfaToken\":\"eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...\"}"
                )
            }
        )
    )
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        
        log.info("Login attempt for email: {}", request.getEmail());
        AuthResponse response = authenticationService.login(request, httpRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/register")
    @Operation(
        summary = "User Registration",
        description = "Register a new user account. A verification email will be sent to confirm the email address."
    )
    @PublicEndpoint  // Replaces 400, 429 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "201",
        description = "Registration successful - verification email sent",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Email already exists",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))
    )
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request) {
        
        log.info("Registration attempt for email: {}", request.getEmail());
        AuthResponse response = authenticationService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful. Please check your email to verify your account.", response));
    }

    @PostMapping("/verify-mfa")
    @Operation(
        summary = "Verify MFA Code",
        description = "Complete MFA verification after login using the TOTP code from authenticator app"
    )
    @MfaResponses  // Replaces 400, 401, 429 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "MFA verification successful - returns JWT tokens",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = AuthResponse.class))
    )
    public ResponseEntity<AuthResponse> verifyMfa(
            @Valid @RequestBody MfaVerifyRequest request,
            HttpServletRequest httpRequest) {
        
        log.info("MFA verification attempt");
        AuthResponse response = authenticationService.verifyMfa(request, httpRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    @Operation(
        summary = "Refresh Access Token",
        description = "Get new access token using a valid refresh token. The refresh token is also rotated for security."
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Token refresh successful",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = AuthResponse.class))
    )
    public ResponseEntity<AuthResponse> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {
        
        log.debug("Token refresh request");
        AuthResponse response = authenticationService.refreshToken(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    @Operation(
        summary = "Logout",
        description = "Logout from current device. Invalidates the access token and removes the device session.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Logout successful",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> logout(
            @Parameter(description = "Bearer JWT token", required = true)
            @RequestHeader("Authorization") String authHeader,
            @Parameter(description = "Optional device ID header")
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        
        String token = authHeader.replace("Bearer ", "");
        if (deviceId == null) {
            deviceId = jwtTokenProvider.getDeviceIdFromToken(token);
        }
        
        authenticationService.logout(token, deviceId);
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully"));
    }

    @PostMapping("/logout-all")
    @Operation(
        summary = "Logout All Devices",
        description = "Logout from all devices. Invalidates all tokens and removes all device sessions.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @AuthenticatedEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Logout from all devices successful",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> logoutAll(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        
        authenticationService.logoutAllDevices(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Logged out from all devices"));
    }

    @GetMapping("/verify-email")
    @Operation(
        summary = "Verify Email",
        description = "Verify email address using the token sent via email"
    )
    @PublicEndpoint  // Replaces 400, 429 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Email verified successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> verifyEmail(
            @Parameter(description = "Email verification token from email", required = true)
            @RequestParam String token) {
        
        authenticationService.verifyEmail(token);
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully"));
    }

    @PostMapping("/forgot-password")
    @Operation(
        summary = "Forgot Password",
        description = "Request password reset email. For security, always returns success even if email doesn't exist."
    )
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Password reset email sent (if email exists)",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        
        log.info("Password reset requested for email: {}", request.getEmail());
        passwordService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.success("If the email exists, a password reset link has been sent"));
    }

    @PostMapping("/reset-password")
    @Operation(
        summary = "Reset Password",
        description = "Reset password using the token from the password reset email"
    )
    @PublicEndpoint  // Replaces 400, 429 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Password reset successful",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        
        passwordService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password reset successfully"));
    }

    @PostMapping("/change-password")
    @Operation(
        summary = "Change Password",
        description = "Change password for authenticated user. Can optionally logout from all other devices.",
        security = @SecurityRequirement(name = "Bearer Authentication")
    )
    @PasswordEndpoint  // Replaces 400, 401 response definitions
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Password changed successfully",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ApiResponse.class))
    )
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Parameter(description = "Current device ID")
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @Valid @RequestBody ChangePasswordRequest request) {
        
        passwordService.changePassword(userPrincipal.getId(), request, deviceId);
        return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
    }
}
