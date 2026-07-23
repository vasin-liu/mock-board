package com.mockboard.admin;

import com.mockboard.admin.dto.imex.ConfigPackageDocument;
import com.mockboard.admin.dto.imex.ExportRequest;
import com.mockboard.admin.dto.imex.PreviewRequest;
import com.mockboard.admin.dto.imex.PreviewResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Admin API for versioned Mock config package export and import preview (IMEX-01 / IMEX-03).
 * Import commit lands in a later plan.
 */
@RestController
@RequestMapping("/api/import-export")
@Tag(name = "Import / export", description = "Versioned Mock config package export, preview, and import")
public class ImportExportController {

    private static final DateTimeFormatter EXPORT_FILENAME_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final ImportExportService service;

    public ImportExportController(ImportExportService service) {
        this.service = service;
    }

    @PostMapping("/export")
    public ResponseEntity<ConfigPackageDocument> export(@Valid @RequestBody ExportRequest request) {
        ConfigPackageDocument document = service.exportPackage(request);
        String filename =
                "mock-board-export-"
                        + LocalDateTime.now().format(EXPORT_FILENAME_TS)
                        + ".json";
        ContentDisposition disposition = ContentDisposition.attachment().filename(filename).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(document);
    }

    @PostMapping("/preview")
    public PreviewResponse preview(@Valid @RequestBody PreviewRequest request) {
        return service.previewPackage(request);
    }
}
