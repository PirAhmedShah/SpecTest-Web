package com.spectest.web.service;

public class ValidationException extends SpecTestException {
    public ValidationException(String message) {
        super("VALIDATION_ERROR", message);
    }
}
