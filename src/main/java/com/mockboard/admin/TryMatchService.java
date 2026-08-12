package com.mockboard.admin;

import com.mockboard.admin.dto.NearMissCandidate;
import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.MatchContext;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.NearMissDiagnostics;
import com.mockboard.engine.routing.EndpointIndexer;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.logging.AttributionBuilder;
import com.mockboard.logging.AttributionPayload;
import com.mockboard.logging.LogOutcome;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Match-only try-match orchestration (D-02, TRY-01/02/03/05).
 *
 * <p>Builds {@link MatchRequest}, scopes a {@link RoutingTable}, calls {@code matchContext}, and
 * returns {@link AttributionPayload}. Never enters mock dispatch, delay scheduling, template/script
 * render, or request-log persistence.
 */
@Service
public class TryMatchService {

    private final RouteRegistry routeRegistry;
    private final ObjectMapper objectMapper;
    private final int maxBytes;
    private final int maxParts;
    private final int maxPartBytes;
    private final int nearMissLimit;

    public TryMatchService(
            RouteRegistry routeRegistry,
            ObjectMapper objectMapper,
            @Value("${mock.matching.request-body-max-bytes:1048576}") int maxBytes,
            @Value("${mock.matching.multipart-max-parts:32}") int maxParts,
            @Value("${mock.matching.multipart-max-part-bytes:65536}") int maxPartBytes,
            @Value("${mock.try-match.near-miss-limit:5}") int nearMissLimit) {
        this.routeRegistry = routeRegistry;
        this.objectMapper = objectMapper;
        this.maxBytes = maxBytes;
        this.maxParts = maxParts;
        this.maxPartBytes = maxPartBytes;
        this.nearMissLimit = nearMissLimit;
    }

    public TryMatchResponse evaluate(TryMatchRequest request) {
        if (request == null || request.sample() == null) {
            throw new IllegalArgumentException("试匹配样本缺少 method 或 path");
        }
        TryMatchRequest.Sample sample = request.sample();
        String method = sample.method();
        String path = sample.path();
        if (method == null || method.isBlank() || path == null || path.isBlank()) {
            throw new IllegalArgumentException("试匹配样本缺少 method 或 path");
        }

        // String-body hard cap only when not on multipart parts / multipart-CT path (D-07 soft-miss).
        if (!usesMultipartSnapshotPath(sample)) {
            String body = sample.body();
            if (body != null) {
                int bodyBytes = body.getBytes(StandardCharsets.UTF_8).length;
                if (bodyBytes > maxBytes) {
                    throw new IllegalArgumentException(
                            "试匹配请求体超过大小限制（最大 " + maxBytes + " 字节）");
                }
            }
        }

        String scope = normalizeScope(request.scope());
        String normalizedPath = PathNormalizer.normalizeDecode(path);
        MatchRequest matchRequest = buildMatchRequest(method, normalizedPath, sample);
        ScopedTable scoped = resolveTable(scope, request);

        Optional<MatchContext> hit = scoped.table().matchContext(matchRequest);
        if (hit.isEmpty()) {
            AttributionPayload attribution =
                    AttributionBuilder.buildStatic(LogOutcome.NO_MATCH, method, normalizedPath);
            List<NearMissCandidate> nearMisses =
                    diagnoseNearMisses(scoped, matchRequest, null, null);
            return new TryMatchResponse(
                    false,
                    scoped.scopeUsed(),
                    scoped.endpointId(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    attribution,
                    List.of(),
                    nearMisses);
        }

        MatchContext context = hit.get();
        IndexedBranch branch = context.branch();
        AttributionPayload attribution = AttributionBuilder.build(context, matchRequest);
        String branchName = resolveBranchName(scoped.draftConfig(), branch.branchId());
        UUID responseEndpointId =
                "live".equals(scoped.scopeUsed())
                        ? context.endpoint().endpointId()
                        : scoped.endpointId();
        List<NearMissCandidate> nearMisses =
                diagnoseNearMisses(scoped, matchRequest, branch.branchId(), context.endpoint());

        return new TryMatchResponse(
                true,
                scoped.scopeUsed(),
                responseEndpointId,
                branch.branchId(),
                branch.listIndex(),
                branchName,
                branch.isDefault(),
                branch.statusCode(),
                attribution,
                List.of(),
                nearMisses);
    }

    /**
     * Panel-only near-miss ranking (D-01/D-02/D-04). One of two admin call sites for
     * {@link NearMissDiagnostics} — Phase 25 {@link RequestLogNearMissService} is the second
     * (diagnose-from-log). Never imported into mock dispatch / {@code BranchSelector}.
     *
     * <p>Live Stage-1 miss → empty endpoint list. Live hit → Stage-1 selected endpoint only.
     * Draft/endpoint → scoped table endpoints (diagnose even on path miss).
     */
    private List<NearMissCandidate> diagnoseNearMisses(
            ScopedTable scoped,
            MatchRequest matchRequest,
            String winnerBranchId,
            IndexedEndpoint stage1Endpoint) {
        List<IndexedEndpoint> endpoints = nearMissEndpoints(scoped, winnerBranchId, stage1Endpoint);
        return NearMissDiagnostics.analyze(
                endpoints,
                matchRequest,
                winnerBranchId,
                objectMapper,
                nearMissLimit,
                scoped.draftConfig());
    }

    private static List<IndexedEndpoint> nearMissEndpoints(
            ScopedTable scoped, String winnerBranchId, IndexedEndpoint stage1Endpoint) {
        boolean live = "live".equals(scoped.scopeUsed());
        if (live && winnerBranchId == null) {
            // Stage-1 miss on live: no selected endpoint → empty (RESEARCH Q1)
            return List.of();
        }
        if (live) {
            return stage1Endpoint != null ? List.of(stage1Endpoint) : List.of();
        }
        return scoped.table().endpoints();
    }

    private static String normalizeScope(String scope) {
        if (scope == null || scope.isBlank()) {
            throw new IllegalArgumentException("试匹配 scope 无效，须为 draft、endpoint 或 live");
        }
        String normalized = scope.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "draft", "endpoint", "live" -> normalized;
            default -> throw new IllegalArgumentException(
                    "试匹配 scope 无效，须为 draft、endpoint 或 live");
        };
    }

