package com.mockboard.admin.openapi;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Unit stubs for OpenAPI document gate (OAS-01 / D-18 / D-19 / D-20).
 *
 * <p><b>SSRF spike (RESEARCH A1):</b> {@code readContents} must not network on external
 * {@code $ref} — prove in Wave 0 spike / harden in 12-02/12-04.
 */
class OpenApiDocumentGateTest {

    @Test
    @Disabled("Wave 0 stub — reject swagger: 2.0 before parser conversion (D-19)")
    void rejectSwagger2() {
    }

    @Test
    @Disabled("Wave 0 stub — reject missing/non-3.x openapi field (D-18)")
    void rejectNonOpenApi3() {
    }

    @Test
    @Disabled("Wave 0 stub — enforce ImexProperties.maxBytes (D-20)")
    void rejectPayloadTooLarge() {
    }

    /**
     * RESEARCH A1: ParseOptions + readContents must not fetch remote URLs for external $ref.
     * Harden resolver in 12-02/12-04; keep this method name as the Nyquist target.
     */
    @Test
    @Disabled("Wave 0 SSRF spike — readContents must not network on external $ref (RESEARCH A1)")
    void readContentsMustNotNetworkOnExternalRef() {
    }
}
