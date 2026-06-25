package com.mockboard.admin.validation;

import com.mockboard.domain.MockConfig;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Case-sensitive {@code (name, value)} duplicate detection for branch response headers (D-23). */
public class NoDuplicateHeaderLinesValidator
        implements ConstraintValidator<AssertNoDuplicateHeaderLines, List<MockConfig.ResponseHeader>> {

    @Override
    public boolean isValid(List<MockConfig.ResponseHeader> headers, ConstraintValidatorContext context) {
        if (headers == null || headers.isEmpty()) {
            return true;
        }
        Set<HeaderPair> seen = new HashSet<>();
        for (MockConfig.ResponseHeader header : headers) {
            if (header == null) {
                continue;
            }
            if (!seen.add(new HeaderPair(header.name(), header.value()))) {
                return false;
            }
        }
        return true;
    }

    private record HeaderPair(String name, String value) {}
}
