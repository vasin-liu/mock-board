package com.mockboard.admin.dto;

import com.mockboard.domain.MockConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Admin try-match / dry-run request (D-01). Collection-level
 * {@code POST /api/endpoints/try-match} body.
 */
public record TryMatchRequest(
        @Valid @NotNull Sample sample,
        @NotBlank String scope,
        @Valid Draft draft,
        UUID endpointId) {

    /**
     * Pasted sample request dimensions for evaluate-only matching.
     * Additive {@code parts} mirrors {@code BodySnapshot.MultipartPartView} (D-06);
     * omit for non-multipart / historical payloads.
     */
    public record Sample(
            @NotBlank String method,
            @NotBlank String path,
            Map<String, List<String>> query,
            Map<String, String> headers,
            String body,
            List<SamplePart> parts) {}

    /**
     * Structured multipart sample part (wire key {@code parts}).
     * Shape mirrors {@code BodySnapshot.MultipartPartView} without {@code valueTruncated}.
     */
    public record SamplePart(
            String name, boolean file, String submittedFilename, String textValue) {}

    /**
     * Unsaved endpoint shell + {@link MockConfig} for {@code scope=draft} (D-04).
     */
    public record Draft(String method, String path, Integer priority, @Valid MockConfig config) {}
}
