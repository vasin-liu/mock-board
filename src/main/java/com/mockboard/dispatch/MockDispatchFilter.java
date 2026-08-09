package com.mockboard.dispatch;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.RenderFailureKind;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchResult;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.engine.script.ScriptCompileException;
import com.mockboard.engine.script.ScriptRenderException;
import com.mockboard.engine.script.ScriptRenderService;
import com.mockboard.engine.script.ScriptResult;
import com.mockboard.engine.script.ScriptResultMapper;
import com.mockboard.engine.template.TemplateContext;
import com.mockboard.engine.template.TemplateRenderException;
import com.mockboard.engine.template.TemplateRenderService;
import com.mockboard.logging.AttributionBuilder;
import com.mockboard.logging.AttributionPayload;
import com.mockboard.logging.CallLogEvent;
import com.mockboard.logging.LogOutcome;
import com.mockboard.logging.RequestLogWriter;
import com.mockboard.logging.RequestSnapshotPayload;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Port-scoped catch-all dispatcher for the mock plane (Pattern 1, D-08/D-10).
 *
 * <p>On {@code mock.port} the filter terminates the chain: matched routes return configured status,
 * body and Content-Type; misses fall through catchall → global settings → fixed D-03 404 JSON. Admin
 * traffic on {@code server.port} passes through untouched.
 */
