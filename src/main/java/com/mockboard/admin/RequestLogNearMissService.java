package com.mockboard.admin;

import com.mockboard.admin.dto.LogNearMissResponse;
import com.mockboard.admin.dto.NearMissCandidate;
import com.mockboard.dispatch.RequestBodyReader.BodySnapshot;
import com.mockboard.domain.RequestLog;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.MatchRequest;
import com.mockboard.engine.matching.NearMissDiagnostics;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.repository.RequestLogRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Admin diagnose-from-log near-miss (LOGN-02/03): reconstruct {@link MatchRequest} from the stored
 * request snapshot, then call {@link NearMissDiagnostics#analyze} against the
 * <strong>current</strong> routing table for the log's endpoint.
 *
 * <p><strong>Never</strong> calls {@code BranchSelector} for a new winner — historical
 * {@code log.branchId} is used only to exclude the attributed winner from runner-ups.
 * <strong>Never</strong> persists near-miss (no {@code repository.save}; no new columns).
 *
 * <p>Config-drift caveat: ranked runner-ups reflect <em>current</em> endpoint rules; the log row's
 * historical hit branch is unchanged.
 */
@Service
public class RequestLogNearMissService {

    /** UI-SPEC fallback — snapshot absent / METHOD_PATH_ONLY. */
    static final String WARN_SNAPSHOT_ABSENT =
            "该调用未保存完整请求快照（快照默认关闭或缺失）。\n接近命中仅基于方法/路径等可用维度，不能视为完整 Body 诊断。";

    /** UI-SPEC fallback — snapshot truncated / BODY_PARTIAL. */
    static final String WARN_SNAPSHOT_TRUNCATED =
            "请求快照 Body 已截断。\n接近命中勿视为完整 Body 诊断；可用维度仍会尽力展示。";

    /** UI-SPEC fallback — multipart opaque / overflow / file parts. */
    static final String WARN_MULTIPART_OPAQUE =
            "multipart 快照仅为摘要（或含文件部件/溢出）。\nBody 字段诊断可能不完整，请勿当作完整断言结果。";

    /** Null endpointId — cannot scope current routing table. */
    static final String WARN_ENDPOINT_MISSING =
            "该调用缺少接口归属（endpointId 为空）。接近命中无法按当前接口配置计算。";

    private final RequestLogRepository repository;
    private final RouteRegistry routeRegistry;
    private final ObjectMapper objectMapper;
    private final SnapshotBodyReconstructor reconstructor;
    private final int nearMissLimit;

    public RequestLogNearMissService(
            RequestLogRepository repository,
            RouteRegistry routeRegistry,
            ObjectMapper objectMapper,
            @Value("${mock.try-match.near-miss-limit:5}") int nearMissLimit) {
        this.repository = repository;
        this.routeRegistry = routeRegistry;
        this.objectMapper = objectMapper;
        this.reconstructor = new SnapshotBodyReconstructor(objectMapper);
        this.nearMissLimit = nearMissLimit;
    }

    /**
     * Recompute near-miss for a call-log row. Read-only — does not save the entity.
     *
     * @throws EntityNotFoundException when the log id is missing
     */
    public LogNearMissResponse diagnose(UUID id) {
        RequestLog log = repository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Request log not found: " + id));

        Map<String, List<String>> query = Map.of();
        Map<String, String> headers = Map.of();
        if (log.isRequestSnapshotPresent()) {
            query = log.getRequestQuery() != null ? Map.copyOf(log.getRequestQuery()) : Map.of();
            headers = lowercaseHeaders(log.getRequestHeaders());
        }

        SnapshotBodyReconstructor.Result bodyResult =
                reconstructor.reconstruct(log.getRequestBodyText(), headers);
        BodySnapshot body = bodyResult.body();

        List<String> warnings = buildWarnings(log, bodyResult.multipartOpaque());

        UUID endpointId = log.getEndpointId();
        if (endpointId == null) {
            if (!warnings.contains(WARN_ENDPOINT_MISSING)) {
                List<String> withEndpoint = new ArrayList<>(warnings);
                withEndpoint.add(WARN_ENDPOINT_MISSING);
                warnings = List.copyOf(withEndpoint);
            }
            return new LogNearMissResponse(List.of(), warnings);
        }

        MatchRequest matchRequest =
                new MatchRequest(log.getMethod(), log.getNormalizedPath(), query, headers, body);

        List<IndexedEndpoint> endpoints = endpointTable(endpointId);
        String winnerBranchId = log.getBranchId();
        List<NearMissCandidate> nearMisses = NearMissDiagnostics.analyze(
                endpoints,
                matchRequest,
                winnerBranchId,
                objectMapper,
                nearMissLimit,
                null);

        return new LogNearMissResponse(nearMisses, warnings);
    }

    private List<IndexedEndpoint> endpointTable(UUID endpointId) {
        RoutingTable current = routeRegistry.current();
        if (current == null || current.endpoints() == null) {
            return List.of();
        }
        return current.endpoints().stream()
                .filter(ep -> endpointId.equals(ep.endpointId()))
                .toList();
    }

    private static List<String> buildWarnings(RequestLog log, boolean multipartOpaque) {
        List<String> warnings = new ArrayList<>(3);
        if (!log.isRequestSnapshotPresent()) {
            warnings.add(WARN_SNAPSHOT_ABSENT);
        }
        if (log.isRequestSnapshotTruncated()) {
            warnings.add(WARN_SNAPSHOT_TRUNCATED);
        }
        if (multipartOpaque) {
            warnings.add(WARN_MULTIPART_OPAQUE);
        }
        return List.copyOf(warnings);
    }

    private static Map<String, String> lowercaseHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return Map.of();
        }
        Map<String, String> lower = new HashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                lower.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        return Map.copyOf(lower);
    }
}
