package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when email verification is required but not completed.
 */
public class EmailNotVerifiedException extends AuthException {

    public EmailNotVerifiedException() {
        super("Email address has not been verified. Please check your email for verification link.",
                HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED");
    }

    public EmailNotVerifiedException(String email) {
        super(String.format("Email address '%s' has not been verified", email),
                HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED");
    }
}
