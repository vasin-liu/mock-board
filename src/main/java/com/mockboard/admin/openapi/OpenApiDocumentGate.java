package com.mockboard.admin.openapi;

import com.mockboard.admin.ImexProperties;
import io.swagger.v3.oas.models.OpenAPI;
import org.springframework.stereotype.Component;

/**
 * Version / size gate before OpenAPIParser (D-18, D-19, D-20). Stub — implemented in 12-02 GREEN.
 */
@Component
public class OpenApiDocumentGate {

    public OpenApiDocumentGate(ImexProperties imexProperties) {
        // RED stub
    }

    /**
     * Validate raw OpenAPI text and return the parsed model.
     *
     * @throws com.mockboard.admin.ImportValidationException on size/version/parse failure
     */
    public OpenAPI parse(String content) {
        throw new UnsupportedOperationException("OpenApiDocumentGate not implemented");
    }
}