public class MockDispatchFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(MockDispatchFilter.class);

    static final String MATCHED_ENDPOINT_ID_ATTR = "mockboard.matchedEndpointId";
    static final String MATCHED_BRANCH_ID_ATTR = "mockboard.matchedBranchId";

    private final int mockPort;
    private final RouteRegistry registry;
    private final RequestBodyReader bodyReader;
    private final TemplateRenderService templateRenderService;
    private final ScriptRenderService scriptRenderService;
    private final DelayScheduler delayScheduler;
    private final ExtendedFaultExecutor extendedFaultExecutor;
    private final RequestLogWriter requestLogWriter;
    private final ObjectMapper objectMapper;
    private final boolean snapshotEnabled;
    private final int snapshotBodyMaxBytes;
    private final List<String> snapshotRedactHeaders;

    public MockDispatchFilter(
            int mockPort,
            RouteRegistry registry,
            RequestBodyReader bodyReader,
            TemplateRenderService templateRenderService,
            ScriptRenderService scriptRenderService,
            DelayScheduler delayScheduler,
            ExtendedFaultExecutor extendedFaultExecutor,
            RequestLogWriter requestLogWriter,
            ObjectMapper objectMapper,
            boolean snapshotEnabled,
            int snapshotBodyMaxBytes,
            List<String> snapshotRedactHeaders) {
        this.mockPort = mockPort;
        this.registry = registry;
        this.bodyReader = bodyReader;
        this.templateRenderService = templateRenderService;
        this.scriptRenderService = scriptRenderService;
        this.delayScheduler = delayScheduler;
        this.extendedFaultExecutor = extendedFaultExecutor;
        this.requestLogWriter = requestLogWriter;
        this.objectMapper = objectMapper;
        this.snapshotEnabled = snapshotEnabled;
        this.snapshotBodyMaxBytes = snapshotBodyMaxBytes;
        this.snapshotRedactHeaders =
                snapshotRedactHeaders != null ? List.copyOf(snapshotRedactHeaders) : List.of();
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (request.getLocalPort() != mockPort) {
            filterChain.doFilter(request, response);
            return;
        }

        Instant start = Instant.now();
        String clientIp = resolveClientIp(request);
        String method = request.getMethod();
        String path = PathNormalizer.normalizeDecode(request.getRequestURI());
        RoutingTable table = registry.current();
        BodySnapshot bodySnapshot = bodyReader.read(request);
        MatchRequest matchRequest =
                new MatchRequest(method, path, queryParams(request), headers(request), bodySnapshot);
        RequestMetrics requestMetrics = requestMetrics(request, bodySnapshot);

        Optional<MatchContext> hit = table.matchContext(matchRequest);
        if (hit.isPresent()) {
            MatchContext context = hit.get();
            MatchResult result = MatchResult.from(context.endpoint(), context.branch(), context.urlParams());
            request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
            request.setAttribute(MATCHED_BRANCH_ID_ATTR, result.branchId());
            LogOutcome outcome =
                    AttributionBuilder.isCatchall(context.endpoint()) ? LogOutcome.CATCHALL : LogOutcome.MATCHED;
            boolean needsAsync = result.delayMs() != null || result.faultMode() != null;
            if (needsAsync) {
                dispatchWithDelay(
                        request,
                        response,
                        result,
                        matchRequest,
                        context,
                        outcome,
                        start,
                        clientIp,
                        method,
                        path,
                        requestMetrics);
                return;
            }
            ResponseWriteResult writeResult =
                    writeMatchedResponse(response, result, matchRequest, context, requestMetrics.bodyTruncated());
            finalizeLog(
                    start,
                    clientIp,
                    method,
                    path,
                    outcome,
                    context,
                    matchRequest,
                    writeResult,
                    result,
                    requestMetrics);
            return;
        }

        FallbackConfig fallback = table.fallback();
        if (fallback.configured()) {
            int status = fallback.status() != null ? fallback.status() : HttpServletResponse.SC_OK;
            ResponseWriteResult writeResult =
                    writeResponse(response, status, fallback.body(), fallback.contentType(), List.of());
            finalizeLog(
                    start,
                    clientIp,
                    method,
                    path,
                    LogOutcome.GLOBAL_FALLBACK,
                    null,
                    matchRequest,
                    writeResult,
                    null,
                    requestMetrics);
            return;
        }

        ResponseWriteResult writeResult = writeNoMatch(response, method, path);
        finalizeLog(
                start,
                clientIp,
                method,
                path,
                LogOutcome.NO_MATCH,
                null,
                matchRequest,
                writeResult,
                null,
                requestMetrics);
    }

    private void dispatchWithDelay(
            HttpServletRequest request,
            HttpServletResponse response,
            MatchResult result,
            MatchRequest matchRequest,
            MatchContext context,
            LogOutcome outcome,
            Instant start,
            String clientIp,
            String method,
            String path,
            RequestMetrics requestMetrics)
            throws IOException {
        long waitMs = result.delayMs() != null ? result.delayMs() : 0L;

        // startAsync before schedule so waitMs=0 cannot fire before AsyncContext exists (FAULT-07)
        AsyncContext async = request.startAsync(request, response);
        async.setTimeout(0);

        DelayResult delayResult =
                delayScheduler.schedule(
                        waitMs,
                        () -> {
                            HttpServletRequest asyncRequest = (HttpServletRequest) async.getRequest();
                            HttpServletResponse asyncResponse = (HttpServletResponse) async.getResponse();
                            ResponseWriteResult writeResult = null;
                            try {
                                if (asyncResponse.isCommitted()) {
                                    return;
                                }
                                if (result.faultMode() != null) {
                                    ExtendedFaultExecutor.FaultApplyResult fault =
                                            extendedFaultExecutor.apply(
                                                    asyncRequest, asyncResponse, result);
                                    writeResult =
                                            new ResponseWriteResult(
                                                    fault.statusCode(),
                                                    fault.contentType(),
                                                    fault.responseBodySizeBytes(),
                                                    false,
                                                    null,
                                                    null);
                                } else {
                                    writeResult =
                                            writeMatchedResponse(
                                                    asyncResponse,
                                                    result,
                                                    matchRequest,
                                                    context,
                                                    requestMetrics.bodyTruncated());
                                }
                            } catch (IOException ex) {
                                log.error(
                                        "Failed to write delayed response for endpoint {} branch {}",
                                        result.endpointId(),
                                        result.branchId(),
                                        ex);
                                writeResult =
                                        new ResponseWriteResult(
                                                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                                                "application/json",
                                                0,
                                                false,
                                                null,
                                                null);
                            } finally {
                                if (writeResult != null) {
                                    finalizeLog(
                                            start,
                                            clientIp,
                                            method,
                                            path,
                                            outcome,
                                            context,
                                            matchRequest,
                                            writeResult,
                                            result,
                                            requestMetrics);
                                }
                                try {
                                    async.complete();
                                } catch (IllegalStateException ignored) {
                                    // socket already aborted by close/RST — context may be recycled
                                }
                            }
                        });

        if (delayResult instanceof DelayResult.Rejected) {
            ResponseWriteResult writeResult = writeDelayPoolSaturated(response);
            finalizeLog(
                    start,
                    clientIp,
                    method,
                    path,
                    LogOutcome.DELAY_SATURATED,
                    null,
                    matchRequest,
                    writeResult,
                    result,
                    requestMetrics.withDelaySaturated(true));
            async.complete();
            return;
        }

        DelayHandle handle = ((DelayResult.Accepted) delayResult).handle();
        async.addListener(
                new AsyncListener() {
                    @Override
                    public void onComplete(AsyncEvent event) {
                        handle.cancel();
                    }

                    @Override
                    public void onTimeout(AsyncEvent event) {
                        handle.cancel();
                    }

                    @Override
                    public void onError(AsyncEvent event) {
                        handle.cancel();
                    }

                    @Override
                    public void onStartAsync(AsyncEvent event) {}
                });
    }

    private ResponseWriteResult writeMatchedResponse(
            HttpServletResponse response,
            MatchResult result,
            MatchRequest matchRequest,
            MatchContext matchContext,
            boolean bodyTruncated)
            throws IOException {
        try {
            if (result.bodyMode() == MockConfig.BodyMode.SCRIPT) {
                return writeScriptResponse(response, result, matchRequest, matchContext, bodyTruncated);
            }
            String responseBody = resolveResponseBody(result, matchRequest);
            return writeResponse(
                    response,
                    result.statusCode(),
                    responseBody,
                    result.contentType(),
                    result.headers());
        } catch (TemplateRenderException ex) {
            log.error(
                    "Template render failed for endpoint {} branch {}",
                    result.endpointId(),
                    result.branchId(),
                    ex);
            return writeDynamicRenderFailure(
                    response, "template render failed", ex.getMessage(), RenderFailureKind.TEMPLATE);
        } catch (ScriptRenderException ex) {
            log.error(
                    "Script execution failed for endpoint {} branch {}",
                    result.endpointId(),
                    result.branchId(),
                    ex);
            return writeDynamicRenderFailure(
                    response, "script execution failed", ex.getMessage(), RenderFailureKind.SCRIPT);
        } catch (ScriptCompileException ex) {
            log.error(
                    "Script compile/scan failed for endpoint {} branch {}",
                    result.endpointId(),
                    result.branchId(),
                    ex);
            return writeDynamicRenderFailure(
                    response, "script execution failed", ex.getMessage(), RenderFailureKind.SCRIPT);
        }
    }

    private ResponseWriteResult writeScriptResponse(
            HttpServletResponse response,
            MatchResult result,
            MatchRequest matchRequest,
            MatchContext matchContext,
            boolean bodyTruncated)
            throws IOException {
        ScriptResult scriptResult =
                scriptRenderService.execute(
                        result.endpointId(),
                        result.endpointVersion(),
                        result.branchId(),
                        result.body(),
                        matchRequest,
                        matchContext,
                        bodyTruncated,
                        new ScriptResultMapper.BranchDefaults(result.contentType(), result.statusCode()));

        int status =
                scriptResult.status().isPresent()
                        ? scriptResult.status().getAsInt()
                        : result.statusCode();
        String contentType =
                scriptResult.contentType() != null ? scriptResult.contentType() : result.contentType();
        List<MockConfig.ResponseHeader> mergedHeaders =
                mergeHeaders(result.headers(), scriptResult.headers());
        String body = new String(scriptResult.bodyBytes(), StandardCharsets.UTF_8);
        return writeResponse(response, status, body, contentType, mergedHeaders);
    }

    private ResponseWriteResult writeDynamicRenderFailure(
            HttpServletResponse response, String errorKey, String message, RenderFailureKind kind)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        response.setContentType("application/json");
        objectMapper.writeValue(response.getOutputStream(), Map.of("error", errorKey, "message", message));
        return new ResponseWriteResult(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "application/json", 0, true, kind, message);
    }

    private ResponseWriteResult writeDelayPoolSaturated(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json");
        byte[] bytes =
                objectMapper
                        .writeValueAsBytes(
                                Map.of(
                                        "error",
                                        "delay pool saturated",
                                        "message",
                                        "Too many concurrent delayed responses; retry later"))
                        ;
        response.getOutputStream().write(bytes);
        return new ResponseWriteResult(
                HttpServletResponse.SC_SERVICE_UNAVAILABLE, "application/json", bytes.length, false, null, null);
    }

    private ResponseWriteResult writeNoMatch(HttpServletResponse response, String method, String path)
            throws IOException {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/json");
        byte[] bytes =
                objectMapper.writeValueAsBytes(
                        Map.of("error", "no mock matched", "method", method, "path", path));
        response.getOutputStream().write(bytes);
        return new ResponseWriteResult(HttpServletResponse.SC_NOT_FOUND, "application/json", bytes.length, false, null, null);
    }

    void finalizeLog(
            Instant start,
            String clientIp,
            String method,
            String normalizedPath,
            LogOutcome outcome,
            MatchContext context,
            MatchRequest matchRequest,
            ResponseWriteResult writeResult,
            MatchResult matchResult,
            RequestMetrics requestMetrics) {
        AttributionPayload attribution =
                context != null
                        ? AttributionBuilder.build(context, matchRequest)
                        : AttributionBuilder.buildStatic(outcome, method, normalizedPath);
        // 扩展故障: prefix MATCHED/CATCHALL summaries (status 0/200/504 from FaultApplyResult)
        String summary =
                matchResult != null
                                && matchResult.faultMode() != null
                                && (outcome == LogOutcome.MATCHED || outcome == LogOutcome.CATCHALL)
                        ? AttributionBuilder.summarizeWithExtendedFault(
                                attribution,
                                matchResult.faultMode(),
                                matchResult.timeoutStyle(),
                                matchResult.malformedPreset())
                        : AttributionBuilder.summarize(attribution);
        Integer delayMs = matchResult != null ? matchResult.delayMs() : null;
        RequestSnapshotPayload snapshot = null;
        if (snapshotEnabled && matchRequest != null) {
            snapshot =
                    RequestSnapshotCapture.capture(
                            matchRequest, snapshotBodyMaxBytes, snapshotRedactHeaders);
        }
        CallLogEvent event =
                new CallLogEvent(
                        start,
                        method,
                        normalizedPath,
                        writeResult.statusCode(),
                        outcome,
                        Duration.between(start, Instant.now()).toMillis(),
                        clientIp,
                        matchResult != null ? matchResult.endpointId() : null,
                        matchResult != null ? matchResult.branchId() : null,
                        matchResult != null ? matchResult.endpointVersion() : null,
                        requestMetrics.bodySizeBytes(),
                        requestMetrics.bodyTruncated(),
                        writeResult.contentType(),
                        writeResult.responseBodySizeBytes(),
                        delayMs,
                        requestMetrics.delaySaturated(),
                        writeResult.dynamicRenderFailed(),
                        writeResult.renderFailureKind(),
                        writeResult.renderFailureMessage(),
                        summary,
                        attribution,
                        snapshot);
        requestLogWriter.enqueue(event);
    }

    static String resolveClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static List<MockConfig.ResponseHeader> mergeHeaders(
            List<MockConfig.ResponseHeader> branchHeaders, Map<String, String> scriptHeaders) {
        Map<String, String> merged = new LinkedHashMap<>();
        if (branchHeaders != null) {
            for (MockConfig.ResponseHeader header : branchHeaders) {
                merged.put(header.name(), header.value());
            }
        }
        if (scriptHeaders != null) {
            scriptHeaders.forEach(merged::put);
        }
        return merged.entrySet().stream()
                .map(entry -> new MockConfig.ResponseHeader(entry.getKey(), entry.getValue()))
                .toList();
    }

    private String resolveResponseBody(MatchResult result, MatchRequest matchRequest) {
        if (result.bodyMode() != MockConfig.BodyMode.TEMPLATE) {
            return result.body();
        }
        try {
            TemplateContext context = TemplateContext.of(matchRequest, result.urlParams());
            return templateRenderService.render(
                    result.endpointId(),
                    result.endpointVersion(),
                    result.branchId(),
                    result.body(),
                    context);
        } catch (TemplateRenderException ex) {
            log.error("Template render failed for endpoint {} branch {}", result.endpointId(), result.branchId(), ex);
            throw ex;
        }
    }

    private static Map<String, List<String>> queryParams(HttpServletRequest request) {
        Map<String, List<String>> params = new HashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String[] values = entry.getValue();
            if (values == null || values.length == 0) {
                params.put(entry.getKey(), List.of());
            } else {
                params.put(entry.getKey(), List.of(values));
            }
        }
        return params;
    }

    private static Map<String, String> headers(HttpServletRequest request) {
        Map<String, String> headers = new HashMap<>();
        Enumeration<String> names = request.getHeaderNames();
        if (names != null) {
            while (names.hasMoreElements()) {
                String name = names.nextElement();
                headers.put(name.toLowerCase(Locale.ROOT), request.getHeader(name));
            }
        }
        return headers;
    }

    private static RequestMetrics requestMetrics(HttpServletRequest request, BodySnapshot bodySnapshot) {
        // Multipart BodySnapshot leaves rawBytes null (Parts path; D-01/D-11) — never NPE metrics.
        int bodySize =
                bodySnapshot != null && bodySnapshot.rawBytes() != null
                        ? bodySnapshot.rawBytes().length
                        : 0;
        boolean truncated =
                (bodySnapshot == null && request.getContentLengthLong() > 0)
                        || (bodySnapshot != null && bodySnapshot.multipartOverflow());
        return new RequestMetrics(bodySize, truncated, false);
    }

    private ResponseWriteResult writeResponse(
            HttpServletResponse response,
            int status,
            String body,
            String contentType,
            List<MockConfig.ResponseHeader> headers)
            throws IOException {
        response.setStatus(status);
        String resolvedContentType = contentType != null ? contentType : "application/json";
        response.setContentType(resolvedContentType);
        if (headers != null) {
            for (MockConfig.ResponseHeader header : headers) {
                response.addHeader(header.name(), header.value());
            }
        }
        byte[] bytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
        response.getOutputStream().write(bytes);
        return new ResponseWriteResult(status, resolvedContentType, bytes.length, false, null, null);
    }

    private record ResponseWriteResult(
            int statusCode,
            String contentType,
            int responseBodySizeBytes,
            boolean dynamicRenderFailed,
            RenderFailureKind renderFailureKind,
            String renderFailureMessage) {}

    private record RequestMetrics(int bodySizeBytes, boolean bodyTruncated, boolean delaySaturated) {

        RequestMetrics withDelaySaturated(boolean saturated) {
            return new RequestMetrics(bodySizeBytes, bodyTruncated, saturated);
        }
    }
}
