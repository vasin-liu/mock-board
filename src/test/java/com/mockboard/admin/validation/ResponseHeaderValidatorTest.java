package com.mockboard.admin.validation;

import com.mockboard.domain.MockConfig;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ResponseHeaderValidatorTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDownValidator() {
        factory.close();
    }

    @Test
    void allowsDuplicateNamesWithDifferentValues() {
        List<MockConfig.ResponseHeader> headers =
                List.of(
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=1"),
                        new MockConfig.ResponseHeader("Set-Cookie", "sid=2"));

        assertThat(validator.validate(new HeaderHolder(headers))).isEmpty();
    }

    @Test
    void rejectsDuplicateNameValuePairs() {
        List<MockConfig.ResponseHeader> headers =
                List.of(
                        new MockConfig.ResponseHeader("X-Trace", "abc"),
                        new MockConfig.ResponseHeader("X-Trace", "abc"));

        Set<?> violations = validator.validate(new HeaderHolder(headers));
        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().toString()).contains("存在完全相同的 Header 行");
    }

    @Test
    void allowsSingleHeaderRow() {
        List<MockConfig.ResponseHeader> headers = List.of(new MockConfig.ResponseHeader("X-Custom", "ok"));

        assertThat(validator.validate(new HeaderHolder(headers))).isEmpty();
    }

    private record HeaderHolder(@AssertNoDuplicateHeaderLines List<MockConfig.ResponseHeader> headers) {}
}
