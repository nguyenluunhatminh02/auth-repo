package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a token is invalid or expired.
 */
public class InvalidTokenException extends AuthException {

    public InvalidTokenException() {
        super("Token is invalid or expired", HttpStatus.UNAUTHORIZED, "INVALID_TOKEN");
    }

    public InvalidTokenException(String message) {
        super(message, HttpStatus.UNAUTHORIZED, "INVALID_TOKEN");
    }

    public InvalidTokenException(String tokenType, String reason) {
        super(String.format("%s token is %s", tokenType, reason), 
                HttpStatus.UNAUTHORIZED, "INVALID_TOKEN");
    }
}
