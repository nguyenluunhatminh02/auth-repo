package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.Role;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.repository.UserDeviceRepository;
import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenService Tests")
class TokenServiceTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private RedisTemplate<String, String> stringRedisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private ValueOperations<String, String> stringValueOperations;

    @Mock
    private SetOperations<String, Object> setOperations;

    @Mock
    private UserDeviceRepository userDeviceRepository;

    private SecurityProperties securityProperties;

    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        securityProperties = new SecurityProperties();
        securityProperties.getDevice().setMaxDevices(3);

        tokenService = new TokenService(
                jwtTokenProvider,
                redisTemplate,
                stringRedisTemplate,
                userDeviceRepository,
                securityProperties
        );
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
    @DisplayName("Store Refresh Token")
    class StoreRefreshTokenTests {

        @Test
        @DisplayName("Should store refresh token in Redis")
        void shouldStoreRefreshTokenInRedis() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "test-device";
            String refreshToken = "refresh-token-123";
            String tokenId = "token-id-123";

            when(jwtTokenProvider.getTokenId(refreshToken)).thenReturn(tokenId);
            when(jwtTokenProvider.getRefreshTokenExpirationMs()).thenReturn(604800000L);
            when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOperations);
            when(redisTemplate.opsForSet()).thenReturn(setOperations);

            // When
            tokenService.storeRefreshToken(userId, deviceId, refreshToken);

            // Then
            verify(stringValueOperations).set(
                    contains(userId.toString()),
                    eq(tokenId),
                    eq(604800000L),
                    eq(TimeUnit.MILLISECONDS)
            );
            verify(setOperations).add(contains(userId.toString()), eq(deviceId));
        }
    }

    @Nested
    @DisplayName("Validate Refresh Token")
    class ValidateRefreshTokenTests {

        @Test
        @DisplayName("Should return true for valid refresh token")
        void shouldReturnTrueForValidRefreshToken() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "test-device";
            String refreshToken = "valid-refresh-token";
            String tokenId = "token-id-123";

            when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOperations);
            when(stringValueOperations.get(anyString())).thenReturn(tokenId);
            when(jwtTokenProvider.getTokenId(refreshToken)).thenReturn(tokenId);

            // When
            boolean result = tokenService.validateRefreshToken(userId, deviceId, refreshToken);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false when no stored token")
        void shouldReturnFalseWhenNoStoredToken() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "test-device";
            String refreshToken = "refresh-token";

            when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOperations);
            when(stringValueOperations.get(anyString())).thenReturn(null);

            // When
            boolean result = tokenService.validateRefreshToken(userId, deviceId, refreshToken);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false for token mismatch and revoke session")
        void shouldReturnFalseForTokenMismatchAndRevokeSession() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "test-device";
            String refreshToken = "mismatched-token";
            String storedTokenId = "stored-token-id";
            String providedTokenId = "different-token-id";

            when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOperations);
            when(stringValueOperations.get(anyString())).thenReturn(storedTokenId);
            when(jwtTokenProvider.getTokenId(refreshToken)).thenReturn(providedTokenId);
            when(redisTemplate.opsForSet()).thenReturn(setOperations);

            // When
            boolean result = tokenService.validateRefreshToken(userId, deviceId, refreshToken);

            // Then
            assertThat(result).isFalse();
            // Verify session was revoked due to potential token theft
            verify(stringRedisTemplate, atLeastOnce()).delete(anyString());
        }
    }

    @Nested
    @DisplayName("Blacklist Token")
    class BlacklistTokenTests {

        @Test
        @DisplayName("Should blacklist token with remaining time")
        void shouldBlacklistTokenWithRemainingTime() {
            // Given
            String token = "token-to-blacklist";
            String tokenId = "token-id-123";
            long remainingMs = 3600000L;

            when(jwtTokenProvider.getTokenId(token)).thenReturn(tokenId);
            when(jwtTokenProvider.getRemainingTimeMillis(token)).thenReturn(remainingMs);
            when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOperations);

            // When
            tokenService.blacklistToken(token);

            // Then
            verify(stringValueOperations).set(
                    contains(tokenId),
                    eq("1"),
                    eq(remainingMs),
                    eq(TimeUnit.MILLISECONDS)
            );
        }

        @Test
        @DisplayName("Should not blacklist expired token")
        void shouldNotBlacklistExpiredToken() {
            // Given
            String token = "expired-token";
            String tokenId = "token-id-123";

            when(jwtTokenProvider.getTokenId(token)).thenReturn(tokenId);
            when(jwtTokenProvider.getRemainingTimeMillis(token)).thenReturn(-1L);

            // When
            tokenService.blacklistToken(token);

            // Then
            verify(stringRedisTemplate, never()).opsForValue();
        }
    }

    @Nested
    @DisplayName("Check Token Blacklist")
    class TokenBlacklistCheckTests {

        @Test
        @DisplayName("Should return true when token is blacklisted")
        void shouldReturnTrueWhenTokenBlacklisted() {
            // Given
            String token = "blacklisted-token";
            String tokenId = "token-id-123";

            when(jwtTokenProvider.getTokenId(token)).thenReturn(tokenId);
            when(stringRedisTemplate.hasKey(contains(tokenId))).thenReturn(true);

            // When
            boolean result = tokenService.isTokenBlacklisted(token);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false when token is not blacklisted")
        void shouldReturnFalseWhenTokenNotBlacklisted() {
            // Given
            String token = "valid-token";
            String tokenId = "token-id-123";

            when(jwtTokenProvider.getTokenId(token)).thenReturn(tokenId);
            when(stringRedisTemplate.hasKey(contains(tokenId))).thenReturn(false);

            // When
            boolean result = tokenService.isTokenBlacklisted(token);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Revoke Sessions")
    class RevokeSessionsTests {

        @Test
        @DisplayName("Should revoke device session")
        void shouldRevokeDeviceSession() {
            // Given
            UUID userId = UUID.randomUUID();
            String deviceId = "device-to-revoke";

            when(stringRedisTemplate.delete(anyString())).thenReturn(true);
            when(redisTemplate.opsForSet()).thenReturn(setOperations);

            // When
            tokenService.revokeDeviceSession(userId, deviceId);

            // Then
            verify(stringRedisTemplate, atLeast(2)).delete(anyString());
            verify(setOperations).remove(anyString(), eq(deviceId));
            verify(userDeviceRepository).deactivateDevice(userId, deviceId);
        }

        @Test
        @DisplayName("Should revoke all sessions")
        void shouldRevokeAllSessions() {
            // Given
            UUID userId = UUID.randomUUID();
            Set<Object> deviceIds = Set.of("device-1", "device-2");

            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.members(anyString())).thenReturn(deviceIds);
            when(stringRedisTemplate.delete(anyString())).thenReturn(true);

            // When
            tokenService.revokeAllSessions(userId);

            // Then
            verify(userDeviceRepository).deactivateAllDevices(userId);
            verify(redisTemplate).delete(contains(userId.toString()));
        }
    }

    @Nested
    @DisplayName("Session Management")
    class SessionManagementTests {

        @Test
        @DisplayName("Should return active session count")
        void shouldReturnActiveSessionCount() {
            // Given
            UUID userId = UUID.randomUUID();
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.size(anyString())).thenReturn(2L);

            // When
            int count = tokenService.getActiveSessionCount(userId);

            // Then
            assertThat(count).isEqualTo(2);
        }

        @Test
        @DisplayName("Should return true when can create new session")
        void shouldReturnTrueWhenCanCreateNewSession() {
            // Given
            UUID userId = UUID.randomUUID();
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.size(anyString())).thenReturn(2L); // Max is 3

            // When
            boolean result = tokenService.canCreateNewSession(userId);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false when cannot create new session")
        void shouldReturnFalseWhenCannotCreateNewSession() {
            // Given
            UUID userId = UUID.randomUUID();
            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.size(anyString())).thenReturn(3L); // Max is 3

            // When
            boolean result = tokenService.canCreateNewSession(userId);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return active device IDs")
        void shouldReturnActiveDeviceIds() {
            // Given
            UUID userId = UUID.randomUUID();
            Set<Object> deviceIds = Set.of("device-1", "device-2", "device-3");

            when(redisTemplate.opsForSet()).thenReturn(setOperations);
            when(setOperations.members(anyString())).thenReturn(deviceIds);

            // When
            var result = tokenService.getActiveDeviceIds(userId);

            // Then
            assertThat(result).hasSize(3);
        }
    }
}
