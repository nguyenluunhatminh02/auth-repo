package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when authentication fails due to invalid credentials.
 */
public class BadCredentialsException extends AuthException {

    public BadCredentialsException() {
        super("Invalid email or password", HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS");
    }

    public BadCredentialsException(String message) {
        super(message, HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS");
    }
}
