package com.enterprise.auth.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when maximum device limit is reached.
 */
public class DeviceLimitExceededException extends AuthException {

    private final int maxDevices;
    private final int currentDevices;

    public DeviceLimitExceededException(int maxDevices) {
        super(String.format("Maximum device limit (%d) reached. Please logout from another device to continue.", 
                maxDevices), HttpStatus.CONFLICT, "DEVICE_LIMIT_EXCEEDED");
        this.maxDevices = maxDevices;
        this.currentDevices = maxDevices;
    }

    public DeviceLimitExceededException(int maxDevices, int currentDevices) {
        super(String.format("Maximum device limit (%d) reached. Currently logged in on %d devices.", 
                maxDevices, currentDevices), HttpStatus.CONFLICT, "DEVICE_LIMIT_EXCEEDED");
        this.maxDevices = maxDevices;
        this.currentDevices = currentDevices;
    }

    public int getMaxDevices() {
        return maxDevices;
    }

    public int getCurrentDevices() {
        return currentDevices;
    }
}
