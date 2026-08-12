package com.mockboard.admin.dto;

import java.util.List;

/**
 * Lazy diagnose-from-log response (LOGN-02/03): same {@link NearMissCandidate} shape as try-match
 * plus server-owned Chinese honesty {@code warnings}.
 *
 * <p>Never persisted on {@code request_log}; recomputed against the <strong>current</strong>
 * routing table (config may drift from the historical call).
 */
public record LogNearMissResponse(
        List<NearMissCandidate> nearMisses,
        List<String> warnings) {

    public LogNearMissResponse {
        nearMisses = nearMisses != null ? List.copyOf(nearMisses) : List.of();
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
    }
}
