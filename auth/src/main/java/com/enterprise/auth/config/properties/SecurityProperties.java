package com.enterprise.auth.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "security")
public class SecurityProperties {
    private Password password = new Password();
    private RateLimit rateLimit = new RateLimit();
    private BruteForce bruteForce = new BruteForce();
    private Device device = new Device();
    private EmailVerification emailVerification = new EmailVerification();
    private PasswordReset passwordReset = new PasswordReset();
    private Mfa mfa = new Mfa();
    private IpWhitelist ipWhitelist = new IpWhitelist();
    private Cors cors = new Cors();
    private int bcryptStrength = 12;

    // Convenience getters
    public int getMaxDevicesPerUser() {
        return device.getMaxDevices();
    }

    public int getPasswordHistoryCount() {
        return password.getHistoryCount();
    }

    public int getMaxLoginAttempts() {
        return bruteForce.getMaxAttempts();
    }

    public int getAccountLockDurationMinutes() {
        return bruteForce.getLockoutDuration() / 60;
    }

    public int getMaxLoginAttemptsPerIp() {
        return bruteForce.getMaxAttempts() * 2; // Allow more attempts per IP
    }

    public int getBcryptStrength() {
        return bcryptStrength;
    }

    @Data
    public static class Password {
        private int minLength = 12;
        private int maxLength = 128;
        private boolean requireUppercase = true;
        private boolean requireLowercase = true;
        private boolean requireDigit = true;
        private boolean requireSpecial = true;
        private int historyCount = 5;
        private String commonPasswordsFile = "classpath:common-passwords.txt";
    }

    @Data
    public static class RateLimit {
        private boolean enabled = true;
        private int defaultLimit = 100;
        private int defaultWindow = 60; // seconds
    }

    @Data
    public static class BruteForce {
        private int maxAttempts = 5;
        private int lockoutDuration = 1800; // 30 minutes in seconds
        private boolean progressiveDelay = true;
    }

    @Data
    public static class Device {
        private int maxDevices = 3;
        private int sessionTimeout = 604800; // 7 days in seconds
    }

    @Data
    public static class EmailVerification {
        private boolean enabled = true;
        private int tokenExpiry = 86400; // 24 hours in seconds
        private int resendCooldown = 60; // 1 minute in seconds
    }

    @Data
    public static class PasswordReset {
        private int tokenExpiry = 3600; // 1 hour in seconds
        private int requestCooldown = 60; // 1 minute in seconds
        private boolean forceLogoutOnReset = true;
    }

    @Data
    public static class Mfa {
        private boolean enabled = true;
        private String issuer = "Enterprise Auth";
        private int backupCodesCount = 10;
    }

    @Data
    public static class IpWhitelist {
        private boolean enabled = false;
        private List<String> allowedIps = new ArrayList<>();
    }

    @Data
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000", "http://localhost:8080"));
        private List<String> allowedMethods = new ArrayList<>(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        private List<String> allowedHeaders = new ArrayList<>(List.of("*"));
        private boolean allowCredentials = true;
        private long maxAge = 3600;
    }
}
