package com.mockboard.admin;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Maps admin API failures to RFC 7807 {@link ProblemDetail} responses (D-06). Stack traces and
 * internal paths never cross the trust boundary (ASVS V7; reinforced by application.yml
 * {@code server.error.include-stacktrace=never}).
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        String message = ex.getMessage();
        ProblemDetail detail;
        if (message != null && message.startsWith("branchId=")) {
            String remainder = message.substring("branchId=".length());
            int space = remainder.indexOf(' ');
            String branchId = space > 0 ? remainder.substring(0, space) : remainder;
            boolean isScript = message.contains("Script");
            detail =
                    ProblemDetail.forStatusAndDetail(
                            HttpStatus.BAD_REQUEST,
                            isScript ? "分支动态渲染语法错误" : "分支模板语法错误");
            detail.setProperty("branchId", branchId);
        } else {
            detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        }
        detail.setTitle("Bad Request");
        return detail;
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail handleNotFound(EntityNotFoundException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        detail.setTitle("Resource Not Found");
        return detail;
    }

    @ExceptionHandler(OptimisticLockException.class)
    public ProblemDetail handleOptimisticLock(OptimisticLockException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "Configuration was modified by another user");
        detail.setTitle("Conflict");
        detail.setProperty("code", "VERSION_CONFLICT");
        return detail;
    }

    @ExceptionHandler(ImportValidationException.class)
    public ProblemDetail handleImportValidation(ImportValidationException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        detail.setTitle("Bad Request");
        detail.setProperty("code", ex.getCode());
        detail.setProperty(
                "errors",
                ex.getErrors().stream()
                        .map(e -> Map.of("path", e.path(), "message", e.message()))
                        .toList());
        return detail;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        String fieldSummary = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Validation failed");
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, fieldSummary);
        detail.setTitle("Bad Request");
        return handleExceptionInternal(ex, detail, headers, HttpStatus.BAD_REQUEST, request);
    }
}
