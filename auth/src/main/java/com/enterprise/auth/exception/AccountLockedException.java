package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when user account is locked.
 */
public class AccountLockedException extends AuthException {

    private final long lockDurationMinutes;

    public AccountLockedException() {
        super("Account is locked due to too many failed login attempts", 
                HttpStatus.LOCKED, "ACCOUNT_LOCKED");
        this.lockDurationMinutes = 0;
    }

    public AccountLockedException(long lockDurationMinutes) {
        super(String.format("Account is locked. Please try again in %d minutes", lockDurationMinutes),
                HttpStatus.LOCKED, "ACCOUNT_LOCKED");
        this.lockDurationMinutes = lockDurationMinutes;
    }

    public long getLockDurationMinutes() {
        return lockDurationMinutes;
    }
}
