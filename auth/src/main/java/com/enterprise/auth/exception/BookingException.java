package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown for ticket booking related errors (sold out, reservation expired, etc.).
 */
public class BookingException extends AuthException {

    public BookingException(String message) {
        super(message, HttpStatus.CONFLICT, "BOOKING_ERROR");
    }

    public BookingException(String message, HttpStatus status) {
        super(message, status, "BOOKING_ERROR");
    }

    public BookingException(String message, HttpStatus status, String errorCode) {
        super(message, status, errorCode);
    }
}
