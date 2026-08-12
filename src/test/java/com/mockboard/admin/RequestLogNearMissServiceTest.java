package com.mockboard.admin;

import com.mockboard.admin.dto.FailedAssertDetail;
import com.mockboard.admin.dto.LogNearMissResponse;
import com.mockboard.admin.dto.NearMissCandidate;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.RequestLog;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.BranchSelector;
import com.mockboard.engine.matching.FallbackConfig;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.engine.matching.QueryMatchType;
import com.mockboard.engine.routing.EndpointIndexer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.engine.routing.RoutingTable;
import com.mockboard.logging.LogOutcome;
import com.mockboard.repository.RequestLogRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * Diagnose-from-log near-miss proofs (LOGN-02/03): recompute, honesty triad, no persist,
 * no {@link BranchSelector} winner path.
 *
 * <p>Service is constructed without a BranchSelector bean — zero import / dependency by design.
 */
@ExtendWith(MockitoExtension.class)
class RequestLogNearMissServiceTest {

    private static final int NEAR_MISS_LIMIT_K = 5;
    private static final String MULTIPART_CT = "multipart/form-data; boundary=----test";

    @Mock
    private RequestLogRepository repository;

    @Mock
    private RouteRegistry routeRegistry;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private RequestLogNearMissService service;

    @BeforeEach
    void setUp() {
        service = new RequestLogNearMissService(
                repository, routeRegistry, objectMapper, NEAR_MISS_LIMIT_K);
    }

    @Test
    void serviceHasNoBranchSelectorDependency() {
        // D-06 / Pitfall 4: diagnose never selects winners — construct without BranchSelector.
        for (var ctor : RequestLogNearMissService.class.getDeclaredConstructors()) {
            for (Class<?> param : ctor.getParameterTypes()) {
                assertThat(param.getName())
                        .as("no BranchSelector in ctor")
                        .doesNotContain("BranchSelector");
            }
        }
        assertThat(RequestLogNearMissService.class.getDeclaredFields())
                .noneMatch(f -> f.getType().equals(BranchSelector.class));
        // Source-level: package imports must not pull BranchSelector (compile-time gate via field/ctor).
        assertThat(RequestLogNearMissService.class.getName())
                .doesNotContain("BranchSelector");
    }

    @Test
    void diagnose_returnsNearMissesCappedAtK() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

        MockConfig.ResponseBranch winner =
                queryBranch("winner", "命中", false, List.of());
        List<MockConfig.ResponseBranch> branches = new ArrayList<>();
        branches.add(winner);
        for (int i = 0; i < 6; i++) {
            branches.add(queryBranch(
                    "runner-" + i,
                    "接近" + i,
                    false,
                    List.of(new MockConfig.QueryRule("status", QueryMatchType.EXACT, "vip-" + i))));
        }
        branches.add(branch("default", "默认", true, true, 200));
        MockConfig config = new MockConfig("hit-nm", branches, null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "GET", "/api/near-hit", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        RequestLog log = baseLog(logId, endpointId, "winner");
        log.setMethod("GET");
        log.setNormalizedPath("/api/near-hit");
        log.setRequestSnapshotPresent(true);
        log.setRequestQuery(Map.of("status", List.of("ok")));
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.nearMisses()).isNotEmpty();
        assertThat(response.nearMisses()).hasSizeLessThanOrEqualTo(NEAR_MISS_LIMIT_K);
        assertThat(response.nearMisses())
                .extracting(NearMissCandidate::branchId)
                .doesNotContain("winner")
                .doesNotContain("default");
        verify(repository, never()).save(any());
        verify(repository, never()).saveAndFlush(any());
        verify(repository).findById(logId);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void diagnose_neverPersists() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("only-def", List.of(def), null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "GET", "/api/x", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        RequestLog log = baseLog(logId, endpointId, null);
        log.setRequestSnapshotPresent(false);
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        service.diagnose(logId);

        verify(repository, never()).save(any());
        verify(repository, never()).saveAndFlush(any());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void diagnose_absentSnapshot_emitsHonestyWarning() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("abs", List.of(def), null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "GET", "/api/x", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        RequestLog log = baseLog(logId, endpointId, null);
        log.setRequestSnapshotPresent(false);
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.warnings()).isNotEmpty();
        String joined = String.join("\n", response.warnings());
        assertThat(joined).contains("快照");
        assertThat(joined).containsIgnoringCase("Body");
        assertThat(joined).contains("诊断");
        verify(repository, never()).save(any());
    }

