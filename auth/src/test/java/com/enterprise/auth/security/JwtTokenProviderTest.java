package com.enterprise.auth.security;

import com.enterprise.auth.config.properties.JwtProperties;
import com.enterprise.auth.entity.Role;
import com.enterprise.auth.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("JwtTokenProvider Tests")
class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;
    private JwtProperties jwtProperties;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        // Base64-encoded secret that is at least 64 bytes (512 bits) for HS512 algorithm
        // This decodes to: "test-secret-key-that-is-long-enough-for-hs512-algorithm-testing-64bytes"
        jwtProperties.setSecret("dGVzdC1zZWNyZXQta2V5LXRoYXQtaXMtbG9uZy1lbm91Z2gtZm9yLWhzNTEyLWFsZ29yaXRobS10ZXN0aW5nLTY0Ynl0ZXM=");
        jwtProperties.setIssuer("auth-service-test");
        
        JwtProperties.AccessToken accessToken = new JwtProperties.AccessToken();
        accessToken.setExpiration(900000); // 15 minutes
        jwtProperties.setAccessToken(accessToken);
        
        JwtProperties.RefreshToken refreshToken = new JwtProperties.RefreshToken();
        refreshToken.setExpiration(604800000); // 7 days
        jwtProperties.setRefreshToken(refreshToken);
        
        jwtTokenProvider = new JwtTokenProvider(jwtProperties);
    }

    private UserPrincipal createTestUserPrincipal() {
        Role userRole = Role.builder()
                .id(UUID.randomUUID())
                .name("USER")
                .permissions(Set.of())
                .build();

        User user = User.builder()
                .id(UUID.randomUUID())
                .email("test@example.com")
                .passwordHash("hashedPassword")
                .firstName("Test")
                .lastName("User")
                .emailVerified(true)
                .mfaEnabled(false)
                .enabled(true)
                .roles(Set.of(userRole))
                .build();

        return UserPrincipal.create(user);
    }

    @Nested
    @DisplayName("Access Token Generation")
    class AccessTokenGenerationTests {

        @Test
        @DisplayName("Should generate valid access token")
        void shouldGenerateValidAccessToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";

            // When
            String token = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);

            // Then
            assertThat(token).isNotNull().isNotEmpty();
            assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        }

        @Test
        @DisplayName("Should extract user ID from access token")
        void shouldExtractUserIdFromAccessToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";
            String token = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);

            // When
            UUID userId = jwtTokenProvider.getUserIdFromToken(token);

            // Then
            assertThat(userId).isEqualTo(userPrincipal.getId());
        }

        @Test
        @DisplayName("Should extract device ID from access token")
        void shouldExtractDeviceIdFromAccessToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";
            String token = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);

            // When
            String extractedDeviceId = jwtTokenProvider.getDeviceIdFromToken(token);

            // Then
            assertThat(extractedDeviceId).isEqualTo(deviceId);
        }

        @Test
        @DisplayName("Should include correct token type in access token")
        void shouldIncludeCorrectTokenTypeInAccessToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";
            String token = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);

            // When
            String tokenType = jwtTokenProvider.getTokenType(token);

            // Then
            assertThat(tokenType).isEqualTo("ACCESS");
        }
    }

    @Nested
    @DisplayName("Refresh Token Generation")
    class RefreshTokenGenerationTests {

        @Test
        @DisplayName("Should generate valid refresh token")
        void shouldGenerateValidRefreshToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";

            // When
            String token = jwtTokenProvider.generateRefreshToken(userPrincipal, deviceId);

            // Then
            assertThat(token).isNotNull().isNotEmpty();
            assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        }

        @Test
        @DisplayName("Should include correct token type in refresh token")
        void shouldIncludeCorrectTokenTypeInRefreshToken() {
            // Given
            UserPrincipal userPrincipal = createTestUserPrincipal();
            String deviceId = "test-device-123";
            String token = jwtTokenProvider.generateRefreshToken(userPrincipal, deviceId);

            // When
            String tokenType = jwtTokenProvider.getTokenType(token);

            // Then
            assertThat(tokenType).isEqualTo("REFRESH");
        }
    }

    @Nested
    @DisplayName("Token Validation")
    class TokenValidationTests {

        @Test
        @DisplayName("Should return false for invalid token")
        void shouldReturnFalseForInvalidToken() {
            // Given
            String invalidToken = "invalid.token.here";

            // When
            boolean isValid = jwtTokenProvider.validateToken(invalidToken);

            // Then
            assertThat(isValid).isFalse();
        }

        @Test
        @DisplayName("Should return false for null token")
        void shouldReturnFalseForNullToken() {
            // When
            boolean isValid = jwtTokenProvider.validateToken(null);

            // Then
            assertThat(isValid).isFalse();
        }

        @Test
        @DisplayName("Should return false for empty token")
        void shouldReturnFalseForEmptyToken() {
            // When
            boolean isValid = jwtTokenProvider.validateToken("");

            // Then
            assertThat(isValid).isFalse();
        }
    }

    @Nested
    @DisplayName("Token Expiration")
    class TokenExpirationTests {

        @Test
        @DisplayName("Should return access token expiration in milliseconds")
        void shouldReturnAccessTokenExpirationMs() {
            // When
            long expirationMs = jwtTokenProvider.getAccessTokenExpirationMs();

            // Then
            assertThat(expirationMs).isEqualTo(900000);
        }

        @Test
        @DisplayName("Should return refresh token expiration in milliseconds")
        void shouldReturnRefreshTokenExpirationMs() {
            // When
            long expirationMs = jwtTokenProvider.getRefreshTokenExpirationMs();

            // Then
            assertThat(expirationMs).isEqualTo(604800000);
        }
    }
}
