package com.mockboard.admin;

import java.util.List;
import java.util.Objects;

/**
 * Recoverable IMEX / OpenAPI / assert validation failure (IMEX-04/05, OAS-01, ASSERT-02). Carries a
 * ProblemDetail-ready {@code code} ({@link #CODE_IMEX_VALIDATION},
 * {@link #CODE_PAYLOAD_TOO_LARGE}, {@link #CODE_OAS_VALIDATION}, or
 * {@link #CODE_ASSERT_VALIDATION}) and structured
 * {@code errors[]} entries with {@code path} + {@code message}.
 */
public class ImportValidationException extends RuntimeException {

    public static final String CODE_IMEX_VALIDATION = "IMEX_VALIDATION";
    public static final String CODE_PAYLOAD_TOO_LARGE = "PAYLOAD_TOO_LARGE";
    /** OpenAPI document gate / parse failures (D-18, D-19). */
    public static final String CODE_OAS_VALIDATION = "OAS_VALIDATION";
    /** JSON_ASSERT save-time field errors (ASSERT-02 / D-11). */
    public static final String CODE_ASSERT_VALIDATION = "ASSERT_VALIDATION";

    private final String code;
    private final List<ErrorEntry> errors;

    /**
     * One field-level validation error for ProblemDetail {@code errors[]}.
     */
    public record ErrorEntry(String path, String message) {
        public ErrorEntry {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(message, "message");
        }
    }

    public ImportValidationException(String detail, List<ErrorEntry> errors) {
        this(detail, CODE_IMEX_VALIDATION, errors);
    }

    public ImportValidationException(String detail, String code, List<ErrorEntry> errors) {
        super(detail);
        this.code = code != null ? code : CODE_IMEX_VALIDATION;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public String getCode() {
        return code;
    }

    public List<ErrorEntry> getErrors() {
        return errors;
    }
}
