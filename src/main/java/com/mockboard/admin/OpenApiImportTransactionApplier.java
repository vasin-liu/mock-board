package com.mockboard.admin;

import com.mockboard.admin.dto.openapi.OpenApiConflictAction;
import com.mockboard.admin.dto.openapi.OpenApiImportRequest;
import com.mockboard.admin.dto.openapi.OpenApiImportResult;
import com.mockboard.admin.dto.openapi.OpenApiSelection;
import com.mockboard.admin.openapi.OpenApiDocumentGate;
import com.mockboard.admin.openapi.OpenApiOperationMapper;
import com.mockboard.admin.openapi.SchemaExampleGenerator;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.repository.MockEndpointRepository;
import io.swagger.v3.oas.models.OpenAPI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional OpenAPI import apply (D-13–D-16). Called from {@link OpenApiImportService} so
 * {@code @Transactional} is not defeated by self-invocation; rebuild stays outside this bean
 * (D-21).
 */
@Component
class OpenApiImportTransactionApplier {

    private final OpenApiDocumentGate documentGate;
    private final MockEndpointRepository endpointRepository;
    private final BranchConfigValidator branchConfigValidator;
    private final OpenApiOperationMapper operationMapper;

    OpenApiImportTransactionApplier(
            OpenApiDocumentGate documentGate,
            MockEndpointRepository endpointRepository,
            BranchConfigValidator branchConfigValidator) {
        this.documentGate = Objects.requireNonNull(documentGate, "documentGate");
        this.endpointRepository = Objects.requireNonNull(endpointRepository, "endpointRepository");
        this.branchConfigValidator =
                Objects.requireNonNull(branchConfigValidator, "branchConfigValidator");
        this.operationMapper = new OpenApiOperationMapper(new SchemaExampleGenerator());
    }

    @Transactional
    OpenApiImportResult apply(OpenApiImportRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.selections() == null) {
            throw new ImportValidationException(
                    "selections is required",
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "selections", "must not be null")));
        }

        OpenAPI openAPI = documentGate.parse(request.content());
        Map<String, OpenApiOperationMapper.DraftEndpoint> draftsByKey = indexDrafts(openAPI);

        List<SelectedDraft> selected = resolveSelected(request.selections(), draftsByKey);
        validateAll(selected);

        int created = 0;
        int overwritten = 0;
        int skipped = 0;

        for (SelectedDraft item : selected) {
            OpenApiOperationMapper.DraftEndpoint draft = item.draft();
            List<MockEndpoint> existing =
                    endpointRepository.findAllByMethodAndPath(draft.method(), draft.path());

            if (!existing.isEmpty()) {
                OpenApiConflictAction action =
                        item.action() != null ? item.action() : OpenApiConflictAction.SKIP;
                switch (action) {
                    case SKIP -> skipped++;
                    case OVERWRITE -> {
                        if (existing.size() > 1) {
                            throw new ImportValidationException(
                                    "Multiple endpoints share method+path "
                                            + draft.method()
                                            + " "
                                            + draft.path()
                                            + "; refuse OVERWRITE of a single sibling",
                                    ImportValidationException.CODE_OAS_VALIDATION,
                                    List.of(
                                            new ImportValidationException.ErrorEntry(
                                                    "selections",
                                                    "duplicate method+path locals ("
                                                            + existing.size()
                                                            + "); resolve manually before OVERWRITE")));
                        }
                        MockEndpoint endpoint = existing.getFirst();
                        applyFields(endpoint, draft);
                        endpointRepository.save(endpoint);
                        overwritten++;
                    }
                }
            } else {
                MockEndpoint endpoint = new MockEndpoint();
                endpoint.setId(UUID.randomUUID());
                endpoint.markNewForImport();
                applyFields(endpoint, draft);
                endpointRepository.save(endpoint);
                created++;
            }
        }

        return new OpenApiImportResult(created, overwritten, skipped);
    }

    private Map<String, OpenApiOperationMapper.DraftEndpoint> indexDrafts(OpenAPI openAPI) {
        Map<String, OpenApiOperationMapper.DraftEndpoint> byKey = new HashMap<>();
        for (OpenApiOperationMapper.DraftEndpoint draft : operationMapper.mapAll(openAPI)) {
            byKey.put(selectionKey(draft.method(), draft.path()), draft);
        }
        return byKey;
    }

    private static List<SelectedDraft> resolveSelected(
            List<OpenApiSelection> selections,
            Map<String, OpenApiOperationMapper.DraftEndpoint> draftsByKey) {
        java.util.ArrayList<SelectedDraft> selected = new java.util.ArrayList<>();
        for (int i = 0; i < selections.size(); i++) {
            OpenApiSelection selection = selections.get(i);
            if (selection == null || !selection.selected()) {
                continue;
            }
            String key = selection.key();
            if (key == null || key.isBlank()) {
                throw new ImportValidationException(
                        "selection key is required",
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        "selections[" + i + "].key", "must not be blank")));
            }
            OpenApiOperationMapper.DraftEndpoint draft = draftsByKey.get(key);
            if (draft == null) {
                throw new ImportValidationException(
                        "Unknown selection key: " + key,
                        ImportValidationException.CODE_OAS_VALIDATION,
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        "selections[" + i + "].key",
                                        "no matching operation for key " + key)));
            }
            selected.add(new SelectedDraft(draft, selection.action()));
        }
        return List.copyOf(selected);
    }

    private void validateAll(List<SelectedDraft> selected) {
        for (int i = 0; i < selected.size(); i++) {
            OpenApiOperationMapper.DraftEndpoint draft = selected.get(i).draft();
            String pathPrefix = "selections[" + i + "]";
            try {
                String normalized = PathNormalizer.normalize(draft.path());
                PathPatternClassifier.validate(normalized);
                MockConfig config =
                        MockConfig.ensureResponses(
                                draft.config() != null ? draft.config() : new MockConfig(null));
                branchConfigValidator.validate(config.responses());
            } catch (IllegalArgumentException ex) {
                throw new ImportValidationException(
                        ex.getMessage(),
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        pathPrefix, ex.getMessage())));
            }
        }
    }

    private static void applyFields(
            MockEndpoint target, OpenApiOperationMapper.DraftEndpoint draft) {
        String normalizedPath = PathNormalizer.normalize(draft.path());
        target.setMethod(draft.method());
        target.setPath(normalizedPath);
        target.setPriority(5);
        target.setEnabled(true);
        MockConfig config =
                MockConfig.ensureResponses(
                        draft.config() != null ? draft.config() : new MockConfig(null));
        target.setConfig(config);
        target.setUpdatedBy("openapi-import");
    }

    private static String selectionKey(String method, String path) {
        String m = method == null ? "" : method.trim().toUpperCase();
        return m + " " + PathNormalizer.normalize(path);
    }

    private record SelectedDraft(
            OpenApiOperationMapper.DraftEndpoint draft, OpenApiConflictAction action) {}
}
