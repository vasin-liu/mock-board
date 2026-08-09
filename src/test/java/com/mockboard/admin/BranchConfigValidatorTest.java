package com.mockboard.admin;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.engine.script.ScriptRenderService;
import com.mockboard.engine.template.TemplateRenderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * ASSERT-02 / D-10..D-12: JSON_ASSERT save-time validation with indexed ProblemDetail errors.
 */
class BranchConfigValidatorTest {

    private BranchConfigValidator validator;

    @BeforeEach
    void setUp() {
        validator =
                new BranchConfigValidator(
                        mock(TemplateRenderService.class),
                        mock(ScriptRenderService.class),
                        new ObjectMapper());
    }

    @Test
    void validJsonAssertPasses() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert("$.items", JsonAssertOp.EMPTY, null),
                                new MockConfig.BodyAssert("$.id", JsonAssertOp.EQ, "\"u1\"")), null, null);

        assertThatCode(() -> validator.validate(List.of(defaultBranch(rule)))).doesNotThrowAnyException();
    }

    @Test
    void emptyAssertsRejectedWithAssertsPointer() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, List.of(), null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo("responses[0].bodyRule.asserts"));
                        });
    }

    @Test
    void nullAssertsRejectedWithAssertsPointer() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, null, null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo("responses[0].bodyRule.asserts"));
                        });
    }

    @Test
    void blankPathNullOpAndMissingValuesAccumulateIndexedErrors() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert("$.ok", JsonAssertOp.EXISTS, null),
                                new MockConfig.BodyAssert("  ", JsonAssertOp.EMPTY, null),
                                new MockConfig.BodyAssert("$.x", null, null),
                                new MockConfig.BodyAssert("$.eq", JsonAssertOp.EQ, null),
                                new MockConfig.BodyAssert("$.c", JsonAssertOp.CONTAINS, "  "),
                                new MockConfig.BodyAssert("$.r", JsonAssertOp.REGEX, null)), null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            List<String> paths =
                                    ive.getErrors().stream()
                                            .map(ImportValidationException.ErrorEntry::path)
                                            .toList();
                            assertThat(paths)
                                    .contains(
                                            "responses[0].bodyRule.asserts[1].path",
                                            "responses[0].bodyRule.asserts[2].op",
                                            "responses[0].bodyRule.asserts[3].value",
                                            "responses[0].bodyRule.asserts[4].value",
                                            "responses[0].bodyRule.asserts[5].value");
                        });
    }

    @Test
    void invalidEqValueJsonRejectedOnValuePointer() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert(
                                        "$.id", JsonAssertOp.EQ, "not-valid-json")), null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.asserts[0].value"));
                        });
    }

    @Test
    void regexValueLongerThan512RejectedOnValuePointer() {
        String longPattern = "a".repeat(513);
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(
                                new MockConfig.BodyAssert(
                                        "$.name", JsonAssertOp.REGEX, longPattern)), null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.asserts[0].value"));
                        });
    }

    @Test
    void assertsListLargerThan32Rejected() {
        List<MockConfig.BodyAssert> asserts = new ArrayList<>();
        for (int i = 0; i < 33; i++) {
            asserts.add(new MockConfig.BodyAssert("$.a" + i, JsonAssertOp.EXISTS, null));
        }
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(BodyMatchType.JSON_ASSERT, null, null, asserts, null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo("responses[0].bodyRule.asserts"));
                        });
    }

    @Test
    void jsonAssertIgnoresBodyRuleValueIfPresent() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        "ignored-legacy-value",
                        null,
                        List.of(new MockConfig.BodyAssert("$.a", JsonAssertOp.EXISTS, null)), null, null);

        assertThatCode(() -> validator.validate(List.of(defaultBranch(rule)))).doesNotThrowAnyException();
    }

    @Test
    void nonAssertBranchInvariantsStillThrowIllegalArgumentException() {
        assertThatThrownBy(() -> validator.validate(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("At least one response branch");
    }

    @Test
    void groupsWinIgnoresInvalidFlatAsserts() {
        MockConfig.BodyRule rule =
                groupedRule(
                        List.of(new MockConfig.BodyAssert("  ", JsonAssertOp.EQ, null)),
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.a", JsonAssertOp.EXISTS, null)),
                                List.of(
                                        new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null))));

        assertThatCode(() -> validator.validate(List.of(defaultBranch(rule))))
                .doesNotThrowAnyException();
    }

    @Test
    void groupsWinFailsOnGroupErrorsOnly() {
        MockConfig.BodyRule rule =
                groupedRule(
                        List.of(new MockConfig.BodyAssert("  ", JsonAssertOp.EQ, null)),
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.ok", JsonAssertOp.EXISTS, null)),
                                List.of(new MockConfig.BodyAssert("  ", JsonAssertOp.EMPTY, null))));

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            List<String> paths =
                                    ive.getErrors().stream()
                                            .map(ImportValidationException.ErrorEntry::path)
                                            .toList();
                            assertThat(paths)
                                    .contains("responses[0].bodyRule.assertGroups[1][0].path");
                            assertThat(paths).noneMatch(p -> p.contains(".asserts["));
                        });
    }

    @Test
    void emptyInnerGroupRejected() {
        MockConfig.BodyRule rule =
                groupedRule(
                        null,
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.a", JsonAssertOp.EXISTS, null)),
                                List.of()));

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.assertGroups"));
                        });
    }

    @Test
    void moreThan8GroupsRejected() {
        List<List<MockConfig.BodyAssert>> groups = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            groups.add(
                    List.of(new MockConfig.BodyAssert("$.a" + i, JsonAssertOp.EXISTS, null)));
        }
        MockConfig.BodyRule rule = groupedRule(null, groups);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.assertGroups"));
                        });
    }

    @Test
    void moreThan32TotalRowsAcrossGroupsRejected() {
        List<List<MockConfig.BodyAssert>> groups = new ArrayList<>();
        for (int g = 0; g < 8; g++) {
            List<MockConfig.BodyAssert> rows = new ArrayList<>();
            int rowCount = g < 7 ? 4 : 5;
            for (int j = 0; j < rowCount; j++) {
                rows.add(new MockConfig.BodyAssert("$.g" + g + "r" + j, JsonAssertOp.EXISTS, null));
            }
            groups.add(rows);
        }
        MockConfig.BodyRule rule = groupedRule(null, groups);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.assertGroups"));
                        });
    }

    @Test
    void validGroupedAssertsPass() {
        MockConfig.BodyRule rule =
                groupedRule(
                        null,
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.a", JsonAssertOp.EQ, "\"1\""),
                                        new MockConfig.BodyAssert("$.b", JsonAssertOp.EXISTS, null)),
                                List.of(
                                        new MockConfig.BodyAssert("$.c", JsonAssertOp.NOT_EMPTY, null))));

        assertThatCode(() -> validator.validate(List.of(defaultBranch(rule))))
                .doesNotThrowAnyException();
    }

    @Test
    void groupedBlankPathUsesNestedPointerGolden() {
        MockConfig.BodyRule rule =
                groupedRule(
                        null,
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.ok", JsonAssertOp.EXISTS, null)),
                                List.of(new MockConfig.BodyAssert("  ", JsonAssertOp.EMPTY, null))));

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.assertGroups[1][0].path"));
                        });
    }

    @Test
    void groupedNullOpAndMissingValueUseNestedPointers() {
        MockConfig.BodyRule rule =
                groupedRule(
                        null,
                        List.of(
                                List.of(
                                        new MockConfig.BodyAssert("$.ok", JsonAssertOp.EXISTS, null)),
                                List.of(
                                        new MockConfig.BodyAssert("$.x", null, null),
                                        new MockConfig.BodyAssert("$.eq", JsonAssertOp.EQ, null))));

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            List<String> paths =
                                    ive.getErrors().stream()
                                            .map(ImportValidationException.ErrorEntry::path)
                                            .toList();
                            assertThat(paths)
                                    .contains(
                                            "responses[0].bodyRule.assertGroups[1][0].op",
                                            "responses[0].bodyRule.assertGroups[1][1].value");
                        });
    }

    @Test
    void flatAssertsPointerRegressionStillPasses() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.JSON_ASSERT,
                        null,
                        null,
                        List.of(new MockConfig.BodyAssert("  ", JsonAssertOp.EXISTS, null)),
                        null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.asserts[0].path"));
                        });
    }

    @Test
    void validMultipartFieldsPasses() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.PRESENT, null),
                                new MockConfig.MultipartFieldRule(
                                        "token", MultipartFieldOp.EQUALS, "abc"),
                                new MockConfig.MultipartFieldRule(
                                        "note", MultipartFieldOp.CONTAINS, "x"),
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.FILENAME_EQUALS, "a.pdf")));

        assertThatCode(() -> validator.validate(List.of(defaultBranch(rule))))
                .doesNotThrowAnyException();
    }

    @Test
    void presentAllowsNullOrBlankValue() {
        MockConfig.BodyRule nullValue =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.PRESENT, null)));
        MockConfig.BodyRule blankValue =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "file", MultipartFieldOp.PRESENT, "  ")));

        assertThatCode(() -> validator.validate(List.of(defaultBranch(nullValue))))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(List.of(defaultBranch(blankValue))))
                .doesNotThrowAnyException();
    }

    @Test
    void emptyMultipartFieldsRejectedWithMultipartFieldsPointer() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS, null, null, null, null, List.of());

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.multipartFields"));
                        });
    }

    @Test
    void nullMultipartFieldsRejectedWithMultipartFieldsPointer() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS, null, null, null, null, null);

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            assertThat(ive.getErrors())
                                    .anySatisfy(
                                            e ->
                                                    assertThat(e.path())
                                                            .isEqualTo(
                                                                    "responses[0].bodyRule.multipartFields"));
                        });
    }

    @Test
    void blankNameNullOpAndMissingValuesAccumulateIndexedMultipartErrors() {
        MockConfig.BodyRule rule =
                new MockConfig.BodyRule(
                        BodyMatchType.MULTIPART_FIELDS,
                        null,
                        null,
                        null,
                        null,
                        List.of(
                                new MockConfig.MultipartFieldRule(
                                        "ok", MultipartFieldOp.PRESENT, null),
                                new MockConfig.MultipartFieldRule(
                                        "  ", MultipartFieldOp.PRESENT, null),
                                new MockConfig.MultipartFieldRule("token", null, null),
                                new MockConfig.MultipartFieldRule(
                                        "eq", MultipartFieldOp.EQUALS, null),
                                new MockConfig.MultipartFieldRule(
                                        "c", MultipartFieldOp.CONTAINS, "  "),
                                new MockConfig.MultipartFieldRule(
                                        "fn", MultipartFieldOp.FILENAME_EQUALS, null)));

        assertThatThrownBy(() -> validator.validate(List.of(defaultBranch(rule))))
                .isInstanceOf(ImportValidationException.class)
                .satisfies(
                        ex -> {
                            ImportValidationException ive = (ImportValidationException) ex;
                            assertThat(ive.getCode()).isEqualTo("ASSERT_VALIDATION");
                            List<String> paths =
                                    ive.getErrors().stream()
                                            .map(ImportValidationException.ErrorEntry::path)
                                            .toList();
                            assertThat(paths)
                                    .contains(
                                            "responses[0].bodyRule.multipartFields[1].name",
                                            "responses[0].bodyRule.multipartFields[2].op",
                                            "responses[0].bodyRule.multipartFields[3].value",
                                            "responses[0].bodyRule.multipartFields[4].value",
                                            "responses[0].bodyRule.multipartFields[5].value");
                        });
    }

    private static MockConfig.BodyRule groupedRule(
            List<MockConfig.BodyAssert> flatAsserts,
            List<List<MockConfig.BodyAssert>> assertGroups) {
        return new MockConfig.BodyRule(
                BodyMatchType.JSON_ASSERT, null, null, flatAsserts, assertGroups, null);
    }

    private static MockConfig.ResponseBranch defaultBranch(MockConfig.BodyRule bodyRule) {
        return new MockConfig.ResponseBranch(
                "b1",
                "main",
                true,
                null,
                true,
                null,
                null,
                bodyRule,
                200,
                "application/json",
                null,
                null,
                "{}",
                null,
                null,
                null,
                null);
    }
}
