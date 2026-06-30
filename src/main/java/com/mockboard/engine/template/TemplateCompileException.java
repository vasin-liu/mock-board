package com.mockboard.engine.template;

/** Thrown when a template fails compile-time validation (D-35/D-45). */
public class TemplateCompileException extends RuntimeException {

    public TemplateCompileException(String message) {
        super(message);
    }

    public TemplateCompileException(String message, Throwable cause) {
        super(message, cause);
    }
}
