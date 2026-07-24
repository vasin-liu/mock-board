package com.mockboard.admin.openapi;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Unit stubs for {@code SchemaExampleGenerator} (OAS-02 / RESEARCH schema→placeholder rules).
 * Unskip in Wave 2–3 when generator lands.
 */
class SchemaExampleGeneratorTest {

    @Test
    @Disabled("Wave 0 stub — implement prefersExample in 12-03")
    void prefersExample() {
        // MediaType.example → examples → Schema.example → generate
    }

    @Test
    @Disabled("Wave 0 stub — cycle detection for $ref loops")
    void cycleYieldsStablePlaceholder() {
    }

    @Test
    @Disabled("Wave 0 stub — max depth truncation")
    void depthLimitStopsNesting() {
    }

    @Test
    @Disabled("Wave 0 stub — object/array/additionalProperties deterministic")
    void objectArrayAdditionalPropertiesDeterministic() {
    }
}
