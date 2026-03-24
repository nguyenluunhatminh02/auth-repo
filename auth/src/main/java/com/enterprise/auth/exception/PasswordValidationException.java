package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when password validation fails.
 */
public class PasswordValidationException extends AuthException {

    private final String[] violations;

    public PasswordValidationException(String message) {
        super(message, HttpStatus.BAD_REQUEST, "PASSWORD_VALIDATION_ERROR");
        this.violations = new String[]{message};
    }

    public PasswordValidationException(String message, String[] violations) {
        super(message, HttpStatus.BAD_REQUEST, "PASSWORD_VALIDATION_ERROR");
        this.violations = violations;
    }

    public String[] getViolations() {
        return violations;
    }

    public static PasswordValidationException passwordMismatch() {
        return new PasswordValidationException("Password and confirmation do not match");
    }

    public static PasswordValidationException incorrectCurrentPassword() {
        return new PasswordValidationException("Current password is incorrect");
    }

    public static PasswordValidationException passwordReused() {
        return new PasswordValidationException("Password has been used recently. Please choose a different password.");
    }
}
