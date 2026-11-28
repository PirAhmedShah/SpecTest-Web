package com.spectest.web.service;

public class NotFoundException extends SpecTestException {

    public NotFoundException(String message) {
        super("RESOURCE_NOT_FOUND", message);
    }
}
