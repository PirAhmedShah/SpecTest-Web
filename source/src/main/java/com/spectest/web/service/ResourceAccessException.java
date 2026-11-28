package com.spectest.web.service;

public class ResourceAccessException extends SpecTestException {

    public ResourceAccessException(String message) {
        super("ACCESS_DENIED", message);
    }
}
