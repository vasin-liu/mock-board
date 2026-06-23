package com.mockboard.dispatch;

import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.Route;
import com.mockboard.engine.routing.RouteRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Port-scoped catch-all dispatcher for the mock plane (Pattern 1, D-08/D-10).
 *
 * <p>On {@code mock.port} the filter terminates the chain: matched routes return 200 with body and
 * Content-Type; misses return the fixed D-03 JSON. Admin traffic on {@code server.port} passes
 * through untouched.
 */
public class MockDispatchFilter extends OncePerRequestFilter {

    private final int mockPort;
    private final RouteRegistry registry;
    private final ObjectMapper objectMapper;

    public MockDispatchFilter(int mockPort, RouteRegistry registry, ObjectMapper objectMapper) {
        this.mockPort = mockPort;
        this.registry = registry;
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
        String path = PathNormalizer.normalize(request.getRequestURI());
        Route route = registry.current().match(method, path);

        if (route != null) {
            response.setStatus(HttpServletResponse.SC_OK);
            String contentType = route.contentType() != null ? route.contentType() : "application/json";
            response.setContentType(contentType);
            byte[] body = route.body() != null ? route.body().getBytes(StandardCharsets.UTF_8) : new byte[0];
            response.getOutputStream().write(body);
            return;
        }

        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/json");
        objectMapper.writeValue(
                response.getOutputStream(),
                Map.of("error", "no mock matched", "method", method, "path", path));
    }
}
