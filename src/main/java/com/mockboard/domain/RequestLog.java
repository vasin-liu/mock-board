package com.mockboard.domain;

import com.mockboard.logging.AttributionPayload;
import com.mockboard.logging.LogOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persisted mock-plane call log row (Phase 7 D-01–D-06, D-15; Phase 20 D-04/D-05/D-08).
 *
 * <p>Request query, headers, and body are never stored unless the opt-in snapshot path is enabled
 * ({@code mock.logs.snapshot-enabled}). When that path is on, sensitive headers are redacted at
 * write time (Authorization, Proxy-Authorization, Cookie, Set-Cookie) before persist. Response
 * bodies and response headers remain unstored. Residual body PII/secrets may still appear in the
 * snapshot body when capture is enabled — prefer default-off on shared deployments (D-10).
 */
@Entity
@Table(name = "request_log")
public class RequestLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private Instant timestamp;

    @Column(nullable = false, length = 16)
    private String method;

    @Column(name = "normalized_path", nullable = false, length = 1024)
    private String normalizedPath;

    @Column(name = "status_code", nullable = false)
    private int statusCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private LogOutcome outcome;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "endpoint_id")
    private UUID endpointId;

    @Column(name = "branch_id", length = 64)
    private String branchId;

    @Column(name = "endpoint_version")
    private Long endpointVersion;

    @Column(name = "request_body_size_bytes")
    private Integer requestBodySizeBytes;

    @Column(name = "request_body_truncated", nullable = false)
    private boolean requestBodyTruncated;

    @Column(name = "response_content_type", length = 128)
    private String responseContentType;

    @Column(name = "response_body_size_bytes", nullable = false)
    private int responseBodySizeBytes;

    @Column(name = "delay_ms")
    private Integer delayMs;

    @Column(name = "delay_saturated", nullable = false)
    private boolean delaySaturated;

    @Column(name = "dynamic_render_failed", nullable = false)
    private boolean dynamicRenderFailed;

    @Convert(converter = RenderFailureKindConverter.class)
    @Column(name = "render_failure_kind", length = 16)
    private RenderFailureKind renderFailureKind;

    @Column(name = "render_failure_message", length = 1024)
    private String renderFailureMessage;

    @Column(name = "attribution_summary", length = 256)
    private String attributionSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attribution", columnDefinition = "jsonb")
    private AttributionPayload attribution;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "request_query_json", columnDefinition = "jsonb")
    private Map<String, List<String>> requestQuery;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "request_headers_json", columnDefinition = "jsonb")
    private Map<String, String> requestHeaders;

    @JdbcTypeCode(SqlTypes.CLOB)
    @Column(name = "request_body_text", columnDefinition = "clob")
    private String requestBodyText;

    @Column(name = "request_snapshot_present", nullable = false)
    private boolean requestSnapshotPresent;

    @Column(name = "request_snapshot_truncated", nullable = false)
    private boolean requestSnapshotTruncated;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getNormalizedPath() {
        return normalizedPath;
    }

    public void setNormalizedPath(String normalizedPath) {
        this.normalizedPath = normalizedPath;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }

    public LogOutcome getOutcome() {
        return outcome;
    }

    public void setOutcome(LogOutcome outcome) {
        this.outcome = outcome;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public UUID getEndpointId() {
        return endpointId;
    }

    public void setEndpointId(UUID endpointId) {
        this.endpointId = endpointId;
    }

    public String getBranchId() {
        return branchId;
    }

    public void setBranchId(String branchId) {
        this.branchId = branchId;
    }

    public Long getEndpointVersion() {
        return endpointVersion;
    }

    public void setEndpointVersion(Long endpointVersion) {
        this.endpointVersion = endpointVersion;
    }

    public Integer getRequestBodySizeBytes() {
        return requestBodySizeBytes;
    }

    public void setRequestBodySizeBytes(Integer requestBodySizeBytes) {
        this.requestBodySizeBytes = requestBodySizeBytes;
    }

    public boolean isRequestBodyTruncated() {
        return requestBodyTruncated;
    }

    public void setRequestBodyTruncated(boolean requestBodyTruncated) {
        this.requestBodyTruncated = requestBodyTruncated;
    }

    public String getResponseContentType() {
        return responseContentType;
    }

    public void setResponseContentType(String responseContentType) {
        this.responseContentType = responseContentType;
    }

    public int getResponseBodySizeBytes() {
        return responseBodySizeBytes;
    }

    public void setResponseBodySizeBytes(int responseBodySizeBytes) {
        this.responseBodySizeBytes = responseBodySizeBytes;
    }

    public Integer getDelayMs() {
        return delayMs;
    }

    public void setDelayMs(Integer delayMs) {
        this.delayMs = delayMs;
    }

    public boolean isDelaySaturated() {
        return delaySaturated;
    }

    public void setDelaySaturated(boolean delaySaturated) {
        this.delaySaturated = delaySaturated;
    }

    public boolean isDynamicRenderFailed() {
        return dynamicRenderFailed;
    }

    public void setDynamicRenderFailed(boolean dynamicRenderFailed) {
        this.dynamicRenderFailed = dynamicRenderFailed;
    }

    public RenderFailureKind getRenderFailureKind() {
        return renderFailureKind;
    }

    public void setRenderFailureKind(RenderFailureKind renderFailureKind) {
        this.renderFailureKind = renderFailureKind;
    }

    public String getRenderFailureMessage() {
        return renderFailureMessage;
    }

    public void setRenderFailureMessage(String renderFailureMessage) {
        this.renderFailureMessage = renderFailureMessage;
    }

    public String getAttributionSummary() {
        return attributionSummary;
    }

    public void setAttributionSummary(String attributionSummary) {
        this.attributionSummary = attributionSummary;
    }

    public AttributionPayload getAttribution() {
        return attribution;
    }

    public void setAttribution(AttributionPayload attribution) {
        this.attribution = attribution;
    }

    public Map<String, List<String>> getRequestQuery() {
        return requestQuery;
    }

    public void setRequestQuery(Map<String, List<String>> requestQuery) {
        this.requestQuery = requestQuery;
    }

    public Map<String, String> getRequestHeaders() {
        return requestHeaders;
    }

    public void setRequestHeaders(Map<String, String> requestHeaders) {
        this.requestHeaders = requestHeaders;
    }

    public String getRequestBodyText() {
        return requestBodyText;
    }

    public void setRequestBodyText(String requestBodyText) {
        this.requestBodyText = requestBodyText;
    }

    public boolean isRequestSnapshotPresent() {
        return requestSnapshotPresent;
    }

    public void setRequestSnapshotPresent(boolean requestSnapshotPresent) {
        this.requestSnapshotPresent = requestSnapshotPresent;
    }

    public boolean isRequestSnapshotTruncated() {
        return requestSnapshotTruncated;
    }

    public void setRequestSnapshotTruncated(boolean requestSnapshotTruncated) {
        this.requestSnapshotTruncated = requestSnapshotTruncated;
    }
}