    @Test
    void diagnose_truncatedSnapshot_emitsTruncatedWarning() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("trunc", List.of(def), null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "POST", "/api/x", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        RequestLog log = baseLog(logId, endpointId, null);
        log.setMethod("POST");
        log.setNormalizedPath("/api/x");
        log.setRequestSnapshotPresent(true);
        log.setRequestSnapshotTruncated(true);
        log.setRequestBodyText("{\"partial\":true");
        log.setRequestHeaders(Map.of("content-type", "application/json"));
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.warnings()).anySatisfy(w -> assertThat(w).contains("截断"));
        verify(repository, never()).save(any());
    }

    @Test
    void diagnose_multipartOpaque_emitsMultipartWarning() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        MockConfig.ResponseBranch def = branch("ok", "成功", true, true, 200);
        MockConfig config = new MockConfig("mp", List.of(def), null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "POST", "/upload", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        String summary =
                """
                {"kind":"multipart","overflow":true,"parts":[{"name":"file","file":true,"filename":"a.pdf"}]}
                """;
        RequestLog log = baseLog(logId, endpointId, null);
        log.setMethod("POST");
        log.setNormalizedPath("/upload");
        log.setRequestSnapshotPresent(true);
        log.setRequestHeaders(Map.of("content-type", MULTIPART_CT));
        log.setRequestBodyText(summary);
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.warnings()).anySatisfy(w -> assertThat(w).contains("multipart"));
        verify(repository, never()).save(any());
    }

    @Test
    void diagnose_multipartSummary_failedBodyDoesNotQuoteKindOrOverflowAsContainsText() {
        UUID endpointId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID logId = UUID.fromString("22222222-2222-2222-2222-222222222222");

        MockConfig.BodyRule rule = multipartRule(
                field("token", MultipartFieldOp.EQUALS, "abc"),
                field("file", MultipartFieldOp.PRESENT, null));
        MockConfig.ResponseBranch mp = bodyBranch("mp", "表单", false, rule);
        MockConfig.ResponseBranch def = branch("default", "默认", true, true, 200);
        MockConfig config = new MockConfig("mp-miss", List.of(mp, def), null, null, null, null, null);
        IndexedEndpoint indexed =
                EndpointIndexer.index(endpointId, 1L, "POST", "/upload", 5, config).orElseThrow();
        when(routeRegistry.current())
                .thenReturn(new RoutingTable(List.of(indexed), new FallbackConfig(null, null, null), objectMapper));

        // Text part mismatches EQUALS; file PRESENT — parts path, not string CONTAINS on summary JSON.
        String summary =
                """
                {"kind":"multipart","overflow":false,"parts":[{"name":"token","file":false,"text":"xyz"},{"name":"file","file":true,"filename":"a.pdf"}]}
                """;
        RequestLog log = baseLog(logId, endpointId, "default");
        log.setMethod("POST");
        log.setNormalizedPath("/upload");
        log.setRequestSnapshotPresent(true);
        log.setRequestHeaders(Map.of("content-type", MULTIPART_CT));
        log.setRequestBodyText(summary);
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.nearMisses()).isNotEmpty();
        NearMissCandidate candidate = response.nearMisses().getFirst();
        assertThat(candidate.branchId()).isEqualTo("mp");
        assertThat(candidate.failedBody()).isNotEmpty();
        assertThat(candidate.failedBody().getFirst().type()).isEqualTo("MULTIPART_FIELDS");
        for (FailedAssertDetail detail : candidate.failedBody()) {
            String summaryText = detail.summary() != null ? detail.summary() : "";
            String actual = detail.actual() != null ? detail.actual() : "";
            String expected = detail.expected() != null ? detail.expected() : "";
            String blob = summaryText + actual + expected;
            assertThat(blob)
                    .as("failedBody must not treat summary JSON keys as CONTAINS body text")
                    .doesNotContain("\"kind\"")
                    .doesNotContain("\"overflow\"");
        }
        assertThat(response.warnings()).anySatisfy(w -> assertThat(w).contains("multipart"));
        verify(repository, never()).save(any());
    }

    @Test
    void diagnose_nullEndpointId_emptyNearMissesPlusWarning() {
        UUID logId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        RequestLog log = baseLog(logId, null, null);
        log.setRequestSnapshotPresent(false);
        when(repository.findById(logId)).thenReturn(Optional.of(log));

        LogNearMissResponse response = service.diagnose(logId);

        assertThat(response.nearMisses()).isEmpty();
        assertThat(response.warnings()).isNotEmpty();
        assertThat(String.join("\n", response.warnings())).contains("endpointId");
        verify(routeRegistry, never()).current();
        verify(repository, never()).save(any());
    }

    @Test
    void diagnose_missingLog_throwsEntityNotFound() {
        UUID logId = UUID.fromString("44444444-4444-4444-4444-444444444444");
        when(repository.findById(logId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.diagnose(logId))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Request log not found: " + logId);
        verify(repository, never()).save(any());
    }

    private static RequestLog baseLog(UUID id, UUID endpointId, String branchId) {
        RequestLog log = new RequestLog();
        log.setId(id);
        log.setTimestamp(Instant.parse("2026-08-12T00:00:00Z"));
        log.setMethod("GET");
        log.setNormalizedPath("/api/x");
        log.setStatusCode(200);
        log.setOutcome(LogOutcome.MATCHED);
        log.setDurationMs(1L);
        log.setEndpointId(endpointId);
        log.setBranchId(branchId);
        log.setResponseBodySizeBytes(0);
        log.setRequestBodyTruncated(false);
        log.setDelaySaturated(false);
        log.setDynamicRenderFailed(false);
        log.setRequestSnapshotPresent(false);
        log.setRequestSnapshotTruncated(false);
        return log;
    }

    private static MockConfig.ResponseBranch branch(
            String id, String name, boolean enabled, boolean isDefault, Integer statusCode) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                enabled,
                null,
                isDefault,
                List.of(),
                List.of(),
                null,
                statusCode,
                null,
                null,
                null,
                "body-" + id,
                null,
                null,
                null,
                null);
    }

    private static MockConfig.ResponseBranch queryBranch(
            String id, String name, boolean isDefault, List<MockConfig.QueryRule> queryRules) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                true,
                null,
                isDefault,
                queryRules,
                List.of(),
                null,
                200,
                null,
                null,
                null,
                "body-" + id,
                null,
                null,
                null,
                null);
    }

    private static MockConfig.ResponseBranch bodyBranch(
            String id, String name, boolean isDefault, MockConfig.BodyRule bodyRule) {
        return new MockConfig.ResponseBranch(
                id,
                name,
                true,
                null,
                isDefault,
                List.of(),
                List.of(),
                bodyRule,
                200,
                null,
                null,
                null,
                "body-" + id,
                null,
                null,
                null,
                null);
    }

    private static MockConfig.BodyRule multipartRule(MockConfig.MultipartFieldRule... fields) {
        return new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS, null, null, null, null, List.of(fields));
    }

    private static MockConfig.MultipartFieldRule field(String name, MultipartFieldOp op, String value) {
        return new MockConfig.MultipartFieldRule(name, op, value);
    }
}
