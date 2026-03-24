package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.dto.request.*;
import com.enterprise.auth.dto.response.AuthResponse;
import com.enterprise.auth.entity.*;
import com.enterprise.auth.entity.enums.TokenType;
import com.enterprise.auth.exception.*;
import com.enterprise.auth.repository.*;
import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Main authentication service handling login, registration, and token operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenService tokenService;
    private final DeviceService deviceService;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final SecurityProperties securityProperties;
    private final LoginAttemptService loginAttemptService;
    private final MfaService mfaService;
    private final AuditLogService auditLogService;

    /**
     * Authenticate user and generate JWT tokens.
     *
     * @param request Login request
     * @param httpRequest HTTP request for device info
     * @return Authentication response with tokens
     */
    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        String email = request.getEmail().toLowerCase();
        String ipAddress = getClientIpAddress(httpRequest);
        
        // Check if IP or account is locked due to brute force
        loginAttemptService.checkBruteForce(email, ipAddress);
        
        try {
            // Authenticate
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );
            
            SecurityContextHolder.getContext().setAuthentication(authentication);
            UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
            
            // Check if email is verified
            if (!userPrincipal.isEmailVerified()) {
                throw new EmailNotVerifiedException(email);
            }
            
            // Check if account is locked
            if (!userPrincipal.isAccountNonLocked()) {
                throw new AccountLockedException();
            }
            
            // Record successful login attempt
            loginAttemptService.recordSuccessfulLogin(email, ipAddress);
            
            // Check if MFA is enabled
            if (userPrincipal.isMfaEnabled()) {
                // Check if this device is trusted
                String deviceId = request.getDeviceId();
                if (deviceId != null && deviceService.isDeviceTrusted(userPrincipal.getId(), deviceId)) {
                    // Device is trusted, skip MFA
                    return createAuthResponse(userPrincipal, request, httpRequest);
                }
                
                // Generate MFA token and require verification
                String mfaToken = jwtTokenProvider.generateMfaToken(userPrincipal.getId());
                
                auditLogService.log(userPrincipal.getId(), "MFA_REQUIRED", 
                        "MFA verification required for login", ipAddress);
                
                return AuthResponse.mfaRequired(mfaToken);
            }
            
            // Generate tokens and register device
            return createAuthResponse(userPrincipal, request, httpRequest);
            
        } catch (org.springframework.security.authentication.BadCredentialsException e) {
            loginAttemptService.recordFailedLogin(email, ipAddress);
            throw new BadCredentialsException();
        } catch (org.springframework.security.authentication.LockedException e) {
            throw new AccountLockedException();
        } catch (org.springframework.security.authentication.DisabledException e) {
            throw new AuthException("Account is disabled", org.springframework.http.HttpStatus.FORBIDDEN);
        }
    }

    /**
     * Complete MFA verification and generate tokens.
     *
     * @param request MFA verification request
     * @param httpRequest HTTP request for device info
     * @return Authentication response with tokens
     */
    @Transactional
    public AuthResponse verifyMfa(MfaVerifyRequest request, HttpServletRequest httpRequest) {
        // Validate MFA token
        if (!jwtTokenProvider.validateToken(request.getMfaToken())) {
            throw new InvalidTokenException("MFA", "invalid or expired");
        }
        
        String tokenType = jwtTokenProvider.getTokenType(request.getMfaToken());
        if (!"MFA_PENDING".equals(tokenType)) {
            throw new InvalidTokenException("Invalid MFA token");
        }
        
        UUID userId = jwtTokenProvider.getUserIdFromToken(request.getMfaToken());
        User user = userRepository.findByIdWithRolesAndPermissions(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        // Verify TOTP code
        if (!mfaService.verifyTotp(userId, request.getTotpCode())) {
            String ipAddress = getClientIpAddress(httpRequest);
            auditLogService.log(userId, "MFA_FAILED", "Invalid TOTP code", ipAddress);
            throw MfaException.invalidCode();
        }
        
        UserPrincipal userPrincipal = UserPrincipal.create(user);
        
        // Create device and tokens
        LoginRequest loginRequest = LoginRequest.builder()
                .deviceId(request.getDeviceId())
                .deviceName(request.getDeviceName())
                .deviceType(request.getDeviceType())
                .build();
        
        return createAuthResponse(userPrincipal, loginRequest, httpRequest);
    }

    /**
     * Register a new user.
     *
     * @param request Registration request
     * @return Authentication response (without tokens if email verification is required)
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.getEmail().toLowerCase();
        
        // Check if email already exists
        if (userRepository.existsByEmail(email)) {
            throw new ResourceAlreadyExistsException("User", "email", email);
        }
        
        // Validate password confirmation
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw PasswordValidationException.passwordMismatch();
        }
        
        // Get default user role
        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new ResourceNotFoundException("Role", "name", "USER"));
        
        // Create user
        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phoneNumber(request.getPhoneNumber())
                .roles(new HashSet<>(Set.of(userRole)))
                .enabled(true)
                .emailVerified(false)
                .accountLocked(false)
                .mfaEnabled(false)
                .build();
        
        user = userRepository.save(user);
        
        // Save password to history
        savePasswordToHistory(user.getId(), request.getPassword());
        
        // Create email verification token
        String verificationToken = UUID.randomUUID().toString();
        VerificationToken token = VerificationToken.builder()
                .token(verificationToken)
                .tokenType(TokenType.EMAIL_VERIFICATION)
                .userId(user.getId())
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .used(false)
                .build();
        verificationTokenRepository.save(token);
        
        // TODO: Send verification email (implemented in EmailService)
        
        log.info("User registered: {}", email);
        auditLogService.log(user.getId(), "USER_REGISTERED", 
                "User registered, awaiting email verification", null);
        
        // Return response without tokens (email verification required)
        return AuthResponse.builder()
                .mfaRequired(false)
                .user(AuthResponse.UserInfo.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .build())
                .build();
    }

    /**
     * Refresh access token using refresh token.
     *
     * @param request Refresh token request
     * @return New authentication response with rotated tokens
     */
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();
        
        // Validate refresh token
        if (!jwtTokenProvider.validateRefreshToken(refreshToken)) {
            throw new InvalidTokenException("Refresh", "invalid or expired");
        }
        
        // Check if token is blacklisted
        if (tokenService.isTokenBlacklisted(refreshToken)) {
            throw new InvalidTokenException("Refresh token has been revoked");
        }
        
        UUID userId = jwtTokenProvider.getUserIdFromToken(refreshToken);
        String deviceId = jwtTokenProvider.getDeviceIdFromToken(refreshToken);
        
        // Validate against stored refresh token
        if (!tokenService.validateRefreshToken(userId, deviceId, refreshToken)) {
            throw new InvalidTokenException("Invalid refresh token");
        }
        
        // Get user
        User user = userRepository.findByIdWithRolesAndPermissions(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        if (!user.isEnabled() || user.isAccountLocked()) {
            throw new AuthException("Account is disabled or locked", 
                    org.springframework.http.HttpStatus.FORBIDDEN);
        }
        
        UserPrincipal userPrincipal = UserPrincipal.create(user);
        
        // Rotate refresh token
        String newRefreshToken = tokenService.rotateRefreshToken(userPrincipal, deviceId, refreshToken);
        
        // Generate new access token
        String newAccessToken = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);
        
        log.debug("Refreshed tokens for user {} on device {}", userId, deviceId);
        
        return AuthResponse.of(
                newAccessToken,
                newRefreshToken,
                jwtTokenProvider.getAccessTokenExpirationMs() / 1000,
                mapToUserInfo(userPrincipal)
        );
    }

    /**
     * Logout user from current device.
     *
     * @param accessToken Current access token
     * @param deviceId Device ID
     */
    @Transactional
    public void logout(String accessToken, String deviceId) {
        UUID userId = jwtTokenProvider.getUserIdFromToken(accessToken);
        
        // Blacklist access token
        tokenService.blacklistToken(accessToken);
        
        // Revoke device session
        tokenService.revokeDeviceSession(userId, deviceId);
        
        SecurityContextHolder.clearContext();
        
        auditLogService.log(userId, "LOGOUT", "User logged out", null);
        log.info("User {} logged out from device {}", userId, deviceId);
    }

    /**
     * Logout user from all devices.
     *
     * @param userId User ID
     */
    @Transactional
    @CacheEvict(value = {"userDetails", "userDetailsById"}, allEntries = true)
    public void logoutAllDevices(UUID userId) {
        tokenService.revokeAllSessions(userId);
        
        SecurityContextHolder.clearContext();
        
        auditLogService.log(userId, "LOGOUT_ALL", "User logged out from all devices", null);
        log.info("User {} logged out from all devices", userId);
    }

    /**
     * Verify email address.
     *
     * @param token Verification token
     */
    @Transactional
    public void verifyEmail(String token) {
        VerificationToken verificationToken = verificationTokenRepository
                .findByTokenAndTokenType(token, TokenType.EMAIL_VERIFICATION)
                .orElseThrow(() -> new InvalidTokenException("Verification token not found"));
        
        if (verificationToken.isUsed()) {
            throw new InvalidTokenException("Verification token already used");
        }
        
        if (verificationToken.isExpired()) {
            throw new InvalidTokenException("Verification token has expired");
        }
        
        // Mark email as verified
        User user = userRepository.findById(verificationToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", verificationToken.getUserId()));
        
        user.setEmailVerified(true);
        userRepository.save(user);
        
        // Mark token as used
        verificationToken.setUsed(true);
        verificationTokenRepository.save(verificationToken);
        
        auditLogService.log(user.getId(), "EMAIL_VERIFIED", "Email address verified", null);
        log.info("Email verified for user: {}", user.getEmail());
    }

    /**
     * Create authentication response with tokens.
     */
    private AuthResponse createAuthResponse(UserPrincipal userPrincipal, LoginRequest request, 
                                             HttpServletRequest httpRequest) {
        // Check device limit
        if (!tokenService.canCreateNewSession(userPrincipal.getId())) {
            String deviceId = request.getDeviceId();
            if (deviceId == null || !tokenService.getActiveDeviceIds(userPrincipal.getId()).contains(deviceId)) {
                throw new DeviceLimitExceededException(securityProperties.getMaxDevicesPerUser());
            }
        }
        
        // Register device
        UserDevice device = deviceService.registerDevice(
                userPrincipal.getId(),
                request.getDeviceId(),
                request.getDeviceName(),
                request.getDeviceType(),
                httpRequest
        );
        
        String deviceId = device.getDeviceId();
        
        // Generate tokens
        String accessToken = jwtTokenProvider.generateAccessToken(userPrincipal, deviceId);
        String refreshToken = jwtTokenProvider.generateRefreshToken(userPrincipal, deviceId);
        
        // Store refresh token
        tokenService.storeRefreshToken(userPrincipal.getId(), deviceId, refreshToken);
        
        // Update last login
        userRepository.updateLastLoginAt(userPrincipal.getId(), Instant.now());
        
        String ipAddress = getClientIpAddress(httpRequest);
        auditLogService.log(userPrincipal.getId(), "LOGIN_SUCCESS", 
                "User logged in from device: " + device.getDeviceName(), ipAddress);
        
        return AuthResponse.of(
                accessToken,
                refreshToken,
                jwtTokenProvider.getAccessTokenExpirationMs() / 1000,
                mapToUserInfo(userPrincipal)
        );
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
        int maxHistory = securityProperties.getPasswordHistoryCount();
        passwordHistoryRepository.deleteOldPasswords(userId, maxHistory);
    }

    /**
     * Map UserPrincipal to UserInfo DTO.
     */
    private AuthResponse.UserInfo mapToUserInfo(UserPrincipal userPrincipal) {
        return AuthResponse.UserInfo.builder()
                .id(userPrincipal.getId().toString())
                .email(userPrincipal.getEmail())
                .firstName(userPrincipal.getFirstName())
                .lastName(userPrincipal.getLastName())
                .roles(userPrincipal.getRoleNames())
                .mfaEnabled(userPrincipal.isMfaEnabled())
                .build();
    }

    /**
     * Get client IP address from request.
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String[] headerNames = {
                "X-Forwarded-For",
                "Proxy-Client-IP",
                "WL-Proxy-Client-IP"
        };

        for (String header : headerNames) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                if (ip.contains(",")) {
                    ip = ip.split(",")[0].trim();
                }
                return ip;
            }
        }

        return request.getRemoteAddr();
    }
}
