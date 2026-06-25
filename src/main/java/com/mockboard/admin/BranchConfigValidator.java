package com.mockboard.admin;

import com.mockboard.domain.MockConfig;

import java.util.List;

/** Branch invariants enforced on admin save beyond Bean Validation field constraints (D-06, D-22). */
class BranchConfigValidator {

    private BranchConfigValidator() {}

    static void validate(List<MockConfig.ResponseBranch> responses) {
        if (responses == null || responses.isEmpty()) {
            throw new IllegalArgumentException("At least one response branch is required");
        }
        long defaultCount = responses.stream().filter(MockConfig.ResponseBranch::isDefault).count();
        if (defaultCount != 1) {
            throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
        }
        for (MockConfig.ResponseBranch branch : responses) {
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
}
