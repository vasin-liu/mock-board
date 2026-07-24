package com.mockboard.admin.openapi;

import com.mockboard.domain.MockConfig;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;

/**
 * Stub — RED phase for 12-03 Task 2. Full implementation lands in GREEN commit.
 */
public final class OpenApiOperationMapper {

    public static final String UNGROUPED = "未分组";

    public OpenApiOperationMapper(SchemaExampleGenerator generator) {
        // unused in stub
    }

    public static List<String> groupingTags(Operation operation) {
        return List.of();
    }

    public List<DraftEndpoint> mapAll(OpenAPI openAPI) {
        return List.of();
    }

    public DraftEndpoint mapOperation(
            String method, String path, Operation operation, Map<String, Schema> schemas) {
        return new DraftEndpoint(method, path, null, List.of(), new MockConfig(null, List.of(), null, null, null, null, null));
    }

    public record DraftEndpoint(
            String method, String path, String operationId, List<String> tags, MockConfig config) {}
}
