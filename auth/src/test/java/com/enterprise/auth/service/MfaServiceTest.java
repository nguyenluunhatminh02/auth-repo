package com.enterprise.auth.service;

import com.enterprise.auth.dto.response.MfaSetupResponse;
import com.enterprise.auth.entity.MfaSecret;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.exception.MfaException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.MfaSecretRepository;
import com.enterprise.auth.repository.UserRepository;
import com.warrenstrange.googleauth.GoogleAuthenticator;
import com.warrenstrange.googleauth.GoogleAuthenticatorKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MfaService Tests")
class MfaServiceTest {

    @Mock
    private MfaSecretRepository mfaSecretRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private GoogleAuthenticator googleAuthenticator;

    @Mock
    private AuditLogService auditLogService;

    private MfaService mfaService;

    @BeforeEach
    void setUp() {
        mfaService = new MfaService(
                mfaSecretRepository,
                userRepository,
                googleAuthenticator,
                auditLogService
        );
        ReflectionTestUtils.setField(mfaService, "appName", "Test App");
    }

    @Nested
    @DisplayName("MFA Setup")
    class MfaSetupTests {

        @Test
        @DisplayName("Should setup MFA successfully")
        void shouldSetupMfaSuccessfully() {
            // Given
            UUID userId = UUID.randomUUID();
            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(false)
                    .build();

            GoogleAuthenticatorKey key = mock(GoogleAuthenticatorKey.class);
            when(key.getKey()).thenReturn("TEST_SECRET_KEY_123");

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(googleAuthenticator.createCredentials()).thenReturn(key);

            // When
            MfaSetupResponse response = mfaService.setupMfa(userId);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getSecret()).isEqualTo("TEST_SECRET_KEY_123");
            assertThat(response.getBackupCodes()).hasSize(8);
        }

        @Test
        @DisplayName("Should throw exception when user not found")
        void shouldThrowExceptionWhenUserNotFound() {
            // Given
            UUID userId = UUID.randomUUID();
            when(userRepository.findById(userId)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> mfaService.setupMfa(userId))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        @DisplayName("Should throw exception when MFA already enabled")
        void shouldThrowExceptionWhenMfaAlreadyEnabled() {
            // Given
            UUID userId = UUID.randomUUID();
            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(true)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));

