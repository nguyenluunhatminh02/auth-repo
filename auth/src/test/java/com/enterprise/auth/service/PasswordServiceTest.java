package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.PasswordHistory;
import com.enterprise.auth.entity.User;
import com.enterprise.auth.entity.VerificationToken;
import com.enterprise.auth.entity.enums.TokenType;
import com.enterprise.auth.exception.InvalidTokenException;
import com.enterprise.auth.exception.PasswordValidationException;
import com.enterprise.auth.exception.ResourceNotFoundException;
import com.enterprise.auth.repository.PasswordHistoryRepository;
import com.enterprise.auth.repository.UserRepository;
import com.enterprise.auth.repository.VerificationTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PasswordService Tests")
class PasswordServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHistoryRepository passwordHistoryRepository;

    @Mock
    private VerificationTokenRepository verificationTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private EmailService emailService;

    @Mock
    private AuditLogService auditLogService;

    private SecurityProperties securityProperties;

    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        securityProperties = new SecurityProperties();
        securityProperties.getPassword().setHistoryCount(5);

        passwordService = new PasswordService(
                userRepository,
                passwordHistoryRepository,
                verificationTokenRepository,
                passwordEncoder,
                tokenService,
                emailService,
                auditLogService,
                securityProperties
        );
    }

    @Nested
    @DisplayName("Password Validation")
    class PasswordValidationTests {

        @Test
        @DisplayName("Should validate strong password successfully")
        void shouldValidateStrongPassword() {
            // Given
            String strongPassword = "SecurePass123!@#";

            // When
            List<String> violations = passwordService.validatePassword(strongPassword);

            // Then
            assertThat(violations).isEmpty();
        }

        @Test
        @DisplayName("Should reject password without uppercase")
        void shouldRejectPasswordWithoutUppercase() {
            // Given
            String password = "securepass123!@#";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject password without lowercase")
        void shouldRejectPasswordWithoutLowercase() {
            // Given
            String password = "SECUREPASS123!@#";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject password without digit")
        void shouldRejectPasswordWithoutDigit() {
            // Given
            String password = "SecurePassword!@#";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject password without special character")
        void shouldRejectPasswordWithoutSpecialChar() {
            // Given
            String password = "SecurePassword123";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject password with whitespace")
        void shouldRejectPasswordWithWhitespace() {
            // Given
            String password = "Secure Pass123!";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject short password")
        void shouldRejectShortPassword() {
            // Given
            String password = "Abc1!";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }

        @Test
        @DisplayName("Should reject password with alphabetical sequence")
        void shouldRejectPasswordWithAlphabeticalSequence() {
            // Given
            String password = "ABCDef123456!@#";

            // When
            List<String> violations = passwordService.validatePassword(password);

            // Then
            assertThat(violations).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("Password History Check")
    class PasswordHistoryTests {

        @Test
        @DisplayName("Should detect reused password")
        void shouldDetectReusedPassword() {
            // Given
            UUID userId = UUID.randomUUID();
            String rawPassword = "OldPassword123!";
            String hashedPassword = "$2a$12$hashedPassword";

            PasswordHistory history = PasswordHistory.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .passwordHash(hashedPassword)
                    .build();

            when(passwordHistoryRepository.findRecentPasswords(eq(userId), anyInt()))
                    .thenReturn(List.of(history));
            when(passwordEncoder.matches(rawPassword, hashedPassword)).thenReturn(true);

            // When
            boolean isReused = passwordService.isPasswordReused(userId, rawPassword);

            // Then
            assertThat(isReused).isTrue();
        }

        @Test
        @DisplayName("Should allow new password not in history")
        void shouldAllowNewPassword() {
            // Given
            UUID userId = UUID.randomUUID();
            String rawPassword = "NewPassword123!";
            String hashedPassword = "$2a$12$hashedPassword";

            PasswordHistory history = PasswordHistory.builder()
                    .id(UUID.randomUUID())
                    .userId(userId)
                    .passwordHash(hashedPassword)
                    .build();

            when(passwordHistoryRepository.findRecentPasswords(eq(userId), anyInt()))
                    .thenReturn(List.of(history));
            when(passwordEncoder.matches(rawPassword, hashedPassword)).thenReturn(false);

            // When
            boolean isReused = passwordService.isPasswordReused(userId, rawPassword);

            // Then
            assertThat(isReused).isFalse();
        }

        @Test
        @DisplayName("Should return false when no password history")
        void shouldReturnFalseWhenNoHistory() {
            // Given
            UUID userId = UUID.randomUUID();
            String rawPassword = "NewPassword123!";

            when(passwordHistoryRepository.findRecentPasswords(eq(userId), anyInt()))
                    .thenReturn(List.of());

            // When
            boolean isReused = passwordService.isPasswordReused(userId, rawPassword);

            // Then
            assertThat(isReused).isFalse();
        }
    }
}
