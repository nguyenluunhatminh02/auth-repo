package com.enterprise.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * Authentication response DTO with JWT tokens.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Authentication response containing JWT tokens and user information")
public class AuthResponse {

    @Schema(description = "JWT access token for API authentication", example = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...")
    private String accessToken;

    @Schema(description = "JWT refresh token for obtaining new access tokens", example = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...")
    private String refreshToken;

    @Schema(description = "Token type (always 'Bearer')", example = "Bearer")
    private String tokenType;

    @Schema(description = "Access token expiration time in seconds", example = "900")
    private long expiresIn;

    @Schema(description = "User information")
    private UserInfo user;

    /**
     * Indicates if MFA verification is required.
     */
    @Schema(description = "If true, MFA verification is required before tokens are issued", example = "false")
    private boolean mfaRequired;

    /**
     * Temporary MFA token for MFA verification step.
     */
    @Schema(description = "Temporary token for MFA verification (only present when mfaRequired is true)")
    private String mfaToken;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "User information included in authentication response")
    public static class UserInfo {
        @Schema(description = "User unique identifier (UUID)", example = "550e8400-e29b-41d4-a716-446655440000")
        private String id;

        @Schema(description = "User email address", example = "user@example.com")
        private String email;

        @Schema(description = "User's first name", example = "John")
        private String firstName;

        @Schema(description = "User's last name", example = "Doe")
        private String lastName;

        @Schema(description = "URL to user's profile picture", example = "https://example.com/avatar.jpg")
        private String profilePicture;

        @Schema(description = "Set of user roles", example = "[\"ROLE_USER\", \"ROLE_ADMIN\"]")
        private Set<String> roles;

        @Schema(description = "Whether MFA is enabled for this user", example = "false")
        private boolean mfaEnabled;
    }

    /**
     * Create a standard auth response with tokens.
     */
    public static AuthResponse of(String accessToken, String refreshToken, long expiresIn, UserInfo user) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(expiresIn)
                .user(user)
                .mfaRequired(false)
                .build();
    }

    /**
     * Create MFA required response.
     */
    public static AuthResponse mfaRequired(String mfaToken) {
        return AuthResponse.builder()
                .mfaRequired(true)
                .mfaToken(mfaToken)
                .build();
    }
}