            // When/Then
            assertThatThrownBy(() -> mfaService.setupMfa(userId))
                    .isInstanceOf(MfaException.class);
        }
    }

    @Nested
    @DisplayName("MFA Confirmation")
    class MfaConfirmationTests {

        @Test
        @DisplayName("Should confirm MFA setup with valid code")
        void shouldConfirmMfaSetupWithValidCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String secret = "TEST_SECRET";
            String totpCode = "123456";

            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(false)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(googleAuthenticator.authorize(secret, 123456)).thenReturn(true);
            when(mfaSecretRepository.findByUserId(userId)).thenReturn(Optional.empty());

            // When
            mfaService.confirmMfaSetup(userId, secret, totpCode);

            // Then
            verify(mfaSecretRepository).save(any(MfaSecret.class));
            verify(userRepository).save(any(User.class));
            verify(auditLogService).log(eq(userId), eq("MFA_ENABLED"), anyString(), any());
        }

        @Test
        @DisplayName("Should throw exception with invalid TOTP code")
        void shouldThrowExceptionWithInvalidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String secret = "TEST_SECRET";
            String totpCode = "000000";

            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(false)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(googleAuthenticator.authorize(secret, 0)).thenReturn(false);

            // When/Then
            assertThatThrownBy(() -> mfaService.confirmMfaSetup(userId, secret, totpCode))
                    .isInstanceOf(MfaException.class);
        }
    }

    @Nested
    @DisplayName("TOTP Verification")
    class TotpVerificationTests {

        @Test
        @DisplayName("Should verify valid TOTP code")
        void shouldVerifyValidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "123456";
            String secret = "USER_SECRET";

            MfaSecret mfaSecret = MfaSecret.builder()
                    .userId(userId)
                    .secret(secret)
                    .enabled(true)
                    .build();

            when(mfaSecretRepository.findByUserIdAndEnabled(userId, true))
                    .thenReturn(Optional.of(mfaSecret));
            when(googleAuthenticator.authorize(secret, 123456)).thenReturn(true);

            // When
            boolean result = mfaService.verifyTotp(userId, totpCode);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false for invalid TOTP code")
        void shouldReturnFalseForInvalidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "000000";
            String secret = "USER_SECRET";

            MfaSecret mfaSecret = MfaSecret.builder()
                    .userId(userId)
                    .secret(secret)
                    .enabled(true)
                    .build();

            when(mfaSecretRepository.findByUserIdAndEnabled(userId, true))
                    .thenReturn(Optional.of(mfaSecret));
            when(googleAuthenticator.authorize(secret, 0)).thenReturn(false);

            // When
            boolean result = mfaService.verifyTotp(userId, totpCode);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should throw exception when MFA not enabled")
        void shouldThrowExceptionWhenMfaNotEnabled() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "123456";

            when(mfaSecretRepository.findByUserIdAndEnabled(userId, true))
                    .thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> mfaService.verifyTotp(userId, totpCode))
                    .isInstanceOf(MfaException.class);
        }

        @Test
        @DisplayName("Should return false for non-numeric TOTP code")
        void shouldReturnFalseForNonNumericTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "abcdef";
            String secret = "USER_SECRET";

            MfaSecret mfaSecret = MfaSecret.builder()
                    .userId(userId)
                    .secret(secret)
                    .enabled(true)
                    .build();

            when(mfaSecretRepository.findByUserIdAndEnabled(userId, true))
                    .thenReturn(Optional.of(mfaSecret));

            // When
            boolean result = mfaService.verifyTotp(userId, totpCode);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Disable MFA")
    class DisableMfaTests {

        @Test
        @DisplayName("Should disable MFA with valid TOTP code")
        void shouldDisableMfaWithValidTotpCode() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "123456";
            String secret = "USER_SECRET";

            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(true)
                    .build();

            MfaSecret mfaSecret = MfaSecret.builder()
                    .userId(userId)
                    .secret(secret)
                    .enabled(true)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));
            when(mfaSecretRepository.findByUserIdAndEnabled(userId, true))
                    .thenReturn(Optional.of(mfaSecret));
            when(googleAuthenticator.authorize(secret, 123456)).thenReturn(true);
            when(mfaSecretRepository.findByUserId(userId)).thenReturn(Optional.of(mfaSecret));

            // When
            mfaService.disableMfa(userId, totpCode);

            // Then
            verify(mfaSecretRepository).save(any(MfaSecret.class));
            verify(userRepository).save(any(User.class));
            verify(auditLogService).log(eq(userId), eq("MFA_DISABLED"), anyString(), any());
        }

        @Test
        @DisplayName("Should throw exception when MFA not enabled")
        void shouldThrowExceptionWhenMfaNotEnabledOnDisable() {
            // Given
            UUID userId = UUID.randomUUID();
            String totpCode = "123456";

            User user = User.builder()
                    .id(userId)
                    .email("test@example.com")
                    .mfaEnabled(false)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));

            // When/Then
            assertThatThrownBy(() -> mfaService.disableMfa(userId, totpCode))
                    .isInstanceOf(MfaException.class);
        }
    }

    @Nested
    @DisplayName("MFA Status Check")
    class MfaStatusTests {

        @Test
        @DisplayName("Should return true when MFA is enabled")
        void shouldReturnTrueWhenMfaEnabled() {
            // Given
            UUID userId = UUID.randomUUID();
            User user = User.builder()
                    .id(userId)
                    .mfaEnabled(true)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));

            // When
            boolean result = mfaService.isMfaEnabled(userId);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should return false when MFA is disabled")
        void shouldReturnFalseWhenMfaDisabled() {
            // Given
            UUID userId = UUID.randomUUID();
            User user = User.builder()
                    .id(userId)
                    .mfaEnabled(false)
                    .build();

            when(userRepository.findById(userId)).thenReturn(Optional.of(user));

            // When
            boolean result = mfaService.isMfaEnabled(userId);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("Should return false when user not found")
        void shouldReturnFalseWhenUserNotFound() {
            // Given
            UUID userId = UUID.randomUUID();
            when(userRepository.findById(userId)).thenReturn(Optional.empty());

            // When
            boolean result = mfaService.isMfaEnabled(userId);

            // Then
            assertThat(result).isFalse();
        }
    }
}
