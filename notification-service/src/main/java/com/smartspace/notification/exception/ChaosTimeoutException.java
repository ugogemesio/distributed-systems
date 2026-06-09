package com.smartspace.notification.exception;

public class ChaosTimeoutException extends ChaosSimulationException {

    public ChaosTimeoutException(String message) {
        super(message);
    }

    public ChaosTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
