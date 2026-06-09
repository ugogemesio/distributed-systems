package com.smartspace.notification.exception;

public class ChaosSimulationException extends RuntimeException {

    public ChaosSimulationException(String message) {
        super(message);
    }

    public ChaosSimulationException(String message, Throwable cause) {
        super(message, cause);
    }
}
