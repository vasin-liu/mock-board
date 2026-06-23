package com.mockboard.engine.routing;

import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * Owns the lock-free in-memory routing snapshot (Pattern 2, D-08).
 *
 * <p>Dispatch reads via {@link #current()}; admin writes trigger {@link #rebuild()} which streams
 * enabled endpoints from the JPA repository seam and atomically publishes a fresh immutable table.
 */
@Component
public class RouteRegistry {

    private final MockEndpointRepository repository;
    private final AtomicReference<RoutingTable> routingRef =
            new AtomicReference<>(new RoutingTable(Map.of()));

    public RouteRegistry(MockEndpointRepository repository) {
        this.repository = repository;
    }

    public RoutingTable current() {
        return routingRef.get();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        rebuild();
    }

    public void rebuild() {
        Map<String, Route> index = repository.findByEnabledTrue().stream()
                .collect(Collectors.toMap(
                        this::routeKey,
                        this::toRoute,
                        (left, right) -> left,
                        HashMap::new));
        routingRef.set(new RoutingTable(index));
    }

    private String routeKey(MockEndpoint endpoint) {
        return endpoint.getMethod() + " " + PathNormalizer.normalize(endpoint.getPath());
    }

    private Route toRoute(MockEndpoint endpoint) {
        var config = endpoint.getConfig();
        if (config == null) {
            return new Route(null, null);
        }
        return new Route(config.body(), config.contentType());
    }
}
