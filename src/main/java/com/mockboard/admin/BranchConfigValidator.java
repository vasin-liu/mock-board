package com.mockboard.admin;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.matching.BodyMatchType;
import com.mockboard.engine.matching.JsonAssertOp;
import com.mockboard.engine.matching.MultipartFieldOp;
import com.mockboard.engine.script.ScriptRenderService;
import com.mockboard.engine.template.TemplateRenderService;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

/** Branch invariants enforced on admin save beyond Bean Validation field constraints (D-06, D-22). */
@Component
class BranchConfigValidator {

    static final int MAX_ASSERTS = 32;
    static final int MAX_ASSERT_GROUPS = 8;
    static final int MAX_REGEX_LENGTH = 512;

    private final TemplateRenderService templateRenderService;
    private final ScriptRenderService scriptRenderService;
    private final ObjectMapper objectMapper;

    BranchConfigValidator(
            TemplateRenderService templateRenderService,
            ScriptRenderService scriptRenderService,
            ObjectMapper objectMapper) {
        this.templateRenderService = templateRenderService;
        this.scriptRenderService = scriptRenderService;
        this.objectMapper = objectMapper;
    }

    void validate(List<MockConfig.ResponseBranch> responses) {
        if (responses == null || responses.isEmpty()) {
            throw new IllegalArgumentException("At least one response branch is required");
        }
        long defaultCount = responses.stream().filter(MockConfig.ResponseBranch::isDefault).count();
        if (defaultCount != 1) {
            throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
        }
        List<ImportValidationException.ErrorEntry> assertErrors = new ArrayList<>();
        for (int i = 0; i < responses.size(); i++) {
            MockConfig.ResponseBranch branch = responses.get(i);
            if (MockConfig.BodyMode.normalize(branch.bodyMode()) == MockConfig.BodyMode.TEMPLATE
                    && branch.body() != null
                    && !branch.body().isBlank()) {
                templateRenderService.validateCompile(branch.id(), branch.body());
            }
            if (MockConfig.BodyMode.normalize(branch.bodyMode()) == MockConfig.BodyMode.SCRIPT
                    && branch.body() != null
                    && !branch.body().isBlank()) {
                scriptRenderService.validateCompile(branch.id(), branch.body());
            }
            validateFaultFields(branch);
            validateJsonAssert(i, branch, assertErrors);
            validateMultipartFields(i, branch, assertErrors);
            if (branch.headers() == null) {
                continue;
            }
            for (MockConfig.ResponseHeader header : branch.headers()) {
                if (header == null || header.name() == null) {
                    continue;
                }
                if (header.name().contains("\r") || header.name().contains("\n")) {
                    throw new IllegalArgumentException("Response header name must not contain CR or LF");
                }
            }
        }
        if (!assertErrors.isEmpty()) {
            throw new ImportValidationException(
                    "Assert validation failed",
                    ImportValidationException.CODE_ASSERT_VALIDATION,
                    assertErrors);
        }
    }

    private void validateJsonAssert(
            int branchIndex,
            MockConfig.ResponseBranch branch,
            List<ImportValidationException.ErrorEntry> errors) {
        MockConfig.BodyRule bodyRule = branch.bodyRule();
        if (bodyRule == null || bodyRule.type() != BodyMatchType.JSON_ASSERT) {
            return;
        }
        // BodyRule.value is ignored when type is JSON_ASSERT (discretion / D-02).
        if (groupsWin(bodyRule)) {
            validateAssertGroups(branchIndex, bodyRule.assertGroups(), errors);
            return;
        }
        validateFlatAsserts(branchIndex, bodyRule.asserts(), errors);
    }

