package com.mockboard.engine.routing;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.HeaderMatcher;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.matching.PathType;
import com.mockboard.engine.matching.QueryMatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Shared compile path from endpoint identity + {@link MockConfig} to {@link IndexedEndpoint}
 * (D-03). Used by live {@link RouteRegistry#rebuild()} and (later) draft try-match.
 *
 * <p>Pure match-metadata compile only — does not render templates/scripts or accept raw HTTP bodies.
 */
public final class EndpointIndexer {

    private static final Logger log = LoggerFactory.getLogger(EndpointIndexer.class);

    private EndpointIndexer() {
    }

    /**
     * Compiles an endpoint shell and its response branches into an indexed form.
     *
     * @return empty when {@code responses[]} is empty or all branches are disabled
     * @throws IllegalArgumentException when the path pattern is invalid (or body regex is invalid)
     */
    public static Optional<IndexedEndpoint> index(
            UUID id, long version, String method, String path, int priority, MockConfig config) {
        MockConfig effective = config != null ? config : new MockConfig(null);
        List<MockConfig.ResponseBranch> responses =
                effective.responses() != null ? effective.responses() : List.of();
        if (responses.isEmpty()) {
            log.warn("Skipping endpoint {} — no responses[] branches configured", id);
            return Optional.empty();
        }

        boolean hasEnabledBranch = responses.stream().anyMatch(MockConfig.ResponseBranch::enabled);
        if (!hasEnabledBranch) {
            return Optional.empty();
        }

        String normalizedPath = PathNormalizer.normalize(path);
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
                id,
                version,
                method,
                normalizedPath,
                pathType,
                compiled,
                pathScore,
                priority,
                id.toString(),
                branches));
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
