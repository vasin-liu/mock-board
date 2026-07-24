package com.mockboard.admin.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mockboard.admin.ImexProperties;
import com.mockboard.admin.ImportValidationException;
import io.swagger.v3.oas.models.OpenAPI;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * Document gate: max-bytes (D-20), Swagger 2 / non-3.x reject (D-18/D-19), SSRF-safe readContents.
 */
class OpenApiDocumentGateTest {

    private ImexProperties imexProperties;
    private OpenApiDocumentGate gate;

    @BeforeEach
    void setUp() {
        imexProperties = new ImexProperties();
        imexProperties.setMaxBytes(10_485_760L);
        gate = new OpenApiDocumentGate(imexProperties);
    }

    @Test
    void rejectSwagger2() throws Exception {
        String content = classpath("openapi/swagger2-petstore.json");
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode())
                                    .isEqualTo(ImportValidationException.CODE_OAS_VALIDATION);
                            assertThat(ive.getMessage()).containsIgnoringCase("convert");
                            assertThat(ive.getMessage()).containsIgnoringCase("OpenAPI 3");
                        });
    }

    @Test
    void rejectNonOpenApi3() {
        String content = "{\"swagger\":\"1.2\",\"info\":{\"title\":\"x\",\"version\":\"1\"}}";
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex ->
                                assertThat(((ImportValidationException) ex).getCode())
                                        .isEqualTo(ImportValidationException.CODE_OAS_VALIDATION));
    }

    @Test
    void rejectMissingOpenapi() {
        String content = "{\"info\":{\"title\":\"no version\",\"version\":\"1\"},\"paths\":{}}";
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex ->
                                assertThat(((ImportValidationException) ex).getCode())
                                        .isEqualTo(ImportValidationException.CODE_OAS_VALIDATION));
    }

    @Test
    void rejectMalformed() {
        String content = "{ not valid json";
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex ->
                                assertThat(((ImportValidationException) ex).getCode())
                                        .isEqualTo(ImportValidationException.CODE_OAS_VALIDATION));
    }

    @Test
    void rejectPayloadTooLarge() {
        imexProperties.setMaxBytes(32L);
        String content = "x".repeat(64);
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex ->
                                assertThat(((ImportValidationException) ex).getCode())
                                        .isEqualTo(
                                                ImportValidationException.CODE_PAYLOAD_TOO_LARGE));
    }

    @Test
    void acceptOas30Json() throws Exception {
        String content = classpath("openapi/petstore-mini.json");
        OpenAPI openAPI = gate.parse(content);
        assertThat(openAPI).isNotNull();
        assertThat(openAPI.getOpenapi()).startsWith("3.0");
        assertThat(openAPI.getPaths()).isNotEmpty();
    }

    @Test
    void acceptOas30Yaml() throws Exception {
        String content = classpath("openapi/petstore-mini.yaml");
        OpenAPI openAPI = gate.parse(content);
        assertThat(openAPI).isNotNull();
        assertThat(openAPI.getOpenapi()).startsWith("3.0");
    }

    @Test
    void acceptOas31Json() {
        String content =
                """
                {
                  "openapi": "3.1.0",
                  "info": { "title": "Mini 3.1", "version": "1" },
                  "paths": {
                    "/ping": {
                      "get": {
                        "responses": { "200": { "description": "ok" } }
                      }
                    }
                  }
                }
                """;
        OpenAPI openAPI = gate.parse(content);
        assertThat(openAPI).isNotNull();
        assertThat(openAPI.getOpenapi()).startsWith("3.1");
    }

    /**
     * RESEARCH A1: readContents must not fetch remote URLs for external $ref — hard-fail without
     * WireMock / network dependency.
     */
    @Test
    void readContentsMustNotNetworkOnExternalRef() {
        String content =
                """
                {
                  "openapi": "3.0.3",
                  "info": { "title": "External ref", "version": "1" },
                  "paths": {
                    "/pets": {
                      "get": {
                        "responses": {
                          "200": {
                            "description": "ok",
                            "content": {
                              "application/json": {
                                "schema": {
                                  "$ref": "http://127.0.0.1:9/unreachable-pet-schema.json"
                                }
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }
                """;
        long started = System.nanoTime();
        assertThatThrownBy(() -> gate.parse(content))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex ->
                                assertThat(((ImportValidationException) ex).getCode())
                                        .isEqualTo(ImportValidationException.CODE_OAS_VALIDATION));
        long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
        // Fail-closed without opening a remote socket (no multi-second TCP timeout).
        assertThat(elapsedMs).isLessThan(5_000L);
    }

    private static String classpath(String path) throws Exception {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
