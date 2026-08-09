package com.mockboard.domain;

import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonSemanticMode;
import com.mockboard.engine.matching.MultipartFieldOp;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MPART-05 / D-07 / D-08 / D-09 / D-16: MULTIPART_FIELDS wire shape round-trips;
 * legacy JSON_* rows keep multipartFields null.
 */
class BodyRuleMultipartSerdeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void multipartFieldsRoundTripsWithPresentEqualsAndFilenameEquals() throws Exception {
        var rule = new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS,
                null,
                null,
                null,
                null,
                List.of(
                        new MockConfig.MultipartFieldRule("file", MultipartFieldOp.PRESENT, null),
                        new MockConfig.MultipartFieldRule("token", MultipartFieldOp.EQUALS, "abc"),
                        new MockConfig.MultipartFieldRule(
                                "file", MultipartFieldOp.FILENAME_EQUALS, "a.pdf")));

        String json = MAPPER.writeValueAsString(rule);
        MockConfig.BodyRule restored = MAPPER.readValue(json, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.MULTIPART_FIELDS);
        assertThat(restored.value()).isNull();
        assertThat(restored.semanticMode()).isNull();
        assertThat(restored.asserts()).isNull();
        assertThat(restored.assertGroups()).isNull();
        assertThat(restored.multipartFields()).hasSize(3);
        assertThat(restored.multipartFields().get(0).name()).isEqualTo("file");
        assertThat(restored.multipartFields().get(0).op()).isEqualTo(MultipartFieldOp.PRESENT);
        assertThat(restored.multipartFields().get(0).value()).isNull();
        assertThat(restored.multipartFields().get(1).name()).isEqualTo("token");
        assertThat(restored.multipartFields().get(1).op()).isEqualTo(MultipartFieldOp.EQUALS);
        assertThat(restored.multipartFields().get(1).value()).isEqualTo("abc");
        assertThat(restored.multipartFields().get(2).name()).isEqualTo("file");
        assertThat(restored.multipartFields().get(2).op()).isEqualTo(MultipartFieldOp.FILENAME_EQUALS);
        assertThat(restored.multipartFields().get(2).value()).isEqualTo("a.pdf");
    }

    @Test
    void multipartFieldsWireShapeFromD08Example() throws Exception {
        String d08 =
                """
                {
                  "type": "MULTIPART_FIELDS",
                  "multipartFields": [
                    { "name": "token", "op": "EQUALS", "value": "abc" },
                    { "name": "file", "op": "PRESENT" },
                    { "name": "file", "op": "FILENAME_EQUALS", "value": "a.pdf" }
                  ]
                }
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(d08, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.MULTIPART_FIELDS);
        assertThat(restored.multipartFields()).hasSize(3);
        assertThat(restored.multipartFields().get(0).name()).isEqualTo("token");
        assertThat(restored.multipartFields().get(0).op()).isEqualTo(MultipartFieldOp.EQUALS);
        assertThat(restored.multipartFields().get(0).value()).isEqualTo("abc");
        assertThat(restored.multipartFields().get(1).name()).isEqualTo("file");
        assertThat(restored.multipartFields().get(1).op()).isEqualTo(MultipartFieldOp.PRESENT);
        assertThat(restored.multipartFields().get(1).value()).isNull();
        assertThat(restored.multipartFields().get(2).op()).isEqualTo(MultipartFieldOp.FILENAME_EQUALS);
        assertThat(restored.multipartFields().get(2).value()).isEqualTo("a.pdf");

        MockConfig.BodyRule reserialized =
                MAPPER.readValue(MAPPER.writeValueAsString(restored), MockConfig.BodyRule.class);
        assertThat(reserialized.multipartFields()).isEqualTo(restored.multipartFields());
        assertThat(reserialized.type()).isEqualTo(BodyMatchType.MULTIPART_FIELDS);
    }

    @Test
    void legacyJsonPathDeserializesWithMultipartFieldsNull() throws Exception {
        String legacy =
                """
                {"type":"JSON_PATH","value":"$.a","semanticMode":"EQUAL"}
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(legacy, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_PATH);
        assertThat(restored.value()).isEqualTo("$.a");
        assertThat(restored.semanticMode()).isEqualTo(JsonSemanticMode.EQUAL);
        assertThat(restored.asserts()).isNull();
        assertThat(restored.multipartFields()).isNull();
    }

    @Test
    void legacyJsonAssertDeserializesWithMultipartFieldsNull() throws Exception {
        String legacy =
                """
                {
                  "type": "JSON_ASSERT",
                  "asserts": [
                    { "path": "$.items", "op": "EMPTY" }
                  ]
                }
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(legacy, MockConfig.BodyRule.class);

        assertThat(restored.type()).isEqualTo(BodyMatchType.JSON_ASSERT);
        assertThat(restored.asserts()).hasSize(1);
        assertThat(restored.multipartFields()).isNull();
    }

    @Test
    void missingMultipartFieldsPropertyDoesNotFail() throws Exception {
        String withoutMultipartFields =
                """
                {"type":"JSON_PATH","value":"$.data.id","semanticMode":"EQUAL"}
                """;

        MockConfig.BodyRule restored = MAPPER.readValue(withoutMultipartFields, MockConfig.BodyRule.class);

        assertThat(restored.multipartFields()).isNull();
        assertThat(restored.value()).isEqualTo("$.data.id");
    }

    @Test
    void unknownMultipartFieldOpFailsLoud() {
        String badOp =
                """
                {
                  "type": "MULTIPART_FIELDS",
                  "multipartFields": [
                    { "name": "token", "op": "NOT_A_REAL_OP", "value": "abc" }
                  ]
                }
                """;

        assertThatThrownBy(() -> MAPPER.readValue(badOp, MockConfig.BodyRule.class))
                .isInstanceOf(InvalidFormatException.class)
                .hasMessageContaining("NOT_A_REAL_OP");
    }
}
