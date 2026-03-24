package com.enterprise.auth.service;

import com.enterprise.auth.config.properties.SecurityProperties;
import com.enterprise.auth.entity.LoginAttempt;
import com.enterprise.auth.exception.AccountLockedException;
import com.enterprise.auth.exception.RateLimitExceededException;
import com.enterprise.auth.repository.LoginAttemptRepository;
import com.enterprise.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;

/**
 * Service for tracking login attempts and implementing brute force protection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final String FAILED_ATTEMPTS_PREFIX = "login:failed:";
    private static final String ACCOUNT_LOCK_PREFIX = "login:locked:";
    private static final String IP_RATE_LIMIT_PREFIX = "login:ip:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final LoginAttemptRepository loginAttemptRepository;
    private final UserRepository userRepository;
    private final SecurityProperties securityProperties;

    /**
     * Check if login should be blocked due to brute force protection.
     *
     * @param email User email
     * @param ipAddress Client IP address
     */
    public void checkBruteForce(String email, String ipAddress) {
        // Check if account is locked
        if (isAccountLocked(email)) {
            long remainingMinutes = getAccountLockRemainingMinutes(email);
            log.warn("Account locked: {} - {} minutes remaining", email, remainingMinutes);
            throw new AccountLockedException(remainingMinutes);
        }
        
        // Check IP rate limiting
        if (isIpRateLimited(ipAddress)) {
            long retryAfter = getIpRateLimitRetryAfter(ipAddress);
            log.warn("IP rate limited: {} - {} seconds remaining", ipAddress, retryAfter);
            throw new RateLimitExceededException(retryAfter);
        }
    }

    /**
     * Record a failed login attempt.
     *
     * @param email User email
     * @param ipAddress Client IP address
     */
    @Transactional
    public void recordFailedLogin(String email, String ipAddress) {
        // Increment failed attempts counter
        String failedKey = FAILED_ATTEMPTS_PREFIX + email;
        Long attempts = redisTemplate.opsForValue().increment(failedKey);
        
        if (attempts == 1) {
            // Set expiration on first failure
            redisTemplate.expire(failedKey, Duration.ofMinutes(15));
        }
        
        log.debug("Failed login attempt {} for email: {}", attempts, email);
        
        // Check if should lock account
        int maxAttempts = securityProperties.getMaxLoginAttempts();
        if (attempts != null && attempts >= maxAttempts) {
            lockAccount(email);
        }
        
        // Increment IP rate limit counter
        String ipKey = IP_RATE_LIMIT_PREFIX + ipAddress;
        Long ipAttempts = redisTemplate.opsForValue().increment(ipKey);
        
        if (ipAttempts == 1) {
            redisTemplate.expire(ipKey, Duration.ofMinutes(1));
        }
        
        // Save to database for audit
        LoginAttempt attempt = LoginAttempt.builder()
                .email(email)
                .ipAddress(ipAddress)
                .success(false)
                .attemptTime(Instant.now())
                .failureReason("Invalid credentials")
                .build();
        loginAttemptRepository.save(attempt);
    }

    /**
     * Record a successful login attempt.
     *
     * @param email User email
     * @param ipAddress Client IP address
     */
    @Transactional
    public void recordSuccessfulLogin(String email, String ipAddress) {
        // Clear failed attempts
        String failedKey = FAILED_ATTEMPTS_PREFIX + email;
        redisTemplate.delete(failedKey);
        
        // Save to database for audit
        LoginAttempt attempt = LoginAttempt.builder()
                .email(email)
                .ipAddress(ipAddress)
                .success(true)
                .attemptTime(Instant.now())
                .build();
        loginAttemptRepository.save(attempt);
        
        log.debug("Successful login for email: {}", email);
    }

    /**
     * Lock an account due to too many failed attempts.
     *
     * @param email User email
     */
    private void lockAccount(String email) {
        int lockDuration = securityProperties.getAccountLockDurationMinutes();
        String lockKey = ACCOUNT_LOCK_PREFIX + email;
        
        redisTemplate.opsForValue().set(lockKey, Instant.now().toString(), 
                lockDuration, TimeUnit.MINUTES);
        
        // Also update database
        userRepository.findByEmail(email).ifPresent(user -> {
            user.setAccountLocked(true);
            user.setLockoutEndTime(Instant.now().plus(lockDuration, ChronoUnit.MINUTES));
            userRepository.save(user);
        });
        
        log.warn("Account locked due to too many failed attempts: {}", email);
    }

    /**
     * Check if account is locked.
     *
     * @param email User email
     * @return true if locked
     */
    public boolean isAccountLocked(String email) {
        String lockKey = ACCOUNT_LOCK_PREFIX + email;
        return Boolean.TRUE.equals(redisTemplate.hasKey(lockKey));
    }

    /**
     * Get remaining lock time in minutes.
     *
     * @param email User email
     * @return Remaining minutes
     */
    public long getAccountLockRemainingMinutes(String email) {
        String lockKey = ACCOUNT_LOCK_PREFIX + email;
        Long ttl = redisTemplate.getExpire(lockKey, TimeUnit.MINUTES);
        return ttl != null && ttl > 0 ? ttl : 0;
    }

    /**
     * Unlock an account manually.
     *
     * @param email User email
     */
    @Transactional
    public void unlockAccount(String email) {
        String lockKey = ACCOUNT_LOCK_PREFIX + email;
        String failedKey = FAILED_ATTEMPTS_PREFIX + email;
        
        redisTemplate.delete(lockKey);
        redisTemplate.delete(failedKey);
        
        userRepository.findByEmail(email).ifPresent(user -> {
            user.setAccountLocked(false);
            user.setLockoutEndTime(null);
            userRepository.save(user);
        });
        
        log.info("Account unlocked: {}", email);
    }

    /**
     * Check if IP is rate limited.
     *
     * @param ipAddress IP address
     * @return true if rate limited
     */
    public boolean isIpRateLimited(String ipAddress) {
        String ipKey = IP_RATE_LIMIT_PREFIX + ipAddress;
        Object attempts = redisTemplate.opsForValue().get(ipKey);
        
        if (attempts == null) {
            return false;
        }
        
        int maxIpAttempts = securityProperties.getMaxLoginAttemptsPerIp();
        int currentAttempts = Integer.parseInt(attempts.toString());
        
        return currentAttempts >= maxIpAttempts;
    }

    /**
     * Get retry after seconds for rate limited IP.
     *
     * @param ipAddress IP address
     * @return Seconds to wait
     */
    public long getIpRateLimitRetryAfter(String ipAddress) {
        String ipKey = IP_RATE_LIMIT_PREFIX + ipAddress;
        Long ttl = redisTemplate.getExpire(ipKey, TimeUnit.SECONDS);
        return ttl != null && ttl > 0 ? ttl : 60;
    }

    /**
     * Get failed attempt count for email.
     *
     * @param email User email
     * @return Number of failed attempts
     */
    public int getFailedAttemptCount(String email) {
        String failedKey = FAILED_ATTEMPTS_PREFIX + email;
        Object attempts = redisTemplate.opsForValue().get(failedKey);
        
        if (attempts == null) {
            return 0;
        }
        
        return Integer.parseInt(attempts.toString());
    }
}
