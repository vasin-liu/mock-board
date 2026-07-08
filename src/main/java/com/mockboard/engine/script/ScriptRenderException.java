package com.mockboard.engine.script;

/** Thrown when script execution fails at dispatch time (D-15, D-16). */
public class ScriptRenderException extends RuntimeException {

    public ScriptRenderException(String message) {
        super(message);
    }

    public ScriptRenderException(String message, Throwable cause) {
        super(message, cause);
    }
}
