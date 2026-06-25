package com.mockboard.engine.routing;

import com.mockboard.domain.GlobalSettings;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.IndexedRoute;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatcher;
import com.mockboard.admin.EndpointMigrationRunner;
import com.mockboard.repository.GlobalSettingsRepository;
import com.mockboard.repository.MockEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Owns the lock-free in-memory routing snapshot (Pattern 2, D-08).
 */
@Component
public class RouteRegistry {

    private static final Logger log = LoggerFactory.getLogger(RouteRegistry.class);

    private final MockEndpointRepository repository;
    private final GlobalSettingsRepository globalSettingsRepository;
    private final EndpointMigrationRunner migrationRunner;
    private final ObjectMapper objectMapper;
    private final AtomicReference<RoutingTable> routingRef =
            new AtomicReference<>(new RoutingTable(List.of(), new FallbackConfig(null, null, null), new ObjectMapper()));

    public RouteRegistry(
            MockEndpointRepository repository,
            GlobalSettingsRepository globalSettingsRepository,
            EndpointMigrationRunner migrationRunner,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.globalSettingsRepository = globalSettingsRepository;
        this.migrationRunner = migrationRunner;
        this.objectMapper = objectMapper;
    }

    public RoutingTable current() {
        return routingRef.get();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        migrationRunner.migrateLegacyRows();
        rebuild();
    }

    public void rebuild() {
        List<IndexedRoute> routes = new ArrayList<>();
        for (MockEndpoint endpoint : repository.findByEnabledTrue()) {
            try {
                routes.add(toIndexedRoute(endpoint));
            } catch (IllegalArgumentException ex) {
                log.error("Skipping endpoint {} due to invalid path pattern: {}", endpoint.getId(), ex.getMessage());
            }
        }
        routes.sort(Comparator.comparingInt(IndexedRoute::pathSpecificityScore)
                .thenComparingInt(IndexedRoute::priority)
                .thenComparing(IndexedRoute::sortId));

        FallbackConfig fallback = globalSettingsRepository.findById(1L)
                .map(this::toFallback)
                .orElse(new FallbackConfig(null, null, null));

        routingRef.set(new RoutingTable(routes, fallback, objectMapper));
    }

    private IndexedRoute toIndexedRoute(MockEndpoint endpoint) {
        String normalizedPath = PathNormalizer.normalize(endpoint.getPath());
        PathType pathType = PathPatternClassifier.classify(normalizedPath);
        PathPatternClassifier.validate(normalizedPath);
        Object compiled = PathPatternClassifier.compile(normalizedPath, pathType);
        int pathScore = PathPatternClassifier.specificityScore(normalizedPath, pathType);
        MockConfig config = endpoint.getConfig() != null ? endpoint.getConfig() : new MockConfig(null);

        return new IndexedRoute(
                endpoint.getId(),
                endpoint.getMethod(),
                normalizedPath,
                pathType,
                compiled,
                pathScore,
                endpoint.getPriority(),
                endpoint.getId().toString(),
                config.effectiveQueryRules() == null
                        ? List.of()
                        : config.effectiveQueryRules().stream()
                                .map(QueryMatcher.CompiledQueryRule::from)
                                .toList(),
                config.effectiveHeaderRules() == null
                        ? List.of()
                        : config.effectiveHeaderRules().stream()
                                .map(HeaderMatcher.CompiledHeaderRule::from)
                                .toList(),
                config.effectiveBodyRule(),
                compileBodyRegex(config.effectiveBodyRule()),
                config.effectiveBody(),
                config.effectiveContentType());
    }

    private FallbackConfig toFallback(GlobalSettings settings) {
        return new FallbackConfig(settings.getFallbackStatus(), settings.getFallbackBody(), settings.getFallbackContentType());
    }

    private static Pattern compileBodyRegex(MockConfig.BodyRule bodyRule) {
        if (bodyRule == null || bodyRule.type() != BodyMatchType.REGEX || bodyRule.value() == null) {
            return null;
        }
        try {
            return Pattern.compile(bodyRule.value());
        } catch (PatternSyntaxException ex) {
            throw new IllegalArgumentException("Invalid body regex: " + ex.getDescription());
        }
    }
}
