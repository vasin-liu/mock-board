package com.mockboard.dispatch;

import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.logging.RequestSnapshotPayload;

import java.util.List;
import java.util.Map;

/**
 * Pure capture/redact/truncate helper for request snapshots (D-02, D-06, D-09, D-10).
 *
 * <p>RED stub — returns intentionally wrong payload so unit tests fail until GREEN.
 */
public final class RequestSnapshotCapture {

    private RequestSnapshotCapture() {}

    /**
     * Build a present snapshot from buffered {@link MatchRequest} data.
     *
     * @param matchRequest already-buffered match context (never re-reads servlet stream)
     * @param maxBytes UTF-8 byte ceiling for body text (D-02)
     * @param extraRedactHeaderNames optional extra header names to redact (union with fixed denylist)
     */
    public static RequestSnapshotPayload capture(
            MatchRequest matchRequest, int maxBytes, List<String> extraRedactHeaderNames) {
        // Intentionally incorrect for TDD RED — do not redact/truncate.
        return new RequestSnapshotPayload(Map.of(), Map.of(), "", false, false);
    }
}
