package com.mockboard.admin.openapi;

import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

/**
 * Stub — RED phase for 12-03 Task 1. Full implementation lands in GREEN commit.
 */
public final class SchemaExampleGenerator {

    public SchemaExampleGenerator() {
        this(new ObjectMapper());
    }

    public SchemaExampleGenerator(ObjectMapper objectMapper) {
        // unused in stub
    }

    public String fromMediaType(MediaType mediaType, Map<String, Schema> schemas) {
        return "";
    }

    public String generate(Schema<?> schema, Map<String, Schema> schemas) {
        return "";
    }

    public String fromApiResponse(ApiResponse response, Map<String, Schema> schemas) {
        return "";
    }

    public MediaBody bodyFromApiResponse(ApiResponse response, Map<String, Schema> schemas) {
        return new MediaBody("application/json", "");
    }

    public record MediaBody(String contentType, String body) {}
}
