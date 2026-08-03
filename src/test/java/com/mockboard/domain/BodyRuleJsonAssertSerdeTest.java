package com.mockboard.domain;

import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.JsonSemanticMode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ASSERT-04 / D-01 / D-02: JSON_ASSERT wire shape round-trips; legacy JSON_PATH keeps asserts null.
 */
class BodyRuleJsonAssertSerdeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void jsonAssertRoundTripsWithTwoAsserts() throws Exception {
        var rule = new MockConfig.BodyRule(
                BodyMatchType.JSON_ASSERT,
                null,
                null,
                List.of(
                        new MockConfig.BodyAssert("$.items", JsonAssertOp.EMPTY, null),
                        new MockConfig.BodyAssert("$.user.id", JsonAssertOp.EQ, "\"u1\"")), null);

        String json = MAPPER.writeValueAsString(rule);
        MockConfig.BodyRule restored = MAPPER.readValue(json, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_ASSERT);
        assertThat(restored.value()).isNull();
        assertThat(restored.semanticMode()).isNull();
        assertThat(restored.asserts()).hasSize(2);
        assertThat(restored.asserts().get(0).path()).isEqualTo("$.items");
        assertThat(restored.asserts().get(0).op()).isEqualTo(JsonAssertOp.EMPTY);
        assertThat(restored.asserts().get(0).value()).isNull();
        assertThat(restored.asserts().get(1).path()).isEqualTo("$.user.id");
        assertThat(restored.asserts().get(1).op()).isEqualTo(JsonAssertOp.EQ);
        assertThat(restored.asserts().get(1).value()).isEqualTo("\"u1\"");
    }

    @Test
    void legacyJsonPathDeserializesWithAssertsNull() throws Exception {
        String legacy =
                """
                {"type":"JSON_PATH","value":"$.a","semanticMode":"EQUAL"}
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(legacy, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_PATH);
        assertThat(restored.value()).isEqualTo("$.a");
        assertThat(restored.semanticMode()).isEqualTo(JsonSemanticMode.EQUAL);
        assertThat(restored.asserts()).isNull();
    }

    @Test
    void missingAssertsPropertyOnJsonPathDoesNotFail() throws Exception {
        String withoutAsserts =
                """
                {"type":"JSON_PATH","value":"$.data.id","semanticMode":"EQUAL"}
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(withoutAsserts, MockConfig.BodyRule.class);

        assertThat(restored.asserts()).isNull();
        assertThat(restored.value()).isEqualTo("$.data.id");
    }
}
