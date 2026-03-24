package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.exception.AccountLockedException;
import com.enterprise.auth.exception.RateLimitExceededException;
import com.enterprise.auth.repository.LoginAttemptRepository;
import com.enterprise.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoginAttemptService Tests")
class LoginAttemptServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private LoginAttemptRepository loginAttemptRepository;

    @Mock
    private UserRepository userRepository;

    private SecurityProperties securityProperties;

    private LoginAttemptService loginAttemptService;

    @BeforeEach
    void setUp() {
        securityProperties = new SecurityProperties();
        securityProperties.getBruteForce().setMaxAttempts(5);
        securityProperties.getBruteForce().setLockoutDuration(1800); // 30 minutes in seconds

        loginAttemptService = new LoginAttemptService(
                redisTemplate,
                loginAttemptRepository,
                userRepository,
                securityProperties
        );
    }

    @Nested
    @DisplayName("Brute Force Check")
    class BruteForceCheckTests {

        @Test
        @DisplayName("Should allow login when account is not locked")
        void shouldAllowLoginWhenAccountNotLocked() {
            // Given
            String email = "test@example.com";
            String ipAddress = "192.168.1.1";

            when(redisTemplate.hasKey("login:locked:" + email)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("login:ip:" + ipAddress)).thenReturn(null);

            // When/Then - no exception thrown
            loginAttemptService.checkBruteForce(email, ipAddress);
        }

        @Test
        @DisplayName("Should throw AccountLockedException when account is locked")
        void shouldThrowExceptionWhenAccountLocked() {
            // Given
            String email = "locked@example.com";
            String ipAddress = "192.168.1.1";

            when(redisTemplate.hasKey("login:locked:" + email)).thenReturn(true);
            when(redisTemplate.getExpire("login:locked:" + email, TimeUnit.MINUTES)).thenReturn(15L);

            // When/Then
            assertThatThrownBy(() -> loginAttemptService.checkBruteForce(email, ipAddress))
                    .isInstanceOf(AccountLockedException.class);
        }

        @Test
        @DisplayName("Should throw RateLimitExceededException when IP is rate limited")
        void shouldThrowExceptionWhenIpRateLimited() {
            // Given
            String email = "test@example.com";
            String ipAddress = "192.168.1.1";

            when(redisTemplate.hasKey("login:locked:" + email)).thenReturn(false);
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            // Max attempts per IP = maxAttempts * 2 = 10
            when(valueOperations.get("login:ip:" + ipAddress)).thenReturn("10");
            when(redisTemplate.getExpire("login:ip:" + ipAddress, TimeUnit.SECONDS)).thenReturn(30L);

            // When/Then
            assertThatThrownBy(() -> loginAttemptService.checkBruteForce(email, ipAddress))
                    .isInstanceOf(RateLimitExceededException.class);
        }
    }

    @Nested
    @DisplayName("Account Lock Status")
    class AccountLockStatusTests {

        @Test
        @DisplayName("Should return true when account is locked")
        void shouldReturnTrueWhenLocked() {
            // Given
            String email = "locked@example.com";
            when(redisTemplate.hasKey("login:locked:" + email)).thenReturn(true);

            // When
            boolean isLocked = loginAttemptService.isAccountLocked(email);

            // Then
            assertThat(isLocked).isTrue();
        }

        @Test
        @DisplayName("Should return false when account is not locked")
        void shouldReturnFalseWhenNotLocked() {
            // Given
            String email = "unlocked@example.com";
            when(redisTemplate.hasKey("login:locked:" + email)).thenReturn(false);

            // When
            boolean isLocked = loginAttemptService.isAccountLocked(email);

            // Then
            assertThat(isLocked).isFalse();
        }

        @Test
        @DisplayName("Should return remaining lock time in minutes")
        void shouldReturnRemainingLockTime() {
            // Given
            String email = "locked@example.com";
            when(redisTemplate.getExpire("login:locked:" + email, TimeUnit.MINUTES)).thenReturn(20L);

            // When
            long remainingMinutes = loginAttemptService.getAccountLockRemainingMinutes(email);

            // Then
            assertThat(remainingMinutes).isEqualTo(20L);
        }

        @Test
        @DisplayName("Should return 0 when lock has expired")
        void shouldReturnZeroWhenLockExpired() {
            // Given
            String email = "expired@example.com";
            when(redisTemplate.getExpire("login:locked:" + email, TimeUnit.MINUTES)).thenReturn(-2L);

            // When
            long remainingMinutes = loginAttemptService.getAccountLockRemainingMinutes(email);

            // Then
            assertThat(remainingMinutes).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("IP Rate Limiting")
    class IpRateLimitTests {

        @Test
        @DisplayName("Should not rate limit IP with no attempts")
        void shouldNotRateLimitIpWithNoAttempts() {
            // Given
            String ipAddress = "192.168.1.1";
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("login:ip:" + ipAddress)).thenReturn(null);

            // When
            boolean isRateLimited = loginAttemptService.isIpRateLimited(ipAddress);

            // Then
            assertThat(isRateLimited).isFalse();
        }

        @Test
        @DisplayName("Should not rate limit IP below threshold")
        void shouldNotRateLimitIpBelowThreshold() {
            // Given
            String ipAddress = "192.168.1.1";
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            // Max attempts per IP = 10, current = 5
            when(valueOperations.get("login:ip:" + ipAddress)).thenReturn("5");

            // When
            boolean isRateLimited = loginAttemptService.isIpRateLimited(ipAddress);

            // Then
            assertThat(isRateLimited).isFalse();
        }

        @Test
        @DisplayName("Should rate limit IP at threshold")
        void shouldRateLimitIpAtThreshold() {
            // Given
            String ipAddress = "192.168.1.1";
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            // Max attempts per IP = 10, current = 10
            when(valueOperations.get("login:ip:" + ipAddress)).thenReturn("10");

            // When
            boolean isRateLimited = loginAttemptService.isIpRateLimited(ipAddress);

            // Then
            assertThat(isRateLimited).isTrue();
        }

        @Test
        @DisplayName("Should return retry after time for rate limited IP")
        void shouldReturnRetryAfterTime() {
            // Given
            String ipAddress = "192.168.1.1";
            when(redisTemplate.getExpire("login:ip:" + ipAddress, TimeUnit.SECONDS)).thenReturn(45L);

            // When
            long retryAfter = loginAttemptService.getIpRateLimitRetryAfter(ipAddress);

            // Then
            assertThat(retryAfter).isEqualTo(45L);
        }

        @Test
        @DisplayName("Should return default 60 seconds when no TTL")
        void shouldReturnDefaultWhenNoTtl() {
            // Given
            String ipAddress = "192.168.1.1";
            when(redisTemplate.getExpire("login:ip:" + ipAddress, TimeUnit.SECONDS)).thenReturn(-2L);

            // When
            long retryAfter = loginAttemptService.getIpRateLimitRetryAfter(ipAddress);

            // Then
            assertThat(retryAfter).isEqualTo(60L);
        }
    }

    @Nested
    @DisplayName("Failed Attempt Count")
    class FailedAttemptCountTests {

        @Test
        @DisplayName("Should return 0 when no failed attempts")
        void shouldReturnZeroWhenNoAttempts() {
            // Given
            String email = "test@example.com";
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("login:failed:" + email)).thenReturn(null);

            // When
            int count = loginAttemptService.getFailedAttemptCount(email);

            // Then
            assertThat(count).isZero();
        }

        @Test
        @DisplayName("Should return correct failed attempt count")
        void shouldReturnCorrectFailedAttemptCount() {
            // Given
            String email = "test@example.com";
            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.get("login:failed:" + email)).thenReturn("3");

            // When
            int count = loginAttemptService.getFailedAttemptCount(email);

            // Then
            assertThat(count).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Record Login Attempts")
    class RecordLoginAttemptTests {

        @Test
        @DisplayName("Should record failed login attempt")
        void shouldRecordFailedLoginAttempt() {
            // Given
            String email = "test@example.com";
            String ipAddress = "192.168.1.1";

            when(redisTemplate.opsForValue()).thenReturn(valueOperations);
            when(valueOperations.increment("login:failed:" + email)).thenReturn(1L);
            when(valueOperations.increment("login:ip:" + ipAddress)).thenReturn(1L);

            // When
            loginAttemptService.recordFailedLogin(email, ipAddress);

            // Then
            verify(loginAttemptRepository).save(any());
        }

        @Test
        @DisplayName("Should record successful login and clear failed attempts")
        void shouldRecordSuccessfulLoginAndClearFailedAttempts() {
            // Given
            String email = "test@example.com";
            String ipAddress = "192.168.1.1";

            // When
            loginAttemptService.recordSuccessfulLogin(email, ipAddress);

            // Then
            verify(redisTemplate).delete("login:failed:" + email);
            verify(loginAttemptRepository).save(any());
        }

        @Test
        @DisplayName("Should unlock account and clear all keys")
        void shouldUnlockAccountAndClearAllKeys() {
            // Given
            String email = "locked@example.com";
            when(userRepository.findByEmail(email)).thenReturn(java.util.Optional.empty());

            // When
            loginAttemptService.unlockAccount(email);

            // Then
            verify(redisTemplate).delete("login:locked:" + email);
            verify(redisTemplate).delete("login:failed:" + email);
        }
    }
}
