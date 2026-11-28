package com.spectest.web.service;

public class AstParseException extends SpecTestException {

    public AstParseException(String message) {
        super("AST_PARSE_ERROR", message);
    }

    public AstParseException(String message, Throwable cause) {
        super("AST_PARSE_ERROR", message, cause);
    }
}
