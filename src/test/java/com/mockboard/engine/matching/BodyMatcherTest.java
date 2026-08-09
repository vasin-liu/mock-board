package com.mockboard.engine.matching;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.spi.json.Jackson3JsonProvider;
import com.jayway.jsonpath.spi.json.JsonProvider;
import com.jayway.jsonpath.spi.mapper.Jackson3MappingProvider;
import com.jayway.jsonpath.spi.mapper.MappingProvider;
import com.mockboard.admin.dto.FailedAssertDetail;
import com.mockboard.dispatch.RequestBodyReader;
import com.mockboard.domain.MockConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class BodyMatcherTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @BeforeAll
    static void configureJsonPath() {
        Configuration.setDefaults(new Configuration.Defaults() {
            private final JsonProvider jsonProvider = new Jackson3JsonProvider();
            private final MappingProvider mappingProvider = new Jackson3MappingProvider();

            @Override
            public JsonProvider jsonProvider() {
                return jsonProvider;
            }

            @Override
            public MappingProvider mappingProvider() {
                return mappingProvider;
            }

            @Override
            public Set<Option> options() {
                return EnumSet.noneOf(Option.class);
            }
        });
    }

    @Test
    void nullRuleMatches() {
        var snapshot = snapshot("{}", "application/json");
        assertThat(BodyMatcher.matches(null, snapshot, MAPPER)).isTrue();
    }

    @Test
    void jsonEqualIgnoresKeyOrder() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"b\":2,\"a\":1}", JsonSemanticMode.EQUAL, null, null, null);
        var snapshot = snapshot("{\"a\":1,\"b\":2}", "application/json");
        assertThat(BodyMatcher.matches(rule, snapshot, MAPPER)).isTrue();
    }

    @Test
    void jsonEqualArrayOrderSensitive() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "[1,2]", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(rule, snapshot("[2,1]", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("[1,2]", "application/json"), MAPPER)).isTrue();
    }

    @Test
    void jsonSubsetMatchesNestedStructure() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_SUBSET, "{\"a\":1}", JsonSemanticMode.SUBSET, null, null, null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":1,\"b\":2}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":2}", "application/json"), MAPPER)).isFalse();
    }

    @Test
    void jsonPathMatch() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.data.id", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"data\":{\"id\":42}}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"data\":{}}", "application/json"), MAPPER)).isFalse();
    }

    @Test
    void containsAndRegex() {
        var contains = new MockConfig.BodyRule(BodyMatchType.CONTAINS, "world", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(contains, snapshot("hello world", "text/plain"), MAPPER)).isTrue();

        var regex = new MockConfig.BodyRule(BodyMatchType.REGEX, "^\\{.*\\}$", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(regex, snapshot("{\"ok\":true}", "application/json"), MAPPER, Pattern.compile("^\\{.*\\}$")))
                .isTrue();
    }

    @Test
    void nonJsonBodyWithJsonEqualReturnsFalse() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(rule, snapshot("not-json", "text/plain"), MAPPER)).isFalse();
    }

    @Test
    void nullSnapshotFailsJsonMatchersExceptEmptyObjectRule() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"a\":1}", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(rule, null, MAPPER)).isFalse();

        var emptyObject = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{}", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(emptyObject, null, MAPPER)).isTrue();
    }

    // --- JSON_ASSERT op matrix (ASSERT-01 / D-04..D-08) ---

    @Test
    void jsonAssertExistsMatchesEmptyObjectArrayStringButNotNull() {
        assertThat(matchAssert("{\"a\":{}}", exists("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":[]}", exists("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":\"\"}", exists("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":null}", exists("$.a"))).isFalse();
        assertThat(matchAssert("{}", exists("$.a"))).isFalse();
    }

    @Test
    void jsonAssertNotExistsMatchesMissingOrJsonNull() {
        assertThat(matchAssert("{\"a\":null}", notExists("$.a"))).isTrue();
        assertThat(matchAssert("{}", notExists("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":1}", notExists("$.a"))).isFalse();
    }

    @Test
    void jsonAssertEmptyMatchesEmptyCollMapStringOnly() {
        assertThat(matchAssert("{\"a\":[]}", empty("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":{}}", empty("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":\"\"}", empty("$.a"))).isTrue();
        assertThat(matchAssert("{\"n\":1}", empty("$.n"))).isFalse();
        assertThat(matchAssert("{\"b\":true}", empty("$.b"))).isFalse();
        assertThat(matchAssert("{\"a\":[1]}", empty("$.a"))).isFalse();
    }

    @Test
    void jsonAssertNotEmptyMatchesNonEmptyOrScalarNumberBoolean() {
        assertThat(matchAssert("{\"a\":[1]}", notEmpty("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":{\"x\":1}}", notEmpty("$.a"))).isTrue();
        assertThat(matchAssert("{\"a\":\"hi\"}", notEmpty("$.a"))).isTrue();
        assertThat(matchAssert("{\"n\":1}", notEmpty("$.n"))).isTrue();
        assertThat(matchAssert("{\"b\":true}", notEmpty("$.b"))).isTrue();
        assertThat(matchAssert("{\"a\":[]}", notEmpty("$.a"))).isFalse();
        assertThat(matchAssert("{\"a\":\"\"}", notEmpty("$.a"))).isFalse();
    }

    @Test
    void jsonAssertEqUsesJsonNodeEqualsAndRejectsStringVsNumber() {
        assertThat(matchAssert("{\"id\":\"u1\"}", eq("$.id", "\"u1\""))).isTrue();
        assertThat(matchAssert("{\"id\":42}", eq("$.id", "42"))).isTrue();
        assertThat(matchAssert("{\"id\":42}", eq("$.id", "\"42\""))).isFalse();
        assertThat(matchAssert("{\"o\":{\"b\":2,\"a\":1}}", eq("$.o", "{\"a\":1,\"b\":2}"))).isTrue();
    }

    @Test
    void jsonAssertContainsSubstringOrCollectionElement() {
        assertThat(matchAssert("{\"s\":\"hello world\"}", contains("$.s", "world"))).isTrue();
        assertThat(matchAssert("{\"s\":\"hello\"}", contains("$.s", "world"))).isFalse();
        assertThat(matchAssert("{\"items\":[1,2,3]}", contains("$.items", "2"))).isTrue();
        assertThat(matchAssert("{\"items\":[\"a\",\"b\"]}", contains("$.items", "\"b\""))).isTrue();
        assertThat(matchAssert("{\"items\":[1,2]}", contains("$.items", "9"))).isFalse();
    }

    @Test
    void jsonAssertRegexUsesFindNotFullMatches() {
        // Partial find: pattern that would fail matches() on longer string
        assertThat(matchAssert("{\"s\":\"prefix-abc-suffix\"}", regex("$.s", "abc"))).isTrue();
        assertThat(matchAssert("{\"s\":\"xyz\"}", regex("$.s", "^abc$"))).isFalse();
    }

    @Test
    void jsonAssertAndRequiresAllRows() {
        var rule = assertRule(
                empty("$.items"),
                eq("$.id", "\"u1\""));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"items\":[],\"id\":\"u1\"}", "application/json"), MAPPER))
                .isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"items\":[1],\"id\":\"u1\"}", "application/json"), MAPPER))
                .isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"items\":[],\"id\":\"u2\"}", "application/json"), MAPPER))
                .isFalse();
    }

    // --- JSON_ASSERT OR assertGroups (OR-01 / D-02 / D-06) ---

    @Test
    void jsonAssertGroupsOrMatchesWhenSecondGroupAndMatches() {
        var rule = assertGroupsRule(
                List.of(eq("$.a", "\"miss\"")),
                List.of(exists("$.b"), notEmpty("$.c")));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"b\":1,\"c\":\"x\"}", "application/json"), MAPPER))
                .isTrue();
    }

    @Test
    void jsonAssertGroupsOrShortCircuitsOnFirstMatchingGroup() {
        var rule = assertGroupsRule(
                List.of(exists("$.hit")),
                List.of(exists("$.never-evaluated-if-first-wins")));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"hit\":true}", "application/json"), MAPPER)).isTrue();
    }

    @Test
    void jsonAssertGroupsOrFalseWhenAllGroupsFail() {
        var rule = assertGroupsRule(
                List.of(eq("$.a", "\"1\"")),
                List.of(eq("$.b", "\"2\"")));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":\"x\",\"b\":\"y\"}", "application/json"), MAPPER))
                .isFalse();
    }

    @Test
    void jsonAssertGroupsWinIgnoresFlatAsserts() {
        var rule = new MockConfig.BodyRule(
                BodyMatchType.JSON_ASSERT,
                null,
                null,
                List.of(eq("$.flat", "\"only-if-groups-absent\"")),
                List.of(
                        List.of(exists("$.grouped")),
                        List.of(exists("$.other"))), null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"grouped\":true}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"flat\":\"only-if-groups-absent\"}", "application/json"), MAPPER))
                .isFalse();
    }

    @Test
    void jsonAssertGroupsAbsentUsesFlatAssertsAndBehaviorUnchanged() {
        var rule = assertRule(exists("$.legacy"));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"legacy\":1}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{}", "application/json"), MAPPER)).isFalse();
    }

    @Test
    void jsonAssertGroupsSoftMissOnNonJsonBody() {
        var rule = assertGroupsRule(List.of(exists("$.a")));
        assertThat(BodyMatcher.matches(rule, snapshot("not-json", "text/plain"), MAPPER)).isFalse();
        assertThatCode(() -> BodyMatcher.matches(rule, snapshot("not-json", "text/plain"), MAPPER))
                .doesNotThrowAnyException();
    }

    @Test
    void jsonAssertGroupsEmptyInnerGroupFailsAndOrContinues() {
        var rule = assertGroupsRule(
                List.of(),
                List.of(exists("$.ok")));
        assertThat(BodyMatcher.matches(rule, snapshot("{\"ok\":1}", "application/json"), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, snapshot("{}", "application/json"), MAPPER)).isFalse();
    }

    // --- Soft miss (ASSERT-03 / D-09) ---

    @Test
    void jsonAssertSoftMissNonJsonBodyEmptyAssertsInvalidPathAndContainsOnObject() {
        var existsRule = assertRule(exists("$.a"));
        assertThat(BodyMatcher.matches(existsRule, snapshot("not-json", "text/plain"), MAPPER)).isFalse();

        var emptyAsserts = new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(), null, null);
        assertThat(BodyMatcher.matches(emptyAsserts, snapshot("{\"a\":1}", "application/json"), MAPPER)).isFalse();

        var nullAsserts = new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, null, null, null);
        assertThat(BodyMatcher.matches(nullAsserts, snapshot("{\"a\":1}", "application/json"), MAPPER)).isFalse();

        assertThat(matchAssert("{\"a\":1}", exists("$.[invalid"))).isFalse();

        assertThat(matchAssert("{\"o\":{\"x\":1}}", contains("$.o", "x"))).isFalse();

        assertThatCode(() -> BodyMatcher.matches(existsRule, snapshot("not-json", "text/plain"), MAPPER))
                .doesNotThrowAnyException();
        assertThatCode(() -> matchAssert("{\"a\":1}", exists("$.[invalid")))
                .doesNotThrowAnyException();
    }

    @Test
    void jsonPathLegacyEmptyNullMissingStillMiss() {
        // D-06 / ASSERT-04 regression — empty collections/maps/strings miss under JSON_PATH
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_PATH, "$.a", JsonSemanticMode.EQUAL, null, null, null);
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":[]}", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":{}}", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":\"\"}", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("{\"a\":null}", "application/json"), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, snapshot("{}", "application/json"), MAPPER)).isFalse();
        // Contrast: EXISTS still true for empty object (intentional semantic split)
        assertThat(matchAssert("{\"a\":{}}", exists("$.a"))).isTrue();
    }

    // --- Phase 21 Wave 1 — diagnoseJsonAssert parity (D-06/D-07) ---

    @Test
    void diagnoseJsonAssert_flatAsserts_parityWithMatches() {
        var passRule = assertRule(eq("$.id", "\"u1\""), empty("$.items"));
        var passSnap = snapshot("{\"id\":\"u1\",\"items\":[]}", "application/json");
        assertThat(BodyMatcher.matches(passRule, passSnap, MAPPER)).isTrue();
        assertThat(BodyMatcher.diagnoseJsonAssert(passRule, passSnap, MAPPER)).isEmpty();

        var failRule = assertRule(eq("$.id", "\"u1\""), empty("$.items"));
        var failSnap = snapshot("{\"id\":\"u2\",\"items\":[1]}", "application/json");
        assertThat(BodyMatcher.matches(failRule, failSnap, MAPPER)).isFalse();
        List<FailedAssertDetail> details = BodyMatcher.diagnoseJsonAssert(failRule, failSnap, MAPPER);
        assertThat(details).hasSize(2);
        assertThat(details).allSatisfy(d -> assertThat(d.groupIndex()).isZero());
        assertThat(details).extracting(FailedAssertDetail::path).containsExactlyInAnyOrder("$.id", "$.items");
        assertThat(details).extracting(FailedAssertDetail::op).contains("EQ", "EMPTY");
        assertThat(details).allSatisfy(d -> assertThat(d.summary()).isNotBlank());
    }

    @Test
    void diagnoseJsonAssert_assertGroups_reportsBestGroupFewestFailures() {
        // Group 0 fails both asserts; group 1 fails only one → best is group 1
        var rule = assertGroupsRule(
                List.of(eq("$.a", "\"1\""), eq("$.b", "\"2\"")),
                List.of(eq("$.c", "\"hit\""), exists("$.ok")));
        var snap = snapshot("{\"a\":\"x\",\"b\":\"y\",\"c\":\"miss\",\"ok\":1}", "application/json");
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isFalse();

        List<FailedAssertDetail> details = BodyMatcher.diagnoseJsonAssert(rule, snap, MAPPER);
        assertThat(details).hasSize(1);
        assertThat(details.getFirst().groupIndex()).isEqualTo(1);
        assertThat(details.getFirst().path()).isEqualTo("$.c");

        // Fully matching group → empty diagnose, matches true
        var winSnap = snapshot("{\"c\":\"hit\",\"ok\":1}", "application/json");
        assertThat(BodyMatcher.matches(rule, winSnap, MAPPER)).isTrue();
        assertThat(BodyMatcher.diagnoseJsonAssert(rule, winSnap, MAPPER)).isEmpty();
    }

    @Test
    void diagnoseJsonAssert_orGroupSummariesIncludeChineseZuNeiAndZuJianVocabulary() {
        var rule = assertGroupsRule(
                List.of(eq("$.a", "\"1\""), eq("$.b", "\"2\"")),
                List.of(eq("$.c", "\"hit\"")));
        var snap = snapshot("{\"a\":\"x\",\"b\":\"y\",\"c\":\"miss\"}", "application/json");
        List<FailedAssertDetail> details = BodyMatcher.diagnoseJsonAssert(rule, snap, MAPPER);
        assertThat(details).isNotEmpty();
        String joined = details.stream().map(FailedAssertDetail::summary).reduce("", String::concat);
        assertThat(joined).as("D-07 OR vocabulary").contains("组间或");
        assertThat(joined).as("D-07 AND-in-group vocabulary").contains("组内且");
    }

    @Test
    void diagnoseJsonAssert_nonJsonBodyReturnsEmptyWithoutThrowing() {
        var rule = assertRule(exists("$.a"));
        var snap = snapshot("not-json", "text/plain");
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isFalse();
        assertThatCode(() -> BodyMatcher.diagnoseJsonAssert(rule, snap, MAPPER)).doesNotThrowAnyException();
        assertThat(BodyMatcher.diagnoseJsonAssert(rule, snap, MAPPER)).isEmpty();
    }

    // --- Phase 21 Wave 1 — uniform body diagnose for non-assert types ---

    @Test
    void diagnose_nonAssertFailure_returnsUniformTypeAndSummary() {
        var rule = new MockConfig.BodyRule(BodyMatchType.JSON_EQUAL, "{\"a\":1}", JsonSemanticMode.EQUAL, null, null, null);
        var snap = snapshot("{\"a\":2}", "application/json");
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isFalse();

        List<FailedAssertDetail> details = BodyMatcher.diagnose(rule, snap, MAPPER);
        assertThat(details).hasSize(1);
        FailedAssertDetail d = details.getFirst();
        assertThat(d.groupIndex()).isEqualTo(-1);
        assertThat(d.type()).isEqualTo("JSON_EQUAL");
        assertThat(d.summary()).isNotBlank();
        assertThat(d.path()).isNull();
    }

    @Test
    void diagnose_nonAssertSuccess_returnsEmpty() {
        var rule = new MockConfig.BodyRule(BodyMatchType.CONTAINS, "world", JsonSemanticMode.EQUAL, null, null, null);
        var snap = snapshot("hello world", "text/plain");
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isTrue();
        assertThat(BodyMatcher.diagnose(rule, snap, MAPPER)).isEmpty();
    }

    @Test
    void diagnose_jsonAssertDelegatesToDiagnoseJsonAssert() {
        var rule = assertRule(eq("$.id", "\"u1\""));
        var snap = snapshot("{\"id\":\"u2\"}", "application/json");
        List<FailedAssertDetail> viaDiagnose = BodyMatcher.diagnose(rule, snap, MAPPER);
        List<FailedAssertDetail> viaJson = BodyMatcher.diagnoseJsonAssert(rule, snap, MAPPER);
        assertThat(viaDiagnose).isEqualTo(viaJson);
        assertThat(viaDiagnose).isNotEmpty();
    }

    // --- MULTIPART_FIELDS op matrix + Chinese diagnose (D-09..D-13 / D-18) ---

    @Test
    void multipartPresentHitsTextOrFilePartAndMissesWhenAbsent() {
        var rule = multipartRule(field("token", MultipartFieldOp.PRESENT, null));
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(textPart("token", "abc")), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(filePart("token", "a.pdf")), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(textPart("other", "x")), MAPPER)).isFalse();
    }

    @Test
    void multipartEqualsAndContainsRequireTextPart() {
        var equals = multipartRule(field("token", MultipartFieldOp.EQUALS, "abc"));
        assertThat(BodyMatcher.matches(equals, multipartSnapshot(textPart("token", "abc")), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(equals, multipartSnapshot(textPart("token", "xyz")), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(equals, multipartSnapshot(filePart("token", "a.pdf")), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(equals, multipartSnapshot(textPart("other", "abc")), MAPPER)).isFalse();

        var contains = multipartRule(field("note", MultipartFieldOp.CONTAINS, "mid"));
        assertThat(BodyMatcher.matches(contains, multipartSnapshot(textPart("note", "pre-mid-post")), MAPPER))
                .isTrue();
        assertThat(BodyMatcher.matches(contains, multipartSnapshot(textPart("note", "nope")), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(contains, multipartSnapshot(filePart("note", "n.txt")), MAPPER)).isFalse();
    }

    @Test
    void multipartFilenameEqualsRequiresFilePartExactMatch() {
        var rule = multipartRule(field("file", MultipartFieldOp.FILENAME_EQUALS, "a.pdf"));
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(filePart("file", "a.pdf")), MAPPER)).isTrue();
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(filePart("file", "b.pdf")), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(textPart("file", "a.pdf")), MAPPER)).isFalse();
        assertThat(BodyMatcher.matches(rule, multipartSnapshot(filePart("other", "a.pdf")), MAPPER)).isFalse();
    }

    @Test
    void multipartFieldsAndFold_emptyListMisses_firstPartWins() {
        var andRule = multipartRule(
                field("token", MultipartFieldOp.EQUALS, "abc"),
                field("file", MultipartFieldOp.PRESENT, null));
        assertThat(BodyMatcher.matches(
                        andRule,
                        multipartSnapshot(textPart("token", "abc"), filePart("file", "a.pdf")),
                        MAPPER))
                .isTrue();
        assertThat(BodyMatcher.matches(
                        andRule,
                        multipartSnapshot(textPart("token", "abc")),
                        MAPPER))
                .isFalse();

        var empty = new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS, null, null, null, null, List.of());
        assertThat(BodyMatcher.matches(empty, multipartSnapshot(textPart("token", "abc")), MAPPER)).isFalse();

        var nullFields = new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS, null, null, null, null, null);
        assertThat(BodyMatcher.matches(nullFields, multipartSnapshot(textPart("token", "abc")), MAPPER))
                .isFalse();

        // Duplicate name: first part wins (EQUALS sees first text "abc", not second "xyz")
        var equals = multipartRule(field("token", MultipartFieldOp.EQUALS, "abc"));
        assertThat(BodyMatcher.matches(
                        equals,
                        multipartSnapshot(textPart("token", "abc"), textPart("token", "xyz")),
                        MAPPER))
                .isTrue();
        assertThat(BodyMatcher.matches(
                        equals,
                        multipartSnapshot(textPart("token", "xyz"), textPart("token", "abc")),
                        MAPPER))
                .isFalse();
    }

    @Test
    void multipartOverflowDiagnoseDistinctFromFieldMissing() {
        var rule = multipartRule(field("token", MultipartFieldOp.EQUALS, "abc"));
        var overflow = new RequestBodyReader.BodySnapshot(
                null,
                null,
                "multipart/form-data; boundary=x",
                List.of(),
                true,
                RequestBodyReader.OVERFLOW_PART_COUNT);
        assertThat(BodyMatcher.matches(rule, overflow, MAPPER)).isFalse();
        List<FailedAssertDetail> overflowDetails = BodyMatcher.diagnose(rule, overflow, MAPPER);
        assertThat(overflowDetails).isNotEmpty();
        assertThat(overflowDetails.getFirst().type()).isEqualTo("MULTIPART_FIELDS");
        assertThat(overflowDetails.getFirst().summary()).contains("超过部件数量上限");

        var missingSnap = multipartSnapshot(textPart("other", "x"));
        List<FailedAssertDetail> missingDetails = BodyMatcher.diagnose(rule, missingSnap, MAPPER);
        assertThat(missingDetails).isNotEmpty();
        assertThat(missingDetails.getFirst().summary())
                .contains("token")
                .contains("EQUALS")
                .contains("«缺失»")
                .doesNotContain("超过部件数量上限");
        assertThat(overflowDetails.getFirst().summary()).doesNotContain("«缺失»");

        var partBytes = new RequestBodyReader.BodySnapshot(
                null,
                null,
                "multipart/form-data",
                List.of(),
                true,
                RequestBodyReader.OVERFLOW_PART_BYTES);
        assertThat(BodyMatcher.diagnose(rule, partBytes, MAPPER).getFirst().summary())
                .contains("部件内容超过字节上限");

        var parseFail = new RequestBodyReader.BodySnapshot(
                null,
                null,
                "multipart/form-data",
                List.of(),
                true,
                RequestBodyReader.OVERFLOW_PARSE_FAILURE);
        assertThat(BodyMatcher.diagnose(rule, parseFail, MAPPER).getFirst().summary())
                .contains("multipart 解析失败");
    }

    @Test
    void multipartNonMultipartSnapshotSoftMissNeverUsesDecodedText() {
        var rule = multipartRule(field("token", MultipartFieldOp.CONTAINS, "boundary"));
        // Decoded text looks like multipart boundary noise — must soft-miss, not CONTAINS-match
        var snap = snapshot("--boundary\r\ntoken=boundary\r\n--boundary--", "application/json");
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isFalse();
        List<FailedAssertDetail> details = BodyMatcher.diagnose(rule, snap, MAPPER);
        assertThat(details).isNotEmpty();
        assertThat(details.getFirst().type()).isEqualTo("MULTIPART_FIELDS");
        assertThat(details.getFirst().summary()).contains("不是 multipart");
    }

    @Test
    void multipartDiagnoseEmitsChineseDetailPerFailedField() {
        var rule = multipartRule(
                field("token", MultipartFieldOp.EQUALS, "abc"),
                field("file", MultipartFieldOp.FILENAME_EQUALS, "a.pdf"));
        var snap = multipartSnapshot(textPart("token", "xyz"), filePart("file", "b.pdf"));
        assertThat(BodyMatcher.matches(rule, snap, MAPPER)).isFalse();

        List<FailedAssertDetail> details = BodyMatcher.diagnose(rule, snap, MAPPER);
        assertThat(details).hasSize(2);
        assertThat(details).allSatisfy(d -> {
            assertThat(d.type()).isEqualTo("MULTIPART_FIELDS");
            assertThat(d.summary()).matches(".*[\\u4e00-\\u9fff].*");
        });
        assertThat(details.get(0).path()).isEqualTo("token");
        assertThat(details.get(0).op()).isEqualTo("EQUALS");
        assertThat(details.get(0).summary()).contains("token").contains("EQUALS");
        assertThat(details.get(1).path()).isEqualTo("file");
        assertThat(details.get(1).op()).isEqualTo("FILENAME_EQUALS");
        assertThat(details.get(1).summary()).contains("file").contains("FILENAME_EQUALS");

        // Wrong part kind Chinese (file where text needed)
        var equalsOnFile = multipartRule(field("token", MultipartFieldOp.EQUALS, "abc"));
        List<FailedAssertDetail> kind =
                BodyMatcher.diagnose(equalsOnFile, multipartSnapshot(filePart("token", "a.pdf")), MAPPER);
        assertThat(kind).isNotEmpty();
        assertThat(kind.getFirst().summary()).contains("文本部件").contains("文件");

        assertThatCode(() -> BodyMatcher.diagnose(rule, null, MAPPER)).doesNotThrowAnyException();
    }

    private static boolean matchAssert(String body, MockConfig.BodyAssert... asserts) {
        return BodyMatcher.matches(assertRule(asserts), snapshot(body, "application/json"), MAPPER);
    }

    private static MockConfig.BodyRule assertRule(MockConfig.BodyAssert... asserts) {
        return new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(asserts), null, null);
    }

    private static MockConfig.BodyRule assertGroupsRule(List<MockConfig.BodyAssert>... groups) {
        return new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, null, List.of(groups), null);
    }

    private static MockConfig.BodyAssert exists(String path) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.EXISTS, null);
    }

    private static MockConfig.BodyAssert notExists(String path) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.NOT_EXISTS, null);
    }

    private static MockConfig.BodyAssert empty(String path) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.EMPTY, null);
    }

    private static MockConfig.BodyAssert notEmpty(String path) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.NOT_EMPTY, null);
    }

    private static MockConfig.BodyAssert eq(String path, String value) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.EQ, value);
    }

    private static MockConfig.BodyAssert contains(String path, String value) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.CONTAINS, value);
    }

    private static MockConfig.BodyAssert regex(String path, String value) {
        return new MockConfig.BodyAssert(path, JsonAssertOp.REGEX, value);
    }

    private static RequestBodyReader.BodySnapshot snapshot(String body, String contentType) {
        return new RequestBodyReader.BodySnapshot(body.getBytes(), body, contentType);
    }

    private static MockConfig.BodyRule multipartRule(MockConfig.MultipartFieldRule... fields) {
        return new MockConfig.BodyRule(
                BodyMatchType.MULTIPART_FIELDS, null, null, null, null, List.of(fields));
    }

    private static MockConfig.MultipartFieldRule field(String name, MultipartFieldOp op, String value) {
        return new MockConfig.MultipartFieldRule(name, op, value);
    }

    private static RequestBodyReader.BodySnapshot.MultipartPartView textPart(String name, String value) {
        return new RequestBodyReader.BodySnapshot.MultipartPartView(name, false, null, value, false);
    }

    private static RequestBodyReader.BodySnapshot.MultipartPartView filePart(String name, String filename) {
        return new RequestBodyReader.BodySnapshot.MultipartPartView(name, true, filename, null, false);
    }

    private static RequestBodyReader.BodySnapshot multipartSnapshot(
            RequestBodyReader.BodySnapshot.MultipartPartView... parts) {
        return new RequestBodyReader.BodySnapshot(
                null,
                null,
                "multipart/form-data; boundary=----test",
                List.of(parts),
                false,
                null);
    }
}
