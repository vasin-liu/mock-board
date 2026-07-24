package com.mockboard.admin.openapi;

import com.mockboard.admin.dto.openapi.OpenApiWarningItem;
import io.swagger.v3.oas.models.OpenAPI;
import java.util.List;

/**
 * Stub — RED phase for 12-03 Task 2. Full implementation lands in GREEN commit.
 */
public final class OpenApiUnsupportedScanner {

    public List<OpenApiWarningItem> scan(OpenAPI openAPI) {
        return List.of();
    }
}
