package com.spectest.web.service;

public class LlmIntegrationException extends SpecTestException {

    public LlmIntegrationException(String message) {
        super("LLM_ERROR", message);
    }

    public LlmIntegrationException(String message, Throwable cause) {
        super("LLM_ERROR", message, cause);
    }
}
