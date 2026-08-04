package com.mockboard.logging;

import com.mockboard.domain.RenderFailureKind;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable enqueue DTO handed from dispatch threads to {@link RequestLogWriter} (D-18).
 */
public record CallLogEvent(
        Instant timestamp,
        String method,
        String normalizedPath,
        int statusCode,
        LogOutcome outcome,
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
        RenderFailureKind failureKind,
        String failureMessage,
        String attributionSummary,
        AttributionPayload attribution,
        /** Optional request snapshot; null when {@code mock.logs.snapshot-enabled} is false (D-06). */
        RequestSnapshotPayload snapshot) {}
