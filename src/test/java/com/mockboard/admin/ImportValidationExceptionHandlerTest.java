package com.mockboard.admin;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * IMEX-04/05: ImportValidationException → RFC 7807 ProblemDetail with code + errors[].
 */
class ImportValidationExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsImexValidationToProblemDetailWithCodeAndErrors() {
        ImportValidationException ex = new ImportValidationException(
                "Import validation failed",
                ImportValidationException.CODE_IMEX_VALIDATION,
                List.of(
                        new ImportValidationException.ErrorEntry(
                                "schemaVersion", "Unsupported schemaVersion: 99")));

        ProblemDetail detail = handler.handleImportValidation(ex);

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(detail.getTitle()).isEqualTo("Bad Request");
        assertThat(detail.getDetail()).isEqualTo("Import validation failed");
        assertThat(detail.getProperties()).containsEntry("code", "IMEX_VALIDATION");

        @SuppressWarnings("unchecked")
        List<Map<String, String>> errors = (List<Map<String, String>>) detail.getProperties().get("errors");
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).containsEntry("path", "schemaVersion");
        assertThat(errors.get(0)).containsEntry("message", "Unsupported schemaVersion: 99");
    }

    @Test
    void mapsPayloadTooLargeCode() {
        ImportValidationException ex = new ImportValidationException(
                "Package exceeds max size",
                ImportValidationException.CODE_PAYLOAD_TOO_LARGE,
                List.of());

        ProblemDetail detail = handler.handleImportValidation(ex);

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(detail.getProperties()).containsEntry("code", "PAYLOAD_TOO_LARGE");
        assertThat(detail.getProperties()).containsKey("errors");
    }

    @Test
    void mapsAssertValidationCodeWithIndexedErrorsPath() {
        // ASSERT-02 / D-11: ASSERT_VALIDATION → ProblemDetail code + errors[].path (asserts[i])
        ImportValidationException ex =
                new ImportValidationException(
                        "Assert validation failed",
                        ImportValidationException.CODE_ASSERT_VALIDATION,
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        "responses[0].bodyRule.asserts[2].path",
                                        "path must not be blank")));

        ProblemDetail detail = handler.handleImportValidation(ex);

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(detail.getProperties()).containsEntry("code", "ASSERT_VALIDATION");

        @SuppressWarnings("unchecked")
        List<Map<String, String>> errors =
                (List<Map<String, String>>) detail.getProperties().get("errors");
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).containsEntry("path", "responses[0].bodyRule.asserts[2].path");
        assertThat(errors.get(0)).containsEntry("message", "path must not be blank");
    }

    @Test
    void mapsAssertValidationNestedAssertGroupsPathInProblemDetail() {
        ImportValidationException ex =
                new ImportValidationException(
                        "Assert validation failed",
                        ImportValidationException.CODE_ASSERT_VALIDATION,
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        "responses[0].bodyRule.assertGroups[1][0].path",
                                        "path must not be blank"),
                                new ImportValidationException.ErrorEntry(
                                        "responses[0].bodyRule.assertGroups[1][1].value",
                                        "value is required for EQ")));

        ProblemDetail detail = handler.handleImportValidation(ex);

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(detail.getProperties()).containsEntry("code", "ASSERT_VALIDATION");

        @SuppressWarnings("unchecked")
        List<Map<String, String>> errors =
                (List<Map<String, String>>) detail.getProperties().get("errors");
        assertThat(errors).hasSize(2);
        assertThat(errors.get(0))
                .containsEntry("path", "responses[0].bodyRule.assertGroups[1][0].path");
        assertThat(errors.get(0)).containsEntry("message", "path must not be blank");
        assertThat(errors.get(1))
                .containsEntry("path", "responses[0].bodyRule.assertGroups[1][1].value");
        assertThat(errors.get(1)).containsEntry("message", "value is required for EQ");
    }
}
