package com.mockboard.dispatch;

import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.MatchResult;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.engine.template.TemplateContext;
import com.mockboard.engine.template.TemplateRenderException;
import com.mockboard.engine.template.TemplateRenderService;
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
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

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
    private final DelayScheduler delayScheduler;
    private final ObjectMapper objectMapper;

    public MockDispatchFilter(
            int mockPort,
            RouteRegistry registry,
            RequestBodyReader bodyReader,
            TemplateRenderService templateRenderService,
            DelayScheduler delayScheduler,
            ObjectMapper objectMapper) {
        this.mockPort = mockPort;
        this.registry = registry;
        this.bodyReader = bodyReader;
        this.templateRenderService = templateRenderService;
        this.delayScheduler = delayScheduler;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (request.getLocalPort() != mockPort) {
            filterChain.doFilter(request, response);
            return;
        }

        String method = request.getMethod();
        String path = PathNormalizer.normalizeDecode(request.getRequestURI());
        RoutingTable table = registry.current();
        BodySnapshot bodySnapshot = bodyReader.read(request);
        MatchRequest matchRequest =
                new MatchRequest(method, path, queryParams(request), headers(request), bodySnapshot);

        Optional<MatchResult> hit = table.match(matchRequest);
        if (hit.isPresent()) {
            MatchResult result = hit.get();
            request.setAttribute(MATCHED_ENDPOINT_ID_ATTR, result.endpointId());
            request.setAttribute(MATCHED_BRANCH_ID_ATTR, result.branchId());
            if (result.delayMs() != null) {
                dispatchWithDelay(request, response, result, matchRequest);
                return;
            }
            writeMatchedResponse(response, result, matchRequest);
            return;
        }

        FallbackConfig fallback = table.fallback();
        if (fallback.configured()) {
            int status = fallback.status() != null ? fallback.status() : HttpServletResponse.SC_OK;
            writeResponse(response, status, fallback.body(), fallback.contentType(), List.of());
            return;
        }

        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/json");
        objectMapper.writeValue(
                response.getOutputStream(),
                Map.of("error", "no mock matched", "method", method, "path", path));
    }

    private void dispatchWithDelay(
            HttpServletRequest request,
            HttpServletResponse response,
            MatchResult result,
            MatchRequest matchRequest)
            throws IOException {
        AtomicReference<AsyncContext> asyncRef = new AtomicReference<>();

        DelayResult delayResult =
                delayScheduler.schedule(
                        result.delayMs(),
                        () -> {
                            AsyncContext async = asyncRef.get();
                            if (async == null) {
                                return;
                            }
                            HttpServletResponse asyncResponse = (HttpServletResponse) async.getResponse();
                            try {
                                if (asyncResponse.isCommitted()) {
                                    return;
                                }
                                String responseBody = resolveResponseBody(result, matchRequest);
                                writeResponse(
                                        asyncResponse,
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
                                try {
                                    asyncResponse.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                                    asyncResponse.setContentType("application/json");
                                    objectMapper.writeValue(
                                            asyncResponse.getOutputStream(),
                                            Map.of("error", "template render failed", "message", ex.getMessage()));
                                } catch (IOException io) {
                                    log.error("Failed to write template error response", io);
                                }
                            } catch (IOException ex) {
                                log.error(
                                        "Failed to write delayed response for endpoint {} branch {}",
                                        result.endpointId(),
                                        result.branchId(),
                                        ex);
                            } finally {
                                async.complete();
                            }
                        });

        if (delayResult instanceof DelayResult.Rejected) {
            writeDelayPoolSaturated(response);
            return;
        }

        DelayHandle handle = ((DelayResult.Accepted) delayResult).handle();
        AsyncContext async = request.startAsync(request, response);
        async.setTimeout(0);
        asyncRef.set(async);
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

    private void writeMatchedResponse(
            HttpServletResponse response, MatchResult result, MatchRequest matchRequest) throws IOException {
        try {
            String responseBody = resolveResponseBody(result, matchRequest);
            writeResponse(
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
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json");
            objectMapper.writeValue(
                    response.getOutputStream(),
                    Map.of("error", "template render failed", "message", ex.getMessage()));
        }
    }

    private void writeDelayPoolSaturated(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json");
        objectMapper.writeValue(
                response.getOutputStream(),
                Map.of(
                        "error",
                        "delay pool saturated",
                        "message",
                        "Too many concurrent delayed responses; retry later"));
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

    private void writeResponse(
            HttpServletResponse response,
            int status,
            String body,
            String contentType,
            List<MockConfig.ResponseHeader> headers)
            throws IOException {
        response.setStatus(status);
        response.setContentType(contentType != null ? contentType : "application/json");
        if (headers != null) {
            for (MockConfig.ResponseHeader header : headers) {
                response.addHeader(header.name(), header.value());
            }
        }
        byte[] bytes = body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
        response.getOutputStream().write(bytes);
    }
}
