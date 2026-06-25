package com.mockboard.admin.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Rejects identical {@code (name, value)} header rows on a branch (D-23). Duplicate header names
 * with different values (e.g. multiple {@code Set-Cookie}) remain valid.
 */
@Documented
@Constraint(validatedBy = NoDuplicateHeaderLinesValidator.class)
@Target({ElementType.FIELD, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface AssertNoDuplicateHeaderLines {

    String message() default "存在完全相同的 Header 行";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
