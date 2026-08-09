package com.mockboard.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mockboard.admin.validation.AssertNoDuplicateHeaderLines;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.JsonSemanticMode;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.engine.matching.QueryMatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Structured payload persisted into the {@code jsonb} document column of {@link MockEndpoint}
 * (D-01/D-02). Mapped via Hibernate {@code @JdbcTypeCode(SqlTypes.JSON)} to a record — never a
 * raw String — to avoid H2's double-escaping of JSON string literals (Pitfall 4).
 *
 * <p>Phase 4 adds {@code responses[]} for multi-branch matching (RESP-01). Legacy top-level
 * {@code body}/{@code queryRules}/etc. remain for migration read-only until normalized (D-11).
 *
 * <p>{@code @JsonIgnoreProperties(ignoreUnknown = true)} keeps deserialization forward-compatible
 * as the document shape evolves (D-02).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockConfig(
        String description,
        @Valid @Size(min = 1) List<ResponseBranch> responses,
        @Size(max = 1_048_576)
        String body,
        @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$")
        String contentType,
        List<QueryRule> queryRules,
        List<HeaderRule> headerRules,
        BodyRule bodyRule) {

    public MockConfig(String description) {
        this(description, null, null, null, null, null, null);
    }

    public MockConfig(String description, String body, String contentType) {
        this(description, null, body, contentType, null, null, null);
    }

    /** Response body interpretation: static literal, Handlebars template, or GraalJS script (D-02/D-03/D-26). */
    public enum BodyMode {
        @JsonProperty("static")
        STATIC,
        @JsonProperty("template")
        TEMPLATE,
        @JsonProperty("script")
        SCRIPT;

        public static BodyMode normalize(BodyMode mode) {
            return mode != null ? mode : STATIC;
        }
    }

    /** Extended fault mode; omit/null means no extended fault (D-01/D-02). */
    public enum FaultMode {
        @JsonProperty("timeout")
        TIMEOUT,
        @JsonProperty("connection_reset")
        CONNECTION_RESET,
        @JsonProperty("malformed")
        MALFORMED
    }

    /** Timeout sub-mode when {@link FaultMode#TIMEOUT} (D-05). */
    public enum TimeoutStyle {
        @JsonProperty("close")
        CLOSE,
        @JsonProperty("gateway")
        GATEWAY
    }

    /** Malformed response preset when {@link FaultMode#MALFORMED} (D-09). */
    public enum MalformedPreset {
        @JsonProperty("truncated_body")
        TRUNCATED_BODY,
        @JsonProperty("wrong_content_length")
        WRONG_CONTENT_LENGTH,
        @JsonProperty("invalid_json")
        INVALID_JSON
    }

    /** Single default branch used when clients omit {@code responses[]} on create (Open Q6). */
    public static ResponseBranch emptyDefaultBranch() {
        return new ResponseBranch(
                UUID.randomUUID().toString(),
                null,
                true,
                null,
                true,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    /**
     * Ensures at least one branch exists, wrapping legacy top-level fields into a default branch when
     * {@code responses[]} is absent. Preserves legacy fields for transitional engine reads.
     */
    public static MockConfig ensureResponses(MockConfig config) {
        MockConfig source = config != null ? config : new MockConfig(null);
        if (source.responses() != null && !source.responses().isEmpty()) {
            return source;
        }
        ResponseBranch branch =
                new ResponseBranch(
                        UUID.randomUUID().toString(),
                        null,
                        true,
                        source.description(),
                        true,
                        source.queryRules(),
                        source.headerRules(),
                        source.bodyRule(),
                        null,
                        source.contentType(),
                        null,
                        null,
                        source.body(),
                        null,
                        null,
                        null,
                        null);
        return new MockConfig(
                source.description(),
                List.of(branch),
                source.body(),
                source.contentType(),
                source.queryRules(),
                source.headerRules(),
                source.bodyRule());
    }

    public ResponseBranch resolveDefaultBranch() {
        if (responses == null || responses.isEmpty()) {
            return null;
        }
        return responses.stream()
                .filter(ResponseBranch::isDefault)
                .findFirst()
                .orElse(responses.getFirst());
    }

    /** Legacy top-level fields take precedence until migration clears them (D-11). */
    public List<QueryRule> effectiveQueryRules() {
        if (queryRules != null) {
            return queryRules;
        }
        ResponseBranch branch = resolveDefaultBranch();
        return branch != null ? branch.queryRules() : null;
    }

    public List<HeaderRule> effectiveHeaderRules() {
        if (headerRules != null) {
            return headerRules;
        }
        ResponseBranch branch = resolveDefaultBranch();
        return branch != null ? branch.headerRules() : null;
    }

    public BodyRule effectiveBodyRule() {
        if (bodyRule != null) {
            return bodyRule;
        }
        ResponseBranch branch = resolveDefaultBranch();
        return branch != null ? branch.bodyRule() : null;
    }

    public String effectiveBody() {
        if (body != null) {
            return body;
        }
        ResponseBranch branch = resolveDefaultBranch();
        return branch != null ? branch.body() : null;
    }

    public String effectiveContentType() {
        if (contentType != null) {
            return contentType;
        }
        ResponseBranch branch = resolveDefaultBranch();
        return branch != null ? branch.contentType() : null;
    }

    public record ResponseBranch(
            @NotBlank String id,
            @Size(max = 128) String name,
            boolean enabled,
            String description,
            boolean isDefault,
            List<QueryRule> queryRules,
            List<HeaderRule> headerRules,
            BodyRule bodyRule,
            @Min(100) @Max(599) Integer statusCode,
            @Pattern(regexp = "^[\\w.+-]+/[\\w.+-]+$") String contentType,
            @Valid @AssertNoDuplicateHeaderLines @Size(max = 64) List<ResponseHeader> headers,
            @Schema(
                            description = "Response body mode: static literal, Handlebars template, or GraalJS script",
                            allowableValues = {"static", "template", "script"},
                            example = "template")
                    BodyMode bodyMode,
            @Schema(
                            description = "Response body; Handlebars when bodyMode=template; JavaScript when bodyMode=script",
                            example = "{\"name\":\"{{faker 'name.fullName'}}\"}")
                    @Size(max = 1_048_576)
                    String body,
            @Schema(
                            description = "Fixed response delay in milliseconds; omit or null for no delay",
                            example = "500")
                    @Min(1)
                    @Max(60_000)
                    Integer delayMs,
            @Schema(
                            description =
                                    "Extended fault mode: timeout, connection_reset, or malformed; omit/null for off",
                            allowableValues = {"timeout", "connection_reset", "malformed"},
                            example = "timeout")
                    FaultMode faultMode,
            @Schema(
                            description = "Required when faultMode=timeout: close or gateway",
                            allowableValues = {"close", "gateway"},
                            example = "close")
                    TimeoutStyle timeoutStyle,
            @Schema(
                            description =
                                    "Required when faultMode=malformed: truncated_body, wrong_content_length, or invalid_json",
                            allowableValues = {"truncated_body", "wrong_content_length", "invalid_json"},
                            example = "truncated_body")
                    MalformedPreset malformedPreset) {}

    public record ResponseHeader(@NotBlank String name, @Size(max = 4096) String value) {}

    public record QueryRule(String name, QueryMatchType type, @Size(max = 512) String value) {}

    public record HeaderRule(String name, HeaderMatchType type, @Size(max = 512) String value) {}

    public record BodyRule(
            BodyMatchType type,
            @Size(max = 1_048_576) String value,
            JsonSemanticMode semanticMode,
            List<BodyAssert> asserts,
            List<List<BodyAssert>> assertGroups,
            List<MultipartFieldRule> multipartFields) {}

    /**
     * Single path assertion for {@link BodyMatchType#JSON_ASSERT} (D-01, D-03).
     */
    public record BodyAssert(String path, JsonAssertOp op, String value) {}

    /**
     * Single multipart field rule for {@link BodyMatchType#MULTIPART_FIELDS} (D-07, D-08, D-09).
     */
    public record MultipartFieldRule(String name, MultipartFieldOp op, String value) {}
}
