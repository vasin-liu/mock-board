package com.mockboard.admin.openapi;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockConfig.BodyMode;
import com.mockboard.domain.MockConfig.ResponseBranch;
import com.mockboard.engine.routing.PathNormalizer;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Maps OpenAPI HTTP operations to draft {@link MockConfig}s (D-09..D-12).
 *
 * <p>Ignores {@code servers} (D-07). Keeps {@code {param}} path syntax. Forces
 * {@link BodyMode#STATIC}. Does not generate query/header/body match rules or faults.
 */
public final class OpenApiOperationMapper {

    public static final String UNGROUPED = "未分组";

    private final SchemaExampleGenerator exampleGenerator;

    public OpenApiOperationMapper(SchemaExampleGenerator exampleGenerator) {
        this.exampleGenerator = Objects.requireNonNull(exampleGenerator, "exampleGenerator");
    }

    /** Tag list for preview grouping; empty/missing → singleton {@link #UNGROUPED} (D-06). */
    public static List<String> groupingTags(Operation operation) {
        if (operation == null || operation.getTags() == null || operation.getTags().isEmpty()) {
            return List.of(UNGROUPED);
        }
        return List.copyOf(operation.getTags());
    }

    public List<DraftEndpoint> mapAll(OpenAPI openAPI) {
        if (openAPI == null || openAPI.getPaths() == null || openAPI.getPaths().isEmpty()) {
            return List.of();
        }
        Map<String, Schema> schemas = schemasOf(openAPI.getComponents());
        List<DraftEndpoint> drafts = new ArrayList<>();
        openAPI.getPaths()
                .forEach(
                        (rawPath, pathItem) -> {
                            if (pathItem == null) {
                                return;
                            }
                            String path = PathNormalizer.normalize(rawPath);
                            for (Map.Entry<PathItem.HttpMethod, Operation> e :
                                    pathItem.readOperationsMap().entrySet()) {
                                if (e.getValue() == null) {
                                    continue;
                                }
                                drafts.add(
                                        mapOperation(
                                                e.getKey().name(),
                                                path,
                                                e.getValue(),
                                                schemas));
                            }
                        });
        return List.copyOf(drafts);
    }

    public DraftEndpoint mapOperation(
            String method, String path, Operation operation, Map<String, Schema> schemas) {
        String normalizedMethod = method == null ? "" : method.toUpperCase(Locale.ROOT);
        String normalizedPath = PathNormalizer.normalize(path);
        Map<String, Schema> components = schemas != null ? schemas : Map.of();
        List<ResponseBranch> branches = buildBranches(operation, components);
        MockConfig config =
                new MockConfig(
                        operation != null ? operation.getSummary() : null,
                        branches,
                        null,
                        null,
                        null,
                        null,
                        null);
        return new DraftEndpoint(
                normalizedMethod,
                normalizedPath,
                operation != null ? operation.getOperationId() : null,
                groupingTags(operation),
                config);
    }

    private List<ResponseBranch> buildBranches(Operation operation, Map<String, Schema> schemas) {
        ApiResponses responses = operation != null ? operation.getResponses() : null;
        if (responses == null || responses.isEmpty()) {
            return List.of(fallbackEmptyBranch());
        }

        List<ResponseBranch> branches = new ArrayList<>();
        for (Map.Entry<String, ApiResponse> entry : responses.entrySet()) {
            String key = entry.getKey();
            ApiResponse apiResponse = entry.getValue();
            int status = statusFromKey(key);
            SchemaExampleGenerator.MediaBody media =
                    exampleGenerator.bodyFromApiResponse(apiResponse, schemas);
            branches.add(
                    new ResponseBranch(
                            UUID.randomUUID().toString(),
                            key,
                            true,
                            operation != null ? operation.getSummary() : null,
                            false,
                            null,
                            null,
                            null,
                            status,
                            media.contentType(),
                            null,
                            BodyMode.STATIC,
                            media.body(),
                            null,
                            null,
                            null,
                            null));
        }
        return markDefaultPreferring200(branches);
    }

    private static ResponseBranch fallbackEmptyBranch() {
        return new ResponseBranch(
                UUID.randomUUID().toString(),
                null,
                true,
                null,
                true,
                null,
                null,
                null,
                200,
                "application/json",
                null,
                BodyMode.STATIC,
                "{}",
                null,
                null,
                null,
                null);
    }

    private static int statusFromKey(String key) {
        if (key == null || "default".equalsIgnoreCase(key)) {
            return 200;
        }
        try {
            return Integer.parseInt(key);
        } catch (NumberFormatException ex) {
            return 200;
        }
    }

    /**
     * D-09: prefer literal status name {@code "200"}, else any statusCode 200, else first 2xx,
     * else first branch.
     */
    private static List<ResponseBranch> markDefaultPreferring200(List<ResponseBranch> branches) {
        if (branches.isEmpty()) {
            return branches;
        }
        int defaultIndex = indexOfLiteral200(branches);
        if (defaultIndex < 0) {
            defaultIndex = indexOfStatus(branches, 200);
        }
        if (defaultIndex < 0) {
            defaultIndex = indexOfFirst2xx(branches);
        }
        if (defaultIndex < 0) {
            defaultIndex = 0;
        }
        List<ResponseBranch> marked = new ArrayList<>(branches.size());
        for (int i = 0; i < branches.size(); i++) {
            ResponseBranch b = branches.get(i);
            marked.add(withDefault(b, i == defaultIndex));
        }
        return List.copyOf(marked);
    }

    private static int indexOfLiteral200(List<ResponseBranch> branches) {
        for (int i = 0; i < branches.size(); i++) {
            ResponseBranch b = branches.get(i);
            if ("200".equals(b.name()) && Integer.valueOf(200).equals(b.statusCode())) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfStatus(List<ResponseBranch> branches, int status) {
        for (int i = 0; i < branches.size(); i++) {
            if (Integer.valueOf(status).equals(branches.get(i).statusCode())) {
                return i;
            }
        }
        return -1;
    }

    private static int indexOfFirst2xx(List<ResponseBranch> branches) {
        for (int i = 0; i < branches.size(); i++) {
            Integer sc = branches.get(i).statusCode();
            if (sc != null && sc >= 200 && sc < 300) {
                return i;
            }
        }
        return -1;
    }

    private static ResponseBranch withDefault(ResponseBranch b, boolean isDefault) {
        return new ResponseBranch(
                b.id(),
                b.name(),
                b.enabled(),
                b.description(),
                isDefault,
                b.queryRules(),
                b.headerRules(),
                b.bodyRule(),
                b.statusCode(),
                b.contentType(),
                b.headers(),
                b.bodyMode(),
                b.body(),
                b.delayMs(),
                b.faultMode(),
                b.timeoutStyle(),
                b.malformedPreset());
    }

    @SuppressWarnings("rawtypes")
    private static Map<String, Schema> schemasOf(Components components) {
        if (components == null || components.getSchemas() == null) {
            return Map.of();
        }
        return new LinkedHashMap<>(components.getSchemas());
    }

    public record DraftEndpoint(
            String method, String path, String operationId, List<String> tags, MockConfig config) {}
}
