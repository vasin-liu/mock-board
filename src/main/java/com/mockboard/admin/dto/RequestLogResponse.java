package com.mockboard.admin.dto;

import com.mockboard.domain.RequestLog;
import com.mockboard.logging.AttributionPayload;
import com.mockboard.logging.LogOutcome;

import java.time.Instant;
import java.util.UUID;

/** Wire contract for a single call log row (LOG-01). */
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
        boolean templateRenderFailed,
        String attributionSummary,
        AttributionPayload attribution) {

    public static RequestLogResponse from(RequestLog entity) {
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
                entity.isTemplateRenderFailed(),
                entity.getAttributionSummary(),
                entity.getAttribution());
    }
}