    /** D-14: MULTIPART_FIELDS requires ≥1 field; indexed name/op/value checks. */
    private void validateMultipartFields(
            int branchIndex,
            MockConfig.ResponseBranch branch,
            List<ImportValidationException.ErrorEntry> errors) {
        MockConfig.BodyRule bodyRule = branch.bodyRule();
        if (bodyRule == null || bodyRule.type() != BodyMatchType.MULTIPART_FIELDS) {
            return;
        }
        String fieldsPath = "responses[" + branchIndex + "].bodyRule.multipartFields";
        List<MockConfig.MultipartFieldRule> fields = bodyRule.multipartFields();
        if (fields == null || fields.isEmpty()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            fieldsPath, "MULTIPART_FIELDS requires at least one field"));
            return;
        }
        for (int j = 0; j < fields.size(); j++) {
            validateMultipartFieldRow(fieldsPath, j, fields.get(j), errors);
        }
    }

    private void validateMultipartFieldRow(
            String fieldsPath,
            int index,
            MockConfig.MultipartFieldRule field,
            List<ImportValidationException.ErrorEntry> errors) {
        String base = fieldsPath + "[" + index + "]";
        if (field == null) {
            errors.add(new ImportValidationException.ErrorEntry(base, "field must not be null"));
            return;
        }
        if (field.name() == null || field.name().isBlank()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".name", "name must not be blank"));
        }
        if (field.op() == null) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".op", "op must not be null"));
            return;
        }
        validateMultipartFieldValue(base, field, errors);
    }

    private static void validateMultipartFieldValue(
            String base,
            MockConfig.MultipartFieldRule field,
            List<ImportValidationException.ErrorEntry> errors) {
        MultipartFieldOp op = field.op();
        boolean valueRequired =
                op == MultipartFieldOp.EQUALS
                        || op == MultipartFieldOp.CONTAINS
                        || op == MultipartFieldOp.FILENAME_EQUALS;
        if (!valueRequired) {
            return;
        }
        String value = field.value();
        if (value == null || value.isBlank()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".value", "value is required for " + op.name()));
        }
    }

    /** D-02: non-empty assertGroups takes precedence over flat asserts (engine parity). */
    private static boolean groupsWin(MockConfig.BodyRule bodyRule) {
        List<List<MockConfig.BodyAssert>> groups = bodyRule.assertGroups();
        return groups != null && !groups.isEmpty();
    }

    private void validateAssertGroups(
            int branchIndex,
            List<List<MockConfig.BodyAssert>> groups,
            List<ImportValidationException.ErrorEntry> errors) {
        String groupsPath = "responses[" + branchIndex + "].bodyRule.assertGroups";
        if (groups.size() > MAX_ASSERT_GROUPS) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            groupsPath,
                            "JSON_ASSERT allows at most " + MAX_ASSERT_GROUPS + " assert groups"));
            return;
        }
        int totalRows = 0;
        for (List<MockConfig.BodyAssert> group : groups) {
            if (group == null || group.isEmpty()) {
                errors.add(
                        new ImportValidationException.ErrorEntry(
                                groupsPath, "assert group must not be empty"));
                continue;
            }
            totalRows += group.size();
        }
        if (totalRows > MAX_ASSERTS) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            groupsPath,
                            "JSON_ASSERT allows at most " + MAX_ASSERTS + " asserts"));
            return;
        }
        for (int g = 0; g < groups.size(); g++) {
            List<MockConfig.BodyAssert> group = groups.get(g);
            if (group == null || group.isEmpty()) {
                continue;
            }
            for (int j = 0; j < group.size(); j++) {
                validateAssertRow(groupsPath, g, j, group.get(j), errors);
            }
        }
    }

    private void validateFlatAsserts(
            int branchIndex,
            List<MockConfig.BodyAssert> asserts,
            List<ImportValidationException.ErrorEntry> errors) {
        String assertsPath = "responses[" + branchIndex + "].bodyRule.asserts";
        if (asserts == null || asserts.isEmpty()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            assertsPath, "JSON_ASSERT requires at least one assert"));
            return;
        }
        if (asserts.size() > MAX_ASSERTS) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            assertsPath, "JSON_ASSERT allows at most " + MAX_ASSERTS + " asserts"));
            return;
        }
        for (int j = 0; j < asserts.size(); j++) {
            validateAssertRow(assertsPath, j, asserts.get(j), errors);
        }
    }

    private void validateAssertRow(
            String groupsPath,
            int groupIndex,
            int rowIndex,
            MockConfig.BodyAssert a,
            List<ImportValidationException.ErrorEntry> errors) {
        String base = groupsPath + "[" + groupIndex + "][" + rowIndex + "]";
        if (a == null) {
            errors.add(new ImportValidationException.ErrorEntry(base, "assert must not be null"));
            return;
        }
        if (a.path() == null || a.path().isBlank()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".path", "path must not be blank"));
        }
        if (a.op() == null) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".op", "op must not be null"));
            return;
        }
        validateAssertValue(base, a, errors);
    }

    private void validateAssertRow(
            String assertsPath,
            int index,
            MockConfig.BodyAssert a,
            List<ImportValidationException.ErrorEntry> errors) {
        String base = assertsPath + "[" + index + "]";
        if (a == null) {
            errors.add(new ImportValidationException.ErrorEntry(base, "assert must not be null"));
            return;
        }
        if (a.path() == null || a.path().isBlank()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".path", "path must not be blank"));
        }
        if (a.op() == null) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".op", "op must not be null"));
            return;
        }
        validateAssertValue(base, a, errors);
    }

    private void validateAssertValue(
            String base, MockConfig.BodyAssert a, List<ImportValidationException.ErrorEntry> errors) {
        JsonAssertOp op = a.op();
        boolean valueRequired =
                op == JsonAssertOp.EQ || op == JsonAssertOp.CONTAINS || op == JsonAssertOp.REGEX;
        if (!valueRequired) {
            return;
        }
        String value = a.value();
        if (value == null || value.isBlank()) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".value", "value is required for " + op.name()));
            return;
        }
        if (op == JsonAssertOp.EQ) {
            try {
                objectMapper.readTree(value);
            } catch (JacksonException ex) {
                errors.add(
                        new ImportValidationException.ErrorEntry(
                                base + ".value", "EQ value must be valid JSON text"));
            }
        }
        if (op == JsonAssertOp.REGEX && value.length() > MAX_REGEX_LENGTH) {
            errors.add(
                    new ImportValidationException.ErrorEntry(
                            base + ".value",
                            "REGEX pattern must be at most " + MAX_REGEX_LENGTH + " characters"));
        }
    }

    private static void validateFaultFields(MockConfig.ResponseBranch branch) {
        MockConfig.FaultMode faultMode = branch.faultMode();
        if (faultMode == null) {
            if (branch.timeoutStyle() != null || branch.malformedPreset() != null) {
                throw new IllegalArgumentException(
                        "timeoutStyle and malformedPreset require faultMode");
            }
            return;
        }
        switch (faultMode) {
            case TIMEOUT -> {
                if (branch.timeoutStyle() == null || branch.delayMs() == null) {
                    throw new IllegalArgumentException(
                            "timeout requires timeoutStyle and delayMs");
                }
                if (branch.malformedPreset() != null) {
                    throw new IllegalArgumentException(
                            "timeout must not set malformedPreset");
                }
            }
            case CONNECTION_RESET -> {
                if (branch.timeoutStyle() != null || branch.malformedPreset() != null) {
                    throw new IllegalArgumentException(
                            "connection_reset must not set timeoutStyle or malformedPreset");
                }
            }
            case MALFORMED -> {
                if (branch.malformedPreset() == null) {
                    throw new IllegalArgumentException("malformed requires malformedPreset");
                }
                if (branch.timeoutStyle() != null) {
                    throw new IllegalArgumentException("malformed must not set timeoutStyle");
                }
            }
        }
    }
}