    private ScopedTable resolveTable(String scope, TryMatchRequest request) {
        return switch (scope) {
            case "draft" -> draftTable(request);
            case "endpoint" -> endpointTable(request);
            case "live" -> liveTable();
            default -> throw new IllegalArgumentException(
                    "试匹配 scope 无效，须为 draft、endpoint 或 live");
        };
    }

    private ScopedTable draftTable(TryMatchRequest request) {
        TryMatchRequest.Draft draft = request.draft();
        if (draft == null
                || draft.method() == null
                || draft.method().isBlank()
                || draft.path() == null
                || draft.path().isBlank()) {
            throw new IllegalArgumentException("试匹配草稿缺少 method 或 path");
        }
        UUID id = request.endpointId() != null ? request.endpointId() : UUID.randomUUID();
        int priority = draft.priority() != null ? draft.priority() : 5;
        Optional<IndexedEndpoint> indexed =
                EndpointIndexer.index(id, 0L, draft.method(), draft.path(), priority, draft.config());
        if (indexed.isEmpty()) {
            throw new IllegalArgumentException("试匹配草稿没有可启用的响应分支");
        }
        RoutingTable table =
                new RoutingTable(
                        List.of(indexed.get()), new FallbackConfig(null, null, null), objectMapper);
        return new ScopedTable("draft", table, request.endpointId(), draft.config());
    }

    private ScopedTable endpointTable(TryMatchRequest request) {
        UUID endpointId = request.endpointId();
        if (endpointId == null) {
            throw new IllegalArgumentException("试匹配 endpoint 范围缺少 endpointId");
        }
        RoutingTable current = routeRegistry.current();
        List<IndexedEndpoint> filtered =
                current.endpoints().stream()
                        .filter(ep -> endpointId.equals(ep.endpointId()))
                        .toList();
        if (filtered.isEmpty()) {
            throw new IllegalArgumentException("试匹配未找到已索引的接口：" + endpointId);
        }
        RoutingTable table =
                new RoutingTable(filtered, current.fallback(), objectMapper);
        return new ScopedTable("endpoint", table, endpointId, null);
    }

    private ScopedTable liveTable() {
        return new ScopedTable("live", routeRegistry.current(), null, null);
    }

    private MatchRequest buildMatchRequest(
            String method, String normalizedPath, TryMatchRequest.Sample sample) {
        Map<String, List<String>> query =
                sample.query() != null ? Map.copyOf(sample.query()) : Map.of();
        Map<String, String> headers = lowercaseHeaders(sample.headers());
        BodySnapshot bodySnapshot = toBodySnapshot(sample, headers);
        return new MatchRequest(method, normalizedPath, query, headers, bodySnapshot);
    }

