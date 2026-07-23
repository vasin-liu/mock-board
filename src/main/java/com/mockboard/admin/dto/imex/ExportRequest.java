package com.mockboard.admin.dto.imex;

import java.util.List;
import java.util.UUID;

/**
 * POST /api/import-export/export body. Null/empty {@code endpointIds} means all endpoints (D-02).
 * Service defaults: {@code includeSettings} true, {@code anonymize} false / preserve IDs (D-03).
 */
public record ExportRequest(List<UUID> endpointIds, Boolean includeSettings, Boolean anonymize) {
}
