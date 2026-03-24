package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.dto.request.ChangePasswordRequest;
import com.enterprise.auth.dto.request.ForgotPasswordRequest;
import com.enterprise.auth.dto.request.ResetPasswordRequest;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.passay.*;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Service for password management including validation, reset, and change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordService {

    private final UserRepository userRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final SecurityProperties securityProperties;

    /**
     * Validate password against security policies.
     *
     * @param password Password to validate
     * @return List of violation messages (empty if valid)
     */
    public List<String> validatePassword(String password) {
        PasswordValidator validator = new PasswordValidator(Arrays.asList(
                // At least 8 characters
                new LengthRule(8, 100),
                // At least one uppercase letter
                new CharacterRule(EnglishCharacterData.UpperCase, 1),
                // At least one lowercase letter
                new CharacterRule(EnglishCharacterData.LowerCase, 1),
                // At least one digit
                new CharacterRule(EnglishCharacterData.Digit, 1),
                // At least one special character
                new CharacterRule(EnglishCharacterData.Special, 1),
                // No whitespace
                new WhitespaceRule(),
                // No common passwords (simple check)
                new IllegalSequenceRule(EnglishSequenceData.Alphabetical, 4, false),
                new IllegalSequenceRule(EnglishSequenceData.Numerical, 4, false),
                new IllegalSequenceRule(EnglishSequenceData.USQwerty, 4, false)
        ));

        RuleResult result = validator.validate(new PasswordData(password));
        
        if (result.isValid()) {
            return List.of();
        }
        
        return validator.getMessages(result);
    }

    /**
     * Check if password was used recently.
     *
     * @param userId User ID
     * @param rawPassword Password to check
     * @return true if password was used recently
     */
    public boolean isPasswordReused(UUID userId, String rawPassword) {
        List<PasswordHistory> history = passwordHistoryRepository
                .findRecentPasswords(userId, securityProperties.getPasswordHistoryCount());
        
        for (PasswordHistory ph : history) {
            if (passwordEncoder.matches(rawPassword, ph.getPasswordHash())) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * Request password reset (forgot password).
     *
     * @param request Forgot password request
     */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().toLowerCase();
        
        userRepository.findByEmail(email).ifPresent(user -> {
            // Generate reset token
            String resetToken = UUID.randomUUID().toString();
            
            // Invalidate any existing reset tokens
            verificationTokenRepository.invalidateTokensByUserIdAndType(
                    user.getId(), TokenType.PASSWORD_RESET);
            
            // Create new reset token
            VerificationToken token = VerificationToken.builder()
                    .token(resetToken)
                    .tokenType(TokenType.PASSWORD_RESET)
                    .userId(user.getId())
                    .expiresAt(Instant.now().plus(30, ChronoUnit.MINUTES))
                    .used(false)
                    .build();
            verificationTokenRepository.save(token);
            
            // Send reset email
            emailService.sendPasswordResetEmail(email, user.getFirstName(), resetToken);
            
            auditLogService.log(user.getId(), "PASSWORD_RESET_REQUESTED", 
                    "Password reset email sent", null);
            log.info("Password reset requested for: {}", email);
        });
        
        // Always return success to prevent email enumeration
    }

    /**
     * Reset password using reset token.
     *
     * @param request Reset password request
     */
    @Transactional
    @CacheEvict(value = {"userDetails", "userDetailsById"}, allEntries = true)
    public void resetPassword(ResetPasswordRequest request) {
        // Validate password confirmation
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw PasswordValidationException.passwordMismatch();
        }
        
        // Validate password strength
        List<String> violations = validatePassword(request.getNewPassword());
        if (!violations.isEmpty()) {
            throw new PasswordValidationException(
                    "Password does not meet security requirements",
                    violations.toArray(new String[0])
            );
        }
        
        // Find and validate token
        VerificationToken token = verificationTokenRepository
                .findByTokenAndTokenType(request.getToken(), TokenType.PASSWORD_RESET)
                .orElseThrow(() -> new InvalidTokenException("Invalid reset token"));
        
        if (token.isUsed()) {
            throw new InvalidTokenException("Reset token has already been used");
        }
        
        if (token.isExpired()) {
            throw new InvalidTokenException("Reset token has expired");
        }
        
        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", token.getUserId()));
        
        // Check password history
        if (isPasswordReused(user.getId(), request.getNewPassword())) {
            throw PasswordValidationException.passwordReused();
        }
        
        // Update password
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        
        // Save to password history
        savePasswordToHistory(user.getId(), request.getNewPassword());
        
        // Mark token as used
        token.setUsed(true);
        verificationTokenRepository.save(token);
        
        // Revoke all sessions (force re-login)
        tokenService.revokeAllSessions(user.getId());
        
        // Send confirmation email
        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());
        
        auditLogService.log(user.getId(), "PASSWORD_RESET", 
                "Password reset successfully", null);
        log.info("Password reset completed for: {}", user.getEmail());
    }

    /**
     * Change password for authenticated user.
     *
     * @param userId User ID
     * @param request Change password request
     * @param currentDeviceId Current device ID (to keep active if not logging out all)
     */
    @Transactional
    @CacheEvict(value = {"userDetails", "userDetailsById"}, allEntries = true)
    public void changePassword(UUID userId, ChangePasswordRequest request, String currentDeviceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw PasswordValidationException.incorrectCurrentPassword();
        }
        
        // Validate password confirmation
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw PasswordValidationException.passwordMismatch();
        }
        
        // Validate password strength
        List<String> violations = validatePassword(request.getNewPassword());
        if (!violations.isEmpty()) {
            throw new PasswordValidationException(
                    "Password does not meet security requirements",
                    violations.toArray(new String[0])
            );
        }
        
        // Check password history
        if (isPasswordReused(userId, request.getNewPassword())) {
            throw PasswordValidationException.passwordReused();
        }
        
        // Check if same as current
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new PasswordValidationException("New password cannot be the same as current password");
        }
        
        // Update password
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        
        // Save to password history
        savePasswordToHistory(userId, request.getNewPassword());
        
        // Handle session logout
        if (request.isLogoutAllDevices()) {
            tokenService.revokeAllSessions(userId);
        } else {
            tokenService.revokeOtherSessions(userId, currentDeviceId);
        }
        
        // Send confirmation email
        emailService.sendPasswordChangedEmail(user.getEmail(), user.getFirstName());
        
        auditLogService.log(userId, "PASSWORD_CHANGED", 
                "Password changed successfully", null);
        log.info("Password changed for user: {}", user.getEmail());
    }

    /**
     * Save password to history.
     */
    private void savePasswordToHistory(UUID userId, String rawPassword) {
        PasswordHistory history = PasswordHistory.builder()
                .userId(userId)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .build();
        passwordHistoryRepository.save(history);
        
        // Keep only last N passwords
        passwordHistoryRepository.deleteOldPasswords(userId, securityProperties.getPasswordHistoryCount());
    }
}
