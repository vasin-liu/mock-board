package com.mockboard.admin.dto.imex;

import java.util.List;

/**
 * Preview result: conflict rows for merge UI, plus {@code localEndpointCount} for REPLACE impact
 * Alert (count-only per RESEARCH Q1 RESOLVED). Optional summary counts support UI badges.
 */
public record PreviewResponse(
        List<ConflictItem> conflicts,
        int localEndpointCount,
        int conflictCount,
        int wouldCreate,
        int wouldOverwrite,
        int wouldSkip) {

    public PreviewResponse(List<ConflictItem> conflicts, int localEndpointCount) {
        this(
                conflicts,
                localEndpointCount,
                conflicts == null ? 0 : conflicts.size(),
                0,
                0,
                0);
    }
}
