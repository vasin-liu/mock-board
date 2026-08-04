package com.mockboard.admin.dto;

import com.mockboard.domain.RequestLog;
import com.mockboard.logging.AttributionPayload;
import com.mockboard.logging.SeedCompleteness;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Wire contract for a single call log row (LOG-01; Phase 20 D-11/D-14 snapshot). */
public record RequestLogResponse(
        UUID id,
        Instant timestamp,
        String method,
        String normalizedPath,
        int statusCode,
        String outcome,
        long durationMs,
        String clientIp,
        UUID endpointId,
        String branchId,
        Long endpointVersion,
        Integer requestBodySizeBytes,
        boolean requestBodyTruncated,
        String responseContentType,
        int responseBodySizeBytes,
        Integer delayMs,
        boolean delaySaturated,
        boolean dynamicRenderFailed,
        String renderFailureKind,
        String renderFailureMessage,
        String attributionSummary,
        AttributionPayload attribution,
        boolean requestSnapshotPresent,
        boolean requestSnapshotTruncated,
        String seedCompleteness,
        List<String> warnings,
        Map<String, List<String>> requestQuery,
        Map<String, String> requestHeaders,
        String requestBodyText) {

    private static final String WARN_METHOD_PATH_ONLY =
            "调用日志仅保存方法与路径，未包含 Query / Header / Body。\n完整分支规则请手动粘贴后运行试匹配。";
    private static final String WARN_QUERY_HEADERS =
            "已填充 Query / Header，但无完整 Body（可能因快照关闭、匹配缓冲超限或请求无体）。\n回放结果可能与线上不一致。";
    private static final String WARN_BODY_PARTIAL =
            "已填充请求快照，但 Body 已截断（「已截断」）。\n完整分支规则可能无法复现。";

    /** List row: flags + seedCompleteness only — omits query/headers/body text (D-14). */
    public static RequestLogResponse fromList(RequestLog entity) {
        return of(entity, null, null, null);
    }

    /** Detail row: full redacted snapshot fields when present (D-14). */
    public static RequestLogResponse fromDetail(RequestLog entity) {
        return of(entity, entity.getRequestQuery(), entity.getRequestHeaders(), entity.getRequestBodyText());
    }

    private static RequestLogResponse of(
            RequestLog entity,
            Map<String, List<String>> requestQuery,
            Map<String, String> requestHeaders,
            String requestBodyText) {
        SeedCompleteness completeness = deriveCompleteness(entity);
        return new RequestLogResponse(
                entity.getId(),
                entity.getTimestamp(),
                entity.getMethod(),
                entity.getNormalizedPath(),
                entity.getStatusCode(),
                entity.getOutcome().toApiValue(),
                entity.getDurationMs(),
                entity.getClientIp(),
                entity.getEndpointId(),
                entity.getBranchId(),
                entity.getEndpointVersion(),
                entity.getRequestBodySizeBytes(),
                entity.isRequestBodyTruncated(),
                entity.getResponseContentType(),
                entity.getResponseBodySizeBytes(),
                entity.getDelayMs(),
                entity.isDelaySaturated(),
                entity.isDynamicRenderFailed(),
                entity.getRenderFailureKind() != null ? entity.getRenderFailureKind().toApiValue() : null,
                entity.getRenderFailureMessage(),
                entity.getAttributionSummary(),
                entity.getAttribution(),
                entity.isRequestSnapshotPresent(),
                entity.isRequestSnapshotTruncated(),
                completeness.toApiValue(),
                warningsFor(completeness),
                requestQuery,
                requestHeaders,
                requestBodyText);
    }

    /**
     * Pattern 3 (D-11): absent→METHOD_PATH_ONLY; present no body→QUERY_HEADERS; truncated
     * body→BODY_PARTIAL; full body→BODY_FULL.
     */
    static SeedCompleteness deriveCompleteness(RequestLog entity) {
        if (!entity.isRequestSnapshotPresent()) {
            return SeedCompleteness.METHOD_PATH_ONLY;
        }
        if (!hasBodyText(entity)) {
            return SeedCompleteness.QUERY_HEADERS;
        }
        if (entity.isRequestSnapshotTruncated()) {
            return SeedCompleteness.BODY_PARTIAL;
        }
        return SeedCompleteness.BODY_FULL;
    }

    private static boolean hasBodyText(RequestLog entity) {
        String body = entity.getRequestBodyText();
        return body != null && !body.isBlank();
    }

    private static List<String> warningsFor(SeedCompleteness completeness) {
        return switch (completeness) {
            case METHOD_PATH_ONLY -> List.of(WARN_METHOD_PATH_ONLY);
            case QUERY_HEADERS -> List.of(WARN_QUERY_HEADERS);
            case BODY_PARTIAL -> List.of(WARN_BODY_PARTIAL);
            case BODY_FULL -> List.of();
        };
    }
}
