package com.mockboard.engine.script;

/** Thrown when a script fails compile-time validation or static scan (D-19). */
public class ScriptCompileException extends RuntimeException {

    public ScriptCompileException(String message) {
        super(message);
    }

    public ScriptCompileException(String message, Throwable cause) {
        super(message, cause);
    }
}
