package com.mockboard.admin;

import com.mockboard.admin.dto.openapi.OpenApiPreviewRequest;
import com.mockboard.admin.dto.openapi.OpenApiPreviewResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin API for OpenAPI 3.x parse preview (and import in 12-05). Preview is read-only (D-02).
 */
@RestController
@RequestMapping("/api/openapi")
@Tag(name = "OpenAPI import", description = "Parse OpenAPI 3.x and batch-create Mock endpoint drafts")
public class OpenApiImportController {

    private final OpenApiImportService service;

    public OpenApiImportController(OpenApiImportService service) {
        this.service = service;
    }

    @PostMapping("/preview")
    public OpenApiPreviewResponse preview(@Valid @RequestBody OpenApiPreviewRequest request) {
        return service.preview(request);
    }
}
