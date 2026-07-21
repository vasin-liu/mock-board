package com.mockboard.engine.routing;

import com.mockboard.admin.EndpointMigrationRunner;
import com.mockboard.domain.GlobalSettings;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatcher;
import com.mockboard.repository.GlobalSettingsRepository;
import com.mockboard.repository.MockEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.mockboard.engine.script.ScriptRenderService;
import com.mockboard.engine.template.TemplateRenderService;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    private final TemplateRenderService templateRenderService;
    private final ScriptRenderService scriptRenderService;
    private final AtomicReference<RoutingTable> routingRef =
            new AtomicReference<>(new RoutingTable(List.of(), new FallbackConfig(null, null, null), new ObjectMapper()));

    public RouteRegistry(
            MockEndpointRepository repository,
            GlobalSettingsRepository globalSettingsRepository,
            EndpointMigrationRunner migrationRunner,
            ObjectMapper objectMapper,
            TemplateRenderService templateRenderService,
            ScriptRenderService scriptRenderService) {
        this.repository = repository;
        this.globalSettingsRepository = globalSettingsRepository;
        this.migrationRunner = migrationRunner;
        this.objectMapper = objectMapper;
        this.templateRenderService = templateRenderService;
        this.scriptRenderService = scriptRenderService;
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
        List<IndexedEndpoint> endpoints = new ArrayList<>();
        for (MockEndpoint endpoint : repository.findByEnabledTrue()) {
            try {
                toIndexedEndpoint(endpoint).ifPresent(endpoints::add);
            } catch (IllegalArgumentException ex) {
                log.error("Skipping endpoint {} due to invalid path pattern: {}", endpoint.getId(), ex.getMessage());
            }
        }
        endpoints.sort(Comparator.comparingInt(IndexedEndpoint::pathSpecificityScore)
                .thenComparingInt(IndexedEndpoint::priority)
                .thenComparing(IndexedEndpoint::sortId));

        FallbackConfig fallback = globalSettingsRepository.findById(1L)
                .map(this::toFallback)
                .orElse(new FallbackConfig(null, null, null));

        routingRef.set(new RoutingTable(endpoints, fallback, objectMapper));
        List<UUID> endpointIds =
                endpoints.stream().map(IndexedEndpoint::endpointId).toList();
        templateRenderService.invalidateForEndpoints(endpointIds);
        scriptRenderService.invalidateForEndpoints(endpointIds);
    }

    private Optional<IndexedEndpoint> toIndexedEndpoint(MockEndpoint endpoint) {
        MockConfig config = endpoint.getConfig() != null ? endpoint.getConfig() : new MockConfig(null);
        List<MockConfig.ResponseBranch> responses =
                config.responses() != null ? config.responses() : List.of();
        if (responses.isEmpty()) {
            log.warn("Skipping endpoint {} — no responses[] branches configured", endpoint.getId());
            return Optional.empty();
        }

        boolean hasEnabledBranch = responses.stream().anyMatch(MockConfig.ResponseBranch::enabled);
        if (!hasEnabledBranch) {
            return Optional.empty();
        }

        String normalizedPath = PathNormalizer.normalize(endpoint.getPath());
        PathType pathType = PathPatternClassifier.classify(normalizedPath);
        PathPatternClassifier.validate(normalizedPath);
        Object compiled = PathPatternClassifier.compile(normalizedPath, pathType);
        int pathScore = PathPatternClassifier.specificityScore(normalizedPath, pathType);

        List<IndexedBranch> branches = new ArrayList<>();
        for (int i = 0; i < responses.size(); i++) {
            MockConfig.ResponseBranch rb = responses.get(i);
            branches.add(new IndexedBranch(
                    rb.id(),
                    i,
                    rb.enabled(),
                    rb.isDefault(),
                    rb.queryRules() == null
                            ? List.of()
                            : rb.queryRules().stream()
                                    .map(QueryMatcher.CompiledQueryRule::from)
                                    .toList(),
                    rb.headerRules() == null
                            ? List.of()
                            : rb.headerRules().stream()
                                    .map(HeaderMatcher.CompiledHeaderRule::from)
                                    .toList(),
                    rb.bodyRule(),
                    compileBodyRegex(rb.bodyRule()),
                    rb.statusCode() != null ? rb.statusCode() : 200,
                    rb.contentType(),
                    rb.headers() != null ? List.copyOf(rb.headers()) : List.of(),
                    MockConfig.BodyMode.normalize(rb.bodyMode()),
                    rb.body(),
                    rb.delayMs(),
                    rb.faultMode(),
                    rb.timeoutStyle(),
                    rb.malformedPreset()));
        }

        return Optional.of(new IndexedEndpoint(
                endpoint.getId(),
                endpoint.getVersion(),
                endpoint.getMethod(),
                normalizedPath,
                pathType,
                compiled,
                pathScore,
                endpoint.getPriority(),
                endpoint.getId().toString(),
                branches));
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
