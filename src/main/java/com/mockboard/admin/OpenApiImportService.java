package com.mockboard.admin;

import com.mockboard.admin.dto.openapi.OpenApiConflictAction;
import com.mockboard.admin.dto.openapi.OpenApiOperationPreview;
import com.mockboard.admin.dto.openapi.OpenApiPreviewRequest;
import com.mockboard.admin.dto.openapi.OpenApiPreviewResponse;
import com.mockboard.admin.dto.openapi.OpenApiWarningItem;
import com.mockboard.admin.openapi.OpenApiDocumentGate;
import com.mockboard.admin.openapi.OpenApiOperationMapper;
import com.mockboard.admin.openapi.OpenApiUnsupportedScanner;
import com.mockboard.admin.openapi.SchemaExampleGenerator;
import com.mockboard.domain.MockConfig.ResponseBranch;
import com.mockboard.repository.MockEndpointRepository;
import io.swagger.v3.oas.models.OpenAPI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * OpenAPI preview orchestration: gate → unsupported warnings → map HTTP ops → conflict annotate.
 * Never writes endpoints (D-02). Import commit lands in 12-05.
 */
@Service
public class OpenApiImportService {

    private final OpenApiDocumentGate documentGate;
    private final MockEndpointRepository endpointRepository;
    private final OpenApiOperationMapper operationMapper;
    private final OpenApiUnsupportedScanner unsupportedScanner;

    public OpenApiImportService(
            OpenApiDocumentGate documentGate, MockEndpointRepository endpointRepository) {
        this.documentGate = Objects.requireNonNull(documentGate, "documentGate");
        this.endpointRepository = Objects.requireNonNull(endpointRepository, "endpointRepository");
        this.operationMapper = new OpenApiOperationMapper(new SchemaExampleGenerator());
        this.unsupportedScanner = new OpenApiUnsupportedScanner();
    }

    /**
     * Parse OAS 3.x content into selectable operation rows with exists/defaultAction annotation.
     * Does not call {@link MockEndpointRepository#save}.
     */
    public OpenApiPreviewResponse preview(OpenApiPreviewRequest request) {
        Objects.requireNonNull(request, "request");
        OpenAPI openAPI = documentGate.parse(request.content());
        List<OpenApiWarningItem> warnings = unsupportedScanner.scan(openAPI);
        List<OpenApiOperationMapper.DraftEndpoint> drafts = operationMapper.mapAll(openAPI);

        List<OpenApiOperationPreview> operations = new ArrayList<>(drafts.size());
        for (OpenApiOperationMapper.DraftEndpoint draft : drafts) {
            boolean exists =
                    endpointRepository.findByMethodAndPath(draft.method(), draft.path()).isPresent();
            OpenApiConflictAction defaultAction = exists ? OpenApiConflictAction.SKIP : null;
            String key = draft.method() + " " + draft.path();
            operations.add(
                    new OpenApiOperationPreview(
                            key,
                            draft.method(),
                            draft.path(),
                            draft.operationId(),
                            draft.tags(),
                            statusCodesOf(draft),
                            exists,
                            defaultAction));
        }
        return new OpenApiPreviewResponse(List.copyOf(operations), warnings);
    }

    private static List<String> statusCodesOf(OpenApiOperationMapper.DraftEndpoint draft) {
        if (draft.config() == null || draft.config().responses() == null) {
            return List.of();
        }
        List<String> codes = new ArrayList<>();
        for (ResponseBranch branch : draft.config().responses()) {
            if (branch.statusCode() != null) {
                codes.add(String.valueOf(branch.statusCode()));
            }
        }
        return List.copyOf(codes);
    }
}
