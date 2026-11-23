package com.spectest.web.service;

/**
 * Base runtime exception for SpecTest Web domain and infrastructure errors.
 * Keeps user-facing messages safe and free of raw stack traces (NFR-04).
 */
public class SpecTestException extends RuntimeException {

    private final String errorCode;

    public SpecTestException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public SpecTestException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
