package com.mockboard.admin;

import com.mockboard.domain.MockConfig;
import com.mockboard.engine.script.ScriptRenderService;
import com.mockboard.engine.template.TemplateRenderService;
import org.springframework.stereotype.Component;

import java.util.List;

/** Branch invariants enforced on admin save beyond Bean Validation field constraints (D-06, D-22). */
@Component
class BranchConfigValidator {

    private final TemplateRenderService templateRenderService;
    private final ScriptRenderService scriptRenderService;

    BranchConfigValidator(
            TemplateRenderService templateRenderService, ScriptRenderService scriptRenderService) {
        this.templateRenderService = templateRenderService;
        this.scriptRenderService = scriptRenderService;
    }

    void validate(List<MockConfig.ResponseBranch> responses) {
        if (responses == null || responses.isEmpty()) {
            throw new IllegalArgumentException("At least one response branch is required");
        }
        long defaultCount = responses.stream().filter(MockConfig.ResponseBranch::isDefault).count();
        if (defaultCount != 1) {
            throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
        }
        for (MockConfig.ResponseBranch branch : responses) {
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
