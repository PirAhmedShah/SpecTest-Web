package com.spectest.web.service;

public class SandboxExecutionException extends SpecTestException {
    public SandboxExecutionException(String message, Throwable cause) {
        super("SANDBOX_ERROR", message, cause);
    }

    public SandboxExecutionException(String message) {
        super("SANDBOX_ERROR", message);
    }
}
