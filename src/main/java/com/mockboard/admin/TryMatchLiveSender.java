package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchLiveRequest;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * Confirmed live-send gates + (deferred) loopback orchestration (D-02, D-04, D-07, D-08).
 *
 * <p>This plan wires confirm / saved-only / timeout clamps only. Loopback RestClient to
 * {@code 127.0.0.1:{mock.port}} lands in 22-02 — {@link #send} throws after gates until then.
 */
@Service
public class TryMatchLiveSender {

    /** Server hard cap for per-call timeoutMs (D-08). */
    public static final int HARD_CAP_TIMEOUT_MS = 30_000;

    private final int mockPort;
    private final int defaultTimeoutMs;

    public TryMatchLiveSender(
            @Value("${mock.port:8081}") int mockPort,
            @Value("${mock.try-match.live-timeout-ms:5000}") int defaultTimeoutMs) {
        this.mockPort = mockPort;
        this.defaultTimeoutMs = defaultTimeoutMs > 0 ? Math.min(defaultTimeoutMs, HARD_CAP_TIMEOUT_MS) : 5000;
    }

    /**
     * Enforce confirm + sample validity + timeout clamp; loopback HTTP deferred to 22-02.
     *
     * @throws IllegalArgumentException when confirm is missing/false or sample is invalid (→ 400)
     * @throws IllegalStateException after gates until loopback is wired
     */
    public TryMatchLiveResponse send(TryMatchLiveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("真发需要 confirm=true 确认副作用");
        }
        if (!Boolean.TRUE.equals(request.confirm())) {
            throw new IllegalArgumentException("真发需要 confirm=true 确认副作用");
        }

        TryMatchRequest.Sample sample = request.sample();
        if (sample == null) {
            throw new IllegalArgumentException("真发样本缺少 method 或 path");
        }
        String method = sample.method();
        String path = sample.path();
        if (method == null || method.isBlank() || path == null || path.isBlank()) {
            throw new IllegalArgumentException("真发样本缺少 method 或 path");
        }

        // Resolve effective wait so callers/tests can assert clamp before loopback lands.
        effectiveTimeoutMs(request.timeoutMs());

        throw new IllegalStateException("真发 loopback 尚未接通（22-02）");
    }

    /**
     * Saved-registry-only gate (D-04): reject unsaved-panel payload keys and evaluate
     * {@code scope=draft} at the same rigor as {@code Boolean.TRUE.equals(confirm)}.
     *
     * <p>Typed {@link TryMatchLiveRequest} also uses {@code ignoreUnknown=false}; this method
     * covers explicit Map/JsonNode envelopes used by unit gates and any pre-bind checks.
     */
    public void validateSavedOnly(JsonNode body) {
        if (body == null || body.isNull() || !body.isObject()) {
            return;
        }
        if (body.has("draft") && !body.get("draft").isNull()) {
            throw new IllegalArgumentException("真发仅支持已保存配置，不能使用草稿");
        }
        if (body.has("scope")) {
            JsonNode scopeNode = body.get("scope");
            if (scopeNode != null && !scopeNode.isNull()) {
                String scope = scopeNode.asString();
                if (scope != null && "draft".equalsIgnoreCase(scope.trim())) {
                    throw new IllegalArgumentException("真发仅支持已保存配置，不能使用草稿");
                }
            }
        }
    }

    /**
     * Effective wait: absent/negative → configured default; values above 30000 clamped (D-08).
     */
    public int effectiveTimeoutMs(Integer timeoutMs) {
        if (timeoutMs == null || timeoutMs < 1) {
            return defaultTimeoutMs;
        }
        return Math.min(timeoutMs, HARD_CAP_TIMEOUT_MS);
    }

    /** Loopback mock port from config (D-07); exposed for 22-02 RestClient wiring. */
    public int mockPort() {
        return mockPort;
    }

    /** Configured default when request omits timeoutMs (D-08). */
    public int defaultTimeoutMs() {
        return defaultTimeoutMs;
    }
}
