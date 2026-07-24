package com.mockboard.admin.openapi;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Unit stubs for {@code OpenApiOperationMapper} (OAS-02 / D-09..D-12).
 * Unskip when mapper lands (Wave 2–3).
 */
class OpenApiOperationMapperTest {

    @Test
    @Disabled("Wave 0 stub — one branch per response status; 2xx prefer 200 as default")
    void oneBranchPerStatusPrefer200Default() {
    }

    @Test
    @Disabled("Wave 0 stub — bodyMode always STATIC (D-11)")
    void bodyModeStatic() {
    }

    @Test
    @Disabled("Wave 0 stub — path params retained as {id} (D-12); ignore servers (D-07)")
    void pathParamsBraceFormIgnoreServers() {
    }

    @Test
    @Disabled("Wave 0 stub — untagged ops map to 未分组 grouping key (D-06)")
    void untaggedMapsToUngrouped() {
    }
}
