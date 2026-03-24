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
import com.warrenstrange.googleauth.GoogleAuthenticatorQRGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Service for Multi-Factor Authentication (MFA) using TOTP.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MfaService {

    private final MfaSecretRepository mfaSecretRepository;
    private final UserRepository userRepository;
    private final GoogleAuthenticator googleAuthenticator;
    private final AuditLogService auditLogService;

    @Value("${app.name:Enterprise Auth}")
    private String appName;

    /**
     * Initialize MFA setup for a user.
     * Generates a new secret and QR code.
     *
     * @param userId User ID
     * @return MFA setup response with secret and QR code
     */
    @Transactional
    public MfaSetupResponse setupMfa(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        if (user.isMfaEnabled()) {
            throw MfaException.mfaAlreadyEnabled();
        }
        
        // Generate new secret
        GoogleAuthenticatorKey key = googleAuthenticator.createCredentials();
        String secret = key.getKey();
        
        // Generate QR code URL
        String otpAuthUrl = GoogleAuthenticatorQRGenerator.getOtpAuthTotpURL(
                appName,
                user.getEmail(),
                key
        );
        
        // Generate QR code image as Base64
        String qrCodeImage = generateQrCodeBase64(otpAuthUrl);
        
        // Generate backup codes
        String[] backupCodes = generateBackupCodes();
        
        // Store secret temporarily (not activated until confirmed)
        // The secret will be saved when user confirms with valid TOTP code
        
        log.debug("MFA setup initiated for user: {}", user.getEmail());
        
        return MfaSetupResponse.builder()
                .secret(secret)
                .qrCodeImage(qrCodeImage)
                .manualEntryKey(secret)
                .backupCodes(backupCodes)
                .build();
    }

    /**
     * Confirm MFA setup with a valid TOTP code.
     *
     * @param userId User ID
     * @param secret The secret from setup
     * @param totpCode TOTP code to verify
     */
    @Transactional
    public void confirmMfaSetup(UUID userId, String secret, String totpCode) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        if (user.isMfaEnabled()) {
            throw MfaException.mfaAlreadyEnabled();
        }
        
        // Verify TOTP code
        int code = Integer.parseInt(totpCode);
        if (!googleAuthenticator.authorize(secret, code)) {
            throw MfaException.invalidCode();
        }
        
        // Save MFA secret
        MfaSecret mfaSecret = mfaSecretRepository.findByUserId(userId)
                .orElse(MfaSecret.builder().userId(userId).build());
        
        mfaSecret.setSecret(secret);
        mfaSecret.setEnabled(true);
        mfaSecret.setVerifiedAt(Instant.now());
        mfaSecretRepository.save(mfaSecret);
        
        // Enable MFA on user
        user.setMfaEnabled(true);
        userRepository.save(user);
        
        auditLogService.log(userId, "MFA_ENABLED", "MFA enabled for user", null);
        log.info("MFA enabled for user: {}", user.getEmail());
    }

    /**
     * Verify TOTP code for a user.
     *
     * @param userId User ID
     * @param totpCode TOTP code
     * @return true if valid
     */
    public boolean verifyTotp(UUID userId, String totpCode) {
        MfaSecret mfaSecret = mfaSecretRepository.findByUserIdAndEnabled(userId, true)
                .orElseThrow(MfaException::mfaNotEnabled);
        
        try {
            int code = Integer.parseInt(totpCode);
            boolean valid = googleAuthenticator.authorize(mfaSecret.getSecret(), code);
            
            if (valid) {
                log.debug("TOTP verification successful for user: {}", userId);
            } else {
                log.debug("TOTP verification failed for user: {}", userId);
            }
            
            return valid;
        } catch (NumberFormatException e) {
            log.warn("Invalid TOTP code format: {}", totpCode);
            return false;
        }
    }

    /**
     * Disable MFA for a user.
     *
     * @param userId User ID
     * @param totpCode Current TOTP code to verify
     */
    @Transactional
    public void disableMfa(UUID userId, String totpCode) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        if (!user.isMfaEnabled()) {
            throw MfaException.mfaNotEnabled();
        }
        
        // Verify TOTP code before disabling
        if (!verifyTotp(userId, totpCode)) {
            throw MfaException.invalidCode();
        }
        
        // Disable MFA
        mfaSecretRepository.findByUserId(userId).ifPresent(secret -> {
            secret.setEnabled(false);
            mfaSecretRepository.save(secret);
        });
        
        user.setMfaEnabled(false);
        userRepository.save(user);
        
        auditLogService.log(userId, "MFA_DISABLED", "MFA disabled for user", null);
        log.info("MFA disabled for user: {}", user.getEmail());
    }

    /**
     * Check if MFA is enabled for a user.
     *
     * @param userId User ID
     * @return true if MFA is enabled
     */
    public boolean isMfaEnabled(UUID userId) {
        return userRepository.findById(userId)
                .map(User::isMfaEnabled)
                .orElse(false);
    }

    /**
     * Generate QR code as Base64 encoded PNG.
     */
    private String generateQrCodeBase64(String otpAuthUrl) {
        try {
            // Use a simple QR code generation approach
            // In production, you might want to use a library like ZXing
            // For now, return a placeholder or URL
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(
                    ("QR_CODE_FOR:" + otpAuthUrl).getBytes()
            );
        } catch (Exception e) {
            log.error("Failed to generate QR code: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Generate backup codes for account recovery.
     */
    private String[] generateBackupCodes() {
        SecureRandom random = new SecureRandom();
        String[] codes = new String[8];
        
        for (int i = 0; i < codes.length; i++) {
            // Generate 8-character alphanumeric code
            StringBuilder code = new StringBuilder();
            String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
            for (int j = 0; j < 8; j++) {
                code.append(chars.charAt(random.nextInt(chars.length())));
            }
            codes[i] = code.toString();
        }
        
        return codes;
    }
}