    private static Map<String, String> lowercaseHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return Map.of();
        }
        Map<String, String> lower = new HashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            // Map.copyOf rejects null values — skip incomplete sample header rows
            if (entry.getKey() != null && entry.getValue() != null) {
                lower.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        return Map.copyOf(lower);
    }

    /**
     * Parts-aware snapshot builder (D-06/D-07). Never MIME-parses {@code sample.body()}.
     * Non-empty named parts → 6-arg multipart snapshot; multipart CT with empty parts → empty
     * views; else legacy string 3-arg path.
     */
    private BodySnapshot toBodySnapshot(
            TryMatchRequest.Sample sample, Map<String, String> headers) {
        String contentType = headers.get("content-type");
        List<TryMatchRequest.SamplePart> namedParts = namedParts(sample.parts());

        if (!namedParts.isEmpty()) {
            // Ignore string body for matching — structured parts only (D-06).
            return partsToSnapshot(namedParts, contentType);
        }

        if (isMultipartContentType(contentType)) {
            return new BodySnapshot(null, null, contentType, List.of(), false, null);
        }

        String body = sample.body();
        if (body == null) {
            return null;
        }
        byte[] raw = body.getBytes(StandardCharsets.UTF_8);
        return new BodySnapshot(raw, body, contentType);
    }

    private BodySnapshot partsToSnapshot(
            List<TryMatchRequest.SamplePart> parts, String contentType) {
        if (parts.size() > maxParts) {
            List<BodySnapshot.MultipartPartView> kept = new ArrayList<>(maxParts);
            for (int i = 0; i < maxParts; i++) {
                kept.add(toPartView(parts.get(i)));
            }
            return new BodySnapshot(
                    null,
                    null,
                    contentType,
                    List.copyOf(kept),
                    true,
                    RequestBodyReader.OVERFLOW_PART_COUNT);
        }

        List<BodySnapshot.MultipartPartView> views = new ArrayList<>(parts.size());
        long totalTextBytes = 0;
        for (TryMatchRequest.SamplePart part : parts) {
            String text = part.textValue();
            int textBytes =
                    text != null ? text.getBytes(StandardCharsets.UTF_8).length : 0;
            if (textBytes > maxPartBytes) {
                return new BodySnapshot(
                        null,
                        null,
                        contentType,
                        List.copyOf(views),
                        true,
                        RequestBodyReader.OVERFLOW_PART_BYTES);
            }
            totalTextBytes += textBytes;
            if (totalTextBytes > maxBytes) {
                return new BodySnapshot(
                        null,
                        null,
                        contentType,
                        List.copyOf(views),
                        true,
                        RequestBodyReader.OVERFLOW_TOTAL_BYTES);
            }
            views.add(toPartView(part));
        }
        return new BodySnapshot(null, null, contentType, List.copyOf(views), false, null);
    }

    private static BodySnapshot.MultipartPartView toPartView(TryMatchRequest.SamplePart part) {
        return new BodySnapshot.MultipartPartView(
                part.name(),
                part.file(),
                part.submittedFilename(),
                part.textValue(),
                false);
    }

    private static boolean usesMultipartSnapshotPath(TryMatchRequest.Sample sample) {
        if (sample == null) {
            return false;
        }
        if (!namedParts(sample.parts()).isEmpty()) {
            return true;
        }
        Map<String, String> headers = lowercaseHeaders(sample.headers());
        return isMultipartContentType(headers.get("content-type"));
    }

    private static List<TryMatchRequest.SamplePart> namedParts(
            List<TryMatchRequest.SamplePart> parts) {
        if (parts == null || parts.isEmpty()) {
            return List.of();
        }
        List<TryMatchRequest.SamplePart> named = new ArrayList<>();
        for (TryMatchRequest.SamplePart part : parts) {
            if (part != null && part.name() != null && !part.name().isBlank()) {
                named.add(part);
            }
        }
        return named;
    }

    private static boolean isMultipartContentType(String contentType) {
        return contentType != null
                && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/");
    }

    private static String resolveBranchName(MockConfig config, String branchId) {
        if (config == null || config.responses() == null || branchId == null) {
            return null;
        }
        // findFirst-then-map: Stream.map(name).findFirst() NPEs when name is null (Optional.of)
        return config.responses().stream()
                .filter(b -> branchId.equals(b.id()))
                .findFirst()
                .map(MockConfig.ResponseBranch::name)
                .orElse(null);
    }

    private record ScopedTable(
            String scopeUsed, RoutingTable table, UUID endpointId, MockConfig draftConfig) {}
}
