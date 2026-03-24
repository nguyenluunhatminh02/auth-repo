package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.*;
import com.enterprise.auth.entity.enums.TokenType;
import com.enterprise.auth.exception.*;
import com.enterprise.auth.repository.*;
import com.enterprise.auth.security.JwtTokenProvider;
import com.enterprise.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Service for managing JWT tokens with Redis-backed storage.
 * Handles token blacklisting, refresh token rotation, and device session management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";
    private static final String REFRESH_TOKEN_PREFIX = "token:refresh:";
    private static final String USER_SESSIONS_PREFIX = "user:sessions:";
    private static final String DEVICE_TOKEN_PREFIX = "device:token:";

    private final JwtTokenProvider jwtTokenProvider;
    private final RedisTemplate<String, Object> redisTemplate;
    private final RedisTemplate<String, String> stringRedisTemplate;
    private final UserDeviceRepository userDeviceRepository;
    private final SecurityProperties securityProperties;

    /**
     * Store refresh token in Redis for validation.
     *
     * @param userId User ID
     * @param deviceId Device ID
     * @param refreshToken Refresh token
     */
    public void storeRefreshToken(UUID userId, String deviceId, String refreshToken) {
        String key = REFRESH_TOKEN_PREFIX + userId + ":" + deviceId;
        String tokenId = jwtTokenProvider.getTokenId(refreshToken);
        
        long expirationMs = jwtTokenProvider.getRefreshTokenExpirationMs();
        stringRedisTemplate.opsForValue().set(key, tokenId, expirationMs, TimeUnit.MILLISECONDS);
        
        // Also store device-to-token mapping for quick lookup
        String deviceKey = DEVICE_TOKEN_PREFIX + deviceId;
        stringRedisTemplate.opsForValue().set(deviceKey, tokenId, expirationMs, TimeUnit.MILLISECONDS);
        
        // Track user sessions
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        redisTemplate.opsForSet().add(sessionsKey, deviceId);
        redisTemplate.expire(sessionsKey, Duration.ofDays(30));
        
        log.debug("Stored refresh token for user {} on device {}", userId, deviceId);
    }

    /**
     * Validate refresh token against stored value.
     *
     * @param userId User ID
     * @param deviceId Device ID
     * @param refreshToken Refresh token to validate
     * @return true if valid
     */
    public boolean validateRefreshToken(UUID userId, String deviceId, String refreshToken) {
        String key = REFRESH_TOKEN_PREFIX + userId + ":" + deviceId;
        String storedTokenId = stringRedisTemplate.opsForValue().get(key);
        
        if (storedTokenId == null) {
            log.warn("No refresh token found for user {} on device {}", userId, deviceId);
            return false;
        }

        String tokenId = jwtTokenProvider.getTokenId(refreshToken);
        if (!storedTokenId.equals(tokenId)) {
            log.warn("Refresh token mismatch for user {} on device {}", userId, deviceId);
            // Possible token theft - invalidate all tokens for this device
            revokeDeviceSession(userId, deviceId);
            return false;
        }

        return true;
    }

    /**
     * Rotate refresh token - invalidate old and issue new.
     *
     * @param userPrincipal User principal
     * @param deviceId Device ID
     * @param oldRefreshToken Old refresh token
     * @return New refresh token
     */
    @Transactional
    public String rotateRefreshToken(UserPrincipal userPrincipal, String deviceId, String oldRefreshToken) {
        // Blacklist the old token
        blacklistToken(oldRefreshToken);
        
        // Generate new refresh token
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(userPrincipal, deviceId);
        
        // Store new refresh token
        storeRefreshToken(userPrincipal.getId(), deviceId, newRefreshToken);
        
        // Update device last active time
        userDeviceRepository.updateLastActiveAt(userPrincipal.getId(), deviceId, Instant.now());
        
        log.debug("Rotated refresh token for user {} on device {}", userPrincipal.getId(), deviceId);
        
        return newRefreshToken;
    }

    /**
     * Blacklist a token (add to Redis blacklist).
     *
     * @param token JWT token to blacklist
     */
    public void blacklistToken(String token) {
        try {
            String tokenId = jwtTokenProvider.getTokenId(token);
            long remainingMs = jwtTokenProvider.getRemainingTimeMillis(token);
            
            if (remainingMs > 0) {
                String key = TOKEN_BLACKLIST_PREFIX + tokenId;
                stringRedisTemplate.opsForValue().set(key, "1", remainingMs, TimeUnit.MILLISECONDS);
                log.debug("Blacklisted token {}", tokenId);
            }
        } catch (Exception e) {
            log.error("Error blacklisting token: {}", e.getMessage());
        }
    }

    /**
     * Check if token is blacklisted.
     *
     * @param token JWT token
     * @return true if blacklisted
     */
    public boolean isTokenBlacklisted(String token) {
        try {
            String tokenId = jwtTokenProvider.getTokenId(token);
            String key = TOKEN_BLACKLIST_PREFIX + tokenId;
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("Error checking token blacklist: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Revoke a specific device session.
     *
     * @param userId User ID
     * @param deviceId Device ID to revoke
     */
    @Transactional
    public void revokeDeviceSession(UUID userId, String deviceId) {
        // Remove refresh token
        String refreshKey = REFRESH_TOKEN_PREFIX + userId + ":" + deviceId;
        stringRedisTemplate.delete(refreshKey);
        
        // Remove device token mapping
        String deviceKey = DEVICE_TOKEN_PREFIX + deviceId;
        stringRedisTemplate.delete(deviceKey);
        
        // Remove from user sessions
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        redisTemplate.opsForSet().remove(sessionsKey, deviceId);
        
        // Deactivate device in database
        userDeviceRepository.deactivateDevice(userId, deviceId);
        
        log.info("Revoked session for user {} on device {}", userId, deviceId);
    }

    /**
     * Revoke all device sessions for a user.
     *
     * @param userId User ID
     */
    @Transactional
    public void revokeAllSessions(UUID userId) {
        // Get all device IDs for user
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        var deviceIds = redisTemplate.opsForSet().members(sessionsKey);
        
        if (deviceIds != null) {
            for (Object deviceId : deviceIds) {
                String did = deviceId.toString();
                String refreshKey = REFRESH_TOKEN_PREFIX + userId + ":" + did;
                stringRedisTemplate.delete(refreshKey);
                
                String deviceKey = DEVICE_TOKEN_PREFIX + did;
                stringRedisTemplate.delete(deviceKey);
            }
        }
        
        // Clear sessions set
        redisTemplate.delete(sessionsKey);
        
        // Deactivate all devices in database
        userDeviceRepository.deactivateAllDevices(userId);
        
        log.info("Revoked all sessions for user {}", userId);
    }

    /**
     * Revoke all sessions except current device.
     *
     * @param userId User ID
     * @param currentDeviceId Current device ID to keep
     */
    @Transactional
    public void revokeOtherSessions(UUID userId, String currentDeviceId) {
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        var deviceIds = redisTemplate.opsForSet().members(sessionsKey);
        
        if (deviceIds != null) {
            for (Object deviceId : deviceIds) {
                String did = deviceId.toString();
                if (!did.equals(currentDeviceId)) {
                    revokeDeviceSession(userId, did);
                }
            }
        }
        
        log.info("Revoked all other sessions for user {} except device {}", userId, currentDeviceId);
    }

    /**
     * Get count of active sessions for user.
     *
     * @param userId User ID
     * @return Number of active sessions
     */
    public int getActiveSessionCount(UUID userId) {
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        Long count = redisTemplate.opsForSet().size(sessionsKey);
        return count != null ? count.intValue() : 0;
    }

    /**
     * Check if user can create new session (max devices limit).
     *
     * @param userId User ID
     * @return true if can create new session
     */
    public boolean canCreateNewSession(UUID userId) {
        int maxDevices = securityProperties.getMaxDevicesPerUser();
        int activeCount = getActiveSessionCount(userId);
        return activeCount < maxDevices;
    }

    /**
     * Get list of active device IDs for user.
     *
     * @param userId User ID
     * @return List of device IDs
     */
    public List<String> getActiveDeviceIds(UUID userId) {
        String sessionsKey = USER_SESSIONS_PREFIX + userId;
        var deviceIds = redisTemplate.opsForSet().members(sessionsKey);
        
        if (deviceIds == null) {
            return List.of();
        }
        
        return deviceIds.stream()
                .map(Object::toString)
                .toList();
    }
}
