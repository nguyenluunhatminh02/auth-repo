package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.UserDevice;
import com.enterprise.auth.exception.DeviceLimitExceededException;
import com.enterprise.auth.repository.UserDeviceRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua_parser.Client;
import ua_parser.Parser;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for managing user devices and multi-device sessions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final UserDeviceRepository userDeviceRepository;
    private final TokenService tokenService;
    private final SecurityProperties securityProperties;
    private final Parser uaParser;

    /**
     * Register or update a device for user login.
     *
     * @param userId User ID
     * @param deviceId Device ID (generate if null)
     * @param deviceName Device name
     * @param deviceType Device type
     * @param request HTTP request for extracting device info
     * @return UserDevice
     */
    @Transactional
    public UserDevice registerDevice(UUID userId, String deviceId, String deviceName, 
                                      String deviceType, HttpServletRequest request) {
        // Generate device ID if not provided
        if (deviceId == null || deviceId.isEmpty()) {
            deviceId = UUID.randomUUID().toString();
        }

        // Check device limit
        int maxDevices = securityProperties.getMaxDevicesPerUser();
        long activeDevices = userDeviceRepository.countActiveDevices(userId);
        
        // Check if this device already exists
        Optional<UserDevice> existingDevice = userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId);
        
        if (existingDevice.isEmpty() && activeDevices >= maxDevices) {
            log.warn("Device limit exceeded for user {}. Active: {}, Max: {}", 
                    userId, activeDevices, maxDevices);
            throw new DeviceLimitExceededException(maxDevices, (int) activeDevices);
        }

        // Parse user agent
        String userAgent = request.getHeader("User-Agent");
        DeviceInfo deviceInfo = parseUserAgent(userAgent);
        
        // Get IP address
        String ipAddress = getClientIpAddress(request);

        UserDevice device;
        if (existingDevice.isPresent()) {
            // Update existing device
            device = existingDevice.get();
            device.setDeviceName(deviceName != null ? deviceName : deviceInfo.getDeviceName());
            device.setBrowser(deviceInfo.getBrowser());
            device.setBrowserVersion(deviceInfo.getBrowserVersion());
            device.setOperatingSystem(deviceInfo.getOperatingSystem());
            device.setOsVersion(deviceInfo.getOsVersion());
            device.setIpAddress(ipAddress);
            device.setLastActiveAt(Instant.now());
            device.setActive(true);
            device.setUserAgent(userAgent);
        } else {
            // Create new device
            device = UserDevice.builder()
                    .userId(userId)
                    .deviceId(deviceId)
                    .deviceName(deviceName != null ? deviceName : deviceInfo.getDeviceName())
                    .deviceType(deviceType != null ? deviceType : deviceInfo.getDeviceType())
                    .browser(deviceInfo.getBrowser())
                    .browserVersion(deviceInfo.getBrowserVersion())
                    .operatingSystem(deviceInfo.getOperatingSystem())
                    .osVersion(deviceInfo.getOsVersion())
                    .ipAddress(ipAddress)
                    .userAgent(userAgent)
                    .active(true)
                    .trusted(false)
                    .lastActiveAt(Instant.now())
                    .build();
        }

        device = userDeviceRepository.save(device);
        log.info("Registered device {} for user {}", deviceId, userId);
        
        return device;
    }

    /**
     * Get all active devices for a user.
     *
     * @param userId User ID
     * @return List of active devices
     */
    public List<UserDevice> getActiveDevices(UUID userId) {
        return userDeviceRepository.findByUserIdAndActive(userId, true);
    }

    /**
     * Deactivate a specific device.
     *
     * @param userId User ID
     * @param deviceId Device ID
     */
    @Transactional
    public void deactivateDevice(UUID userId, String deviceId) {
        tokenService.revokeDeviceSession(userId, deviceId);
        log.info("Deactivated device {} for user {}", deviceId, userId);
    }

    /**
     * Deactivate all devices for a user.
     *
     * @param userId User ID
     */
    @Transactional
    public void deactivateAllDevices(UUID userId) {
        tokenService.revokeAllSessions(userId);
        log.info("Deactivated all devices for user {}", userId);
    }

    /**
     * Deactivate all devices except current one.
     *
     * @param userId User ID
     * @param currentDeviceId Current device ID
     */
    @Transactional
    public void deactivateOtherDevices(UUID userId, String currentDeviceId) {
        tokenService.revokeOtherSessions(userId, currentDeviceId);
        log.info("Deactivated all other devices for user {} except {}", userId, currentDeviceId);
    }

    /**
     * Trust a device (skip MFA for future logins).
     *
     * @param userId User ID
     * @param deviceId Device ID
     */
    @Transactional
    public void trustDevice(UUID userId, String deviceId) {
        userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId)
                .ifPresent(device -> {
                    device.setTrusted(true);
                    userDeviceRepository.save(device);
                    log.info("Trusted device {} for user {}", deviceId, userId);
                });
    }

    /**
     * Check if device is trusted.
     *
     * @param userId User ID
     * @param deviceId Device ID
     * @return true if trusted
     */
    public boolean isDeviceTrusted(UUID userId, String deviceId) {
        return userDeviceRepository.findByUserIdAndDeviceId(userId, deviceId)
                .map(UserDevice::isTrusted)
                .orElse(false);
    }

    /**
     * Parse User-Agent string to extract device info.
     */
    private DeviceInfo parseUserAgent(String userAgent) {
        DeviceInfo info = new DeviceInfo();
        
        if (userAgent == null || userAgent.isEmpty()) {
            info.setDeviceName("Unknown Device");
            info.setDeviceType("UNKNOWN");
            return info;
        }

        try {
            Client client = uaParser.parse(userAgent);
            
            info.setBrowser(client.userAgent.family);
            info.setBrowserVersion(client.userAgent.major);
            info.setOperatingSystem(client.os.family);
            info.setOsVersion(client.os.major);
            
            // Determine device type
            String os = client.os.family.toLowerCase();
            String device = client.device.family.toLowerCase();
            
            if (device.contains("iphone") || device.contains("ipad") || os.contains("ios")) {
                info.setDeviceType("MOBILE_IOS");
            } else if (os.contains("android")) {
                info.setDeviceType("MOBILE_ANDROID");
            } else if (os.contains("windows") || os.contains("mac") || os.contains("linux")) {
                info.setDeviceType("DESKTOP");
            } else {
                info.setDeviceType("WEB");
            }
            
            // Generate device name
            info.setDeviceName(String.format("%s on %s", info.getBrowser(), info.getOperatingSystem()));
            
        } catch (Exception e) {
            log.warn("Failed to parse User-Agent: {}", e.getMessage());
            info.setDeviceName("Unknown Device");
            info.setDeviceType("UNKNOWN");
        }
        
        return info;
    }

    /**
     * Get client IP address from request.
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String[] headerNames = {
                "X-Forwarded-For",
                "Proxy-Client-IP",
                "WL-Proxy-Client-IP",
                "HTTP_X_FORWARDED_FOR",
                "HTTP_X_FORWARDED",
                "HTTP_FORWARDED_FOR",
                "HTTP_FORWARDED",
                "HTTP_CLIENT_IP",
                "HTTP_VIA",
                "REMOTE_ADDR"
        };

        for (String header : headerNames) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                // Handle multiple IPs (take first one)
                if (ip.contains(",")) {
                    ip = ip.split(",")[0].trim();
                }
                return ip;
            }
        }

        return request.getRemoteAddr();
    }

    /**
     * Device information holder.
     */
    @lombok.Data
    private static class DeviceInfo {
        private String deviceName;
        private String deviceType;
        private String browser;
        private String browserVersion;
        private String operatingSystem;
        private String osVersion;
    }
}
