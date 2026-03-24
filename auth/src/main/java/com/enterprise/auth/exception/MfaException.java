package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when MFA verification fails.
 */
public class MfaException extends AuthException {

    public MfaException(String message) {
        super(message, HttpStatus.UNAUTHORIZED, "MFA_ERROR");
    }

    public static MfaException invalidCode() {
        return new MfaException("Invalid MFA code");
    }

    public static MfaException mfaRequired() {
        return new MfaException("MFA verification is required");
    }

    public static MfaException mfaNotEnabled() {
        return new MfaException("MFA is not enabled for this account");
    }

    public static MfaException mfaAlreadyEnabled() {
        return new MfaException("MFA is already enabled for this account");
    }
}
