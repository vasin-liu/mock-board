package com.mockboard.dispatch;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.MatchResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;

/**
 * Applies extended fault modes after DelayScheduler wait (D-03, FAULT-04/05/06).
 * Skips normal status/body/headers write and template/script rendering.
 */
public class ExtendedFaultExecutor {

    private final ObjectMapper objectMapper;

    public ExtendedFaultExecutor(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    /**
     * @return write metadata for call-log finalize (status 0 = no HTTP response for close/RST)
     */
    public FaultApplyResult apply(
            HttpServletRequest request, HttpServletResponse response, MatchResult result)
            throws IOException {
        Objects.requireNonNull(result.faultMode(), "faultMode");
        return switch (result.faultMode()) {
            case TIMEOUT -> applyTimeout(request, response, result);
            case CONNECTION_RESET -> applyConnectionReset(request);
            case MALFORMED -> applyMalformed(request, response, result);
        };
    }

    private FaultApplyResult applyTimeout(
            HttpServletRequest request, HttpServletResponse response, MatchResult result)
            throws IOException {
        MockConfig.TimeoutStyle style = result.timeoutStyle();
        if (style == null) {
            throw new IllegalStateException("timeoutStyle required for faultMode=timeout");
        }
        return switch (style) {
            case GATEWAY -> writeGatewayTimeout(response);
            case CLOSE -> {
                TomcatConnectionFaults.closeEstablishedConnection(request);
                yield new FaultApplyResult(0, null, 0);
            }
        };
    }

    private FaultApplyResult writeGatewayTimeout(HttpServletResponse response) throws IOException {
        response.setStatus(504);
        response.setContentType("application/json");
        byte[] bytes = objectMapper.writeValueAsBytes(Map.of("error", "gateway timeout"));
        response.getOutputStream().write(bytes);
        return new FaultApplyResult(504, "application/json", bytes.length);
    }

    private FaultApplyResult applyConnectionReset(HttpServletRequest request) throws IOException {
        TomcatConnectionFaults.resetConnection(request);
        return new FaultApplyResult(0, null, 0);
    }

    private FaultApplyResult applyMalformed(
            HttpServletRequest request, HttpServletResponse response, MatchResult result)
            throws IOException {
        MockConfig.MalformedPreset preset = result.malformedPreset();
        if (preset == null) {
            throw new IllegalStateException("malformedPreset required for faultMode=malformed");
        }
        MalformedResponseFactory.MalformedPayload payload =
                MalformedResponseFactory.apply(preset, result.body());
        response.setStatus(payload.status());
        response.setContentType(payload.contentType());
        // Use setHeader — not setContentLength — so Tomcat does not block waiting for
        // (declared - written) remaining bytes (truncated / wrong_content_length).
        response.setHeader("Content-Length", Integer.toString(payload.contentLength()));
        byte[] body = payload.bodyBytes();
        response.getOutputStream().write(body);
        response.getOutputStream().flush();
        if (payload.closeAfterWrite()) {
            TomcatConnectionFaults.closeEstablishedConnection(request);
        }
        return new FaultApplyResult(payload.status(), payload.contentType(), body.length);
    }

    /** Package-visible result for MockDispatchFilter finalizeLog wrapping. */
    public record FaultApplyResult(int statusCode, String contentType, int responseBodySizeBytes) {}
}
