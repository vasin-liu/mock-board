package com.mockboard.admin.openapi;

import com.mockboard.admin.ImexProperties;
import com.mockboard.admin.ImportValidationException;
import io.swagger.parser.OpenAPIParser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Hard gate before draft mapping: UTF-8 max-bytes (D-20), Swagger 2 / non-3.x sniff (D-18/D-19),
 * then {@code OpenAPIParser.readContents} only (no {@code readLocation} / remote fetch).
 */
@Component
public class OpenApiDocumentGate {

    private static final String EXPECTED_OPENAPI = "expected openapi: 3.0.x or 3.1.x";

    private final ImexProperties imexProperties;
    private final ObjectMapper objectMapper;

    @Autowired
    public OpenApiDocumentGate(ImexProperties imexProperties) {
        this(imexProperties, new ObjectMapper());
    }

    /** Package-private for unit tests that inject a custom ObjectMapper. */
    OpenApiDocumentGate(ImexProperties imexProperties, ObjectMapper objectMapper) {
        this.imexProperties = Objects.requireNonNull(imexProperties, "imexProperties");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    /**
     * Validate raw OpenAPI text and return the parsed model.
     *
     * @throws ImportValidationException on size / version / parse / external-ref failure
     */
    public OpenAPI parse(String content) {
        if (content == null || content.isBlank()) {
            throw oasValidation(
                    "OpenAPI document is empty",
                    "content",
                    "content must not be blank");
        }

        byte[] utf8 = content.getBytes(StandardCharsets.UTF_8);
        long maxBytes = imexProperties.getMaxBytes();
        if (utf8.length > maxBytes) {
            throw new ImportValidationException(
                    "OpenAPI document exceeds max size of " + maxBytes + " bytes",
                    ImportValidationException.CODE_PAYLOAD_TOO_LARGE,
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "content",
                                    "payload size " + utf8.length + " exceeds maxBytes " + maxBytes)));
        }

        sniffVersion(content);

        ParseOptions options = new ParseOptions();
        options.setResolve(true);
        options.setResolveFully(true);
        options.setValidateExternalRefs(false);
        options.setLegacyYamlDeserialization(false);
        options.setSafelyResolveURL(true);
        options.setRemoteRefAllowList(List.of());

        SwaggerParseResult result = new OpenAPIParser().readContents(content, null, options);
        OpenAPI openAPI = result == null ? null : result.getOpenAPI();
        List<String> messages = result == null || result.getMessages() == null
                ? List.of()
                : result.getMessages();

        if (openAPI == null) {
            String detail = messages.isEmpty()
                    ? "Failed to parse OpenAPI document"
                    : String.join("; ", messages);
            throw oasValidation(detail, "content", EXPECTED_OPENAPI);
        }

        if (hasUnresolvedExternalRef(messages)) {
            throw oasValidation(
                    "Unresolved external $ref is not allowed; inline schemas or remove remote references",
                    "content",
                    "external $ref must not be fetched");
        }

        return openAPI;
    }

    /**
     * Sniff top-level keys before OpenAPIParser so Swagger 2.0 is never auto-upgraded (D-19).
     */
    private void sniffVersion(String content) {
        String trimmed = content.stripLeading();
        try {
            if (trimmed.startsWith("{")) {
                JsonNode root = objectMapper.readTree(content);
                sniffJsonNode(root);
            } else {
                Object loaded = new Yaml().load(content);
                sniffYamlRoot(loaded);
            }
        } catch (ImportValidationException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw oasValidation(
                    "Illegal OpenAPI document: " + ex.getMessage(),
                    "content",
                    "document must be valid OpenAPI 3.0/3.1 JSON or YAML");
        }
    }

    private void sniffJsonNode(JsonNode root) {
        if (root == null || !root.isObject()) {
            throw oasValidation(
                    "OpenAPI document root must be an object",
                    "content",
                    EXPECTED_OPENAPI);
        }
        if (root.has("swagger")) {
            rejectSwagger(root.get("swagger").asString(null));
        }
        JsonNode openapi = root.get("openapi");
        if (openapi == null || openapi.isNull() || !openapi.isValueNode()) {
            throw oasValidation(
                    "Missing openapi field; only OpenAPI 3.0.x / 3.1.x is supported",
                    "openapi",
                    EXPECTED_OPENAPI);
        }
        acceptOpenApiVersion(openapi.asString());
    }

    private void sniffYamlRoot(Object loaded) {
        if (!(loaded instanceof Map<?, ?> map)) {
            throw oasValidation(
                    "OpenAPI document root must be an object",
                    "content",
                    EXPECTED_OPENAPI);
        }
        if (map.containsKey("swagger")) {
            rejectSwagger(stringValue(map.get("swagger")));
        }
        if (!map.containsKey("openapi")) {
            throw oasValidation(
                    "Missing openapi field; only OpenAPI 3.0.x / 3.1.x is supported",
                    "openapi",
                    EXPECTED_OPENAPI);
        }
        acceptOpenApiVersion(stringValue(map.get("openapi")));
    }

    private static void rejectSwagger(String swaggerVersion) {
        throw oasValidation(
                "Swagger 2.0 is not supported; convert to OpenAPI 3.0/3.1 first",
                "openapi",
                EXPECTED_OPENAPI + " (got swagger: " + swaggerVersion + ")");
    }

    private static void acceptOpenApiVersion(String version) {
        if (version == null || version.isBlank()) {
            throw oasValidation(
                    "Missing openapi field; only OpenAPI 3.0.x / 3.1.x is supported",
                    "openapi",
                    EXPECTED_OPENAPI);
        }
        String v = version.strip();
        if (!(v.startsWith("3.0") || v.startsWith("3.1"))) {
            throw oasValidation(
                    "Unsupported OpenAPI version '" + v + "'; only 3.0.x / 3.1.x is supported",
                    "openapi",
                    EXPECTED_OPENAPI);
        }
    }

    private static boolean hasUnresolvedExternalRef(List<String> messages) {
        for (String message : messages) {
            if (message == null) {
                continue;
            }
            String lower = message.toLowerCase(Locale.ROOT);
            if (lower.contains("http://")
                    || lower.contains("https://")
                    || lower.contains("unable to read")
                    || lower.contains("unable to load")
                    || lower.contains("attribute $ref")
                    || (lower.contains("$ref")
                            && (lower.contains("could not")
                                    || lower.contains("cannot")
                                    || lower.contains("unable")
                                    || lower.contains("not found")
                                    || lower.contains("denied")
                                    || lower.contains("external")))) {
                return true;
            }
        }
        return false;
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static ImportValidationException oasValidation(
            String detail, String path, String message) {
        return new ImportValidationException(
                detail,
                ImportValidationException.CODE_OAS_VALIDATION,
                List.of(new ImportValidationException.ErrorEntry(path, message)));
    }
}
