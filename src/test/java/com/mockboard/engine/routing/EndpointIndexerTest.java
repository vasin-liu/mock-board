package com.mockboard.engine.routing;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.HeaderMatchType;
import com.mockboard.engine.matching.IndexedBranch;
import com.mockboard.engine.matching.IndexedEndpoint;
import com.mockboard.engine.matching.QueryMatchType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * D-03 parity / skip contract for shared {@link EndpointIndexer}.
 */
class EndpointIndexerTest {

    @Test
    void index_withEnabledNonDefaultBranch_returnsPresentIndexedEndpoint() {
        UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");
        String branchId = "branch-hit";
        MockConfig.ResponseBranch hit = branch(
                branchId,
                true,
                false,
                List.of(new MockConfig.QueryRule("tier", QueryMatchType.EXACT, "pro")),
                List.of(),
                null,
                201);
        MockConfig.ResponseBranch def = branch("branch-default", true, true, List.of(), List.of(), null, 200);
        MockConfig config = new MockConfig("desc", List.of(hit, def), null, null, null, null, null);

        Optional<IndexedEndpoint> indexed =
                EndpointIndexer.index(id, 3L, "POST", "/api/pay/", 7, config);

        assertThat(indexed).isPresent();
        IndexedEndpoint ep = indexed.orElseThrow();
        assertThat(ep.endpointId()).isEqualTo(id);
        assertThat(ep.endpointVersion()).isEqualTo(3L);
        assertThat(ep.method()).isEqualTo("POST");
        assertThat(ep.path()).isEqualTo("/api/pay");
        assertThat(ep.priority()).isEqualTo(7);
        assertThat(ep.sortId()).isEqualTo(id.toString());
        assertThat(ep.branches()).hasSize(2);

        IndexedBranch first = ep.branches().getFirst();
        assertThat(first.branchId()).isEqualTo(branchId);
        assertThat(first.listIndex()).isEqualTo(0);
        assertThat(first.enabled()).isTrue();
        assertThat(first.isDefault()).isFalse();
        assertThat(first.statusCode()).isEqualTo(201);
        assertThat(first.queryRules()).hasSize(1);

        IndexedBranch second = ep.branches().get(1);
        assertThat(second.branchId()).isEqualTo("branch-default");
        assertThat(second.listIndex()).isEqualTo(1);
        assertThat(second.isDefault()).isTrue();
        assertThat(second.statusCode()).isEqualTo(200);
    }

    @Test
    void index_withEmptyResponses_returnsEmpty() {
        MockConfig config = new MockConfig("empty", List.of(), null, null, null, null, null);

        assertThat(EndpointIndexer.index(UUID.randomUUID(), 1L, "GET", "/x", 5, config)).isEmpty();
    }

    @Test
    void index_withAllBranchesDisabled_returnsEmpty() {
        MockConfig.ResponseBranch disabled =
                branch("off", false, true, List.of(), List.of(), null, 200);
        MockConfig config = new MockConfig("off", List.of(disabled), null, null, null, null, null);

        assertThat(EndpointIndexer.index(UUID.randomUUID(), 1L, "GET", "/x", 5, config)).isEmpty();
    }

    @Test
    void index_withInvalidPathPattern_throwsIllegalArgumentException() {
        MockConfig.ResponseBranch def =
                branch("ok", true, true, List.of(), List.of(), null, 200);
        MockConfig config = new MockConfig("bad-path", List.of(def), null, null, null, null, null);

        assertThatThrownBy(() ->
                        EndpointIndexer.index(UUID.randomUUID(), 1L, "GET", "/orders/{id", 5, config))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void index_identicalInputs_produceEqualObservableCompileFields() {
        UUID id = UUID.fromString("22222222-2222-2222-2222-222222222222");
        MockConfig.BodyRule bodyRule =
                new MockConfig.BodyRule(BodyMatchType.REGEX, "status=\\d+", null, null, null, null);
        MockConfig.ResponseBranch hit = branch(
                "b1",
                true,
                false,
                List.of(new MockConfig.QueryRule("a", QueryMatchType.EXACT, "1")),
                List.of(new MockConfig.HeaderRule("X-Tok", HeaderMatchType.EXACT, "t")),
                bodyRule,
                200);
        MockConfig.ResponseBranch def = branch("b2", true, true, List.of(), List.of(), null, 404);
        MockConfig config = new MockConfig("parity", List.of(hit, def), null, null, null, null, null);

        IndexedEndpoint first =
                EndpointIndexer.index(id, 9L, "PUT", "/items/{id}", 2, config).orElseThrow();
        IndexedEndpoint second =
                EndpointIndexer.index(id, 9L, "PUT", "/items/{id}", 2, config).orElseThrow();

        assertThat(first.method()).isEqualTo(second.method());
        assertThat(first.path()).isEqualTo(second.path());
        assertThat(first.priority()).isEqualTo(second.priority());
        assertThat(first.pathType()).isEqualTo(second.pathType());
        assertThat(first.pathSpecificityScore()).isEqualTo(second.pathSpecificityScore());
        assertThat(first.branches()).hasSameSizeAs(second.branches());

        for (int i = 0; i < first.branches().size(); i++) {
            IndexedBranch a = first.branches().get(i);
            IndexedBranch b = second.branches().get(i);
            assertThat(a.branchId()).isEqualTo(b.branchId());
            assertThat(a.listIndex()).isEqualTo(b.listIndex());
            assertThat(a.enabled()).isEqualTo(b.enabled());
            assertThat(a.isDefault()).isEqualTo(b.isDefault());
            assertThat(a.statusCode()).isEqualTo(b.statusCode());
            assertThat(a.queryRules()).hasSameSizeAs(b.queryRules());
            assertThat(a.headerRules()).hasSameSizeAs(b.headerRules());
            assertThat(a.bodyRule() == null ? null : a.bodyRule().type())
                    .isEqualTo(b.bodyRule() == null ? null : b.bodyRule().type());
            if (a.bodyRule() != null && a.bodyRule().type() == BodyMatchType.REGEX) {
                assertThat(a.bodyRegexPattern().pattern())
                        .isEqualTo(b.bodyRegexPattern().pattern());
            }
        }
    }

    private static MockConfig.ResponseBranch branch(
            String id,
            boolean enabled,
            boolean isDefault,
            List<MockConfig.QueryRule> queryRules,
            List<MockConfig.HeaderRule> headerRules,
            MockConfig.BodyRule bodyRule,
            Integer statusCode) {
        return new MockConfig.ResponseBranch(
                id,
                null,
                enabled,
                null,
                isDefault,
                queryRules,
                headerRules,
                bodyRule,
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
}
