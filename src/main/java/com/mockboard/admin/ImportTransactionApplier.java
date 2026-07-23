package com.mockboard.admin;

import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.admin.dto.imex.ConflictAction;
import com.mockboard.admin.dto.imex.ConfigPackageDocument;
import com.mockboard.admin.dto.imex.ImportRequest;
import com.mockboard.admin.dto.imex.ImportResult;
import com.mockboard.admin.dto.imex.PackageEndpoint;
import com.mockboard.admin.dto.imex.PackageSettings;
import com.mockboard.admin.dto.imex.Resolution;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.repository.MockEndpointRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional import apply (D-10). Called from {@link ImportExportService#importPackage} so
 * {@code @Transactional} is not defeated by self-invocation; rebuild stays outside this bean.
 */
@Component
class ImportTransactionApplier {

    private final MockEndpointRepository endpointRepository;
    private final GlobalSettingsService globalSettingsService;
    private final ImexProperties imexProperties;
    private final BranchConfigValidator branchConfigValidator;
    private final ObjectMapper objectMapper;

    ImportTransactionApplier(
            MockEndpointRepository endpointRepository,
            GlobalSettingsService globalSettingsService,
            ImexProperties imexProperties,
            BranchConfigValidator branchConfigValidator,
            ObjectMapper objectMapper) {
        this.endpointRepository = endpointRepository;
        this.globalSettingsService = globalSettingsService;
        this.imexProperties = imexProperties;
        this.branchConfigValidator = branchConfigValidator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    ImportResult apply(ImportRequest request) {
        if (request == null || request.document() == null) {
            throw new ImportValidationException(
                    "document is required",
                    List.of(new ImportValidationException.ErrorEntry("document", "must not be null")));
        }
        if (request.strategy() == null) {
            throw new ImportValidationException(
                    "strategy is required",
                    List.of(new ImportValidationException.ErrorEntry("strategy", "must not be null")));
        }

        ConfigPackageDocument document = request.document();
        enforceMaxBytes(document);
        enforceSchemaVersion(document);
        validateAllEndpoints(document);
        enforceSettingsPresence(request.importSettings(), document.settings());

        return switch (request.strategy()) {
            case MERGE -> applyMerge(document, request.resolutions(), request.importSettings());
            case REPLACE -> applyReplace(document, request.importSettings());
        };
    }

    private ImportResult applyMerge(
            ConfigPackageDocument document, List<Resolution> resolutions, boolean importSettings) {
        Map<String, ConflictAction> resolutionByKey = toResolutionMap(resolutions);

        List<MockEndpoint> existing = endpointRepository.findAll();
        Map<UUID, MockEndpoint> byId = new HashMap<>();
        Map<String, MockEndpoint> byMethodPath = new HashMap<>();
        for (MockEndpoint local : existing) {
            byId.put(local.getId(), local);
            byMethodPath.putIfAbsent(methodPathKey(local.getMethod(), local.getPath()), local);
        }

        int created = 0;
        int overwritten = 0;
        int skipped = 0;
        int createdFromConflict = 0;

        List<PackageEndpoint> incoming =
                document.endpoints() == null ? List.of() : document.endpoints();
        for (PackageEndpoint in : incoming) {
            if (in == null) {
                continue;
            }
            String normalizedPath = PathNormalizer.normalize(in.path());
            String mpKey = methodPathKey(in.method(), normalizedPath);

            MockEndpoint conflictLocal = null;
            if (in.id() != null && byId.containsKey(in.id())) {
                conflictLocal = byId.get(in.id());
            } else if (byMethodPath.containsKey(mpKey)) {
                conflictLocal = byMethodPath.get(mpKey);
            }

            if (conflictLocal != null) {
                ConflictAction action =
                        resolutionByKey.getOrDefault(
                                conflictLocal.getId().toString(), ConflictAction.OVERWRITE);
                switch (action) {
                    case SKIP -> skipped++;
                    case OVERWRITE -> {
                        applyFields(conflictLocal, in, normalizedPath);
                        endpointRepository.save(conflictLocal);
                        byId.put(conflictLocal.getId(), conflictLocal);
                        byMethodPath.put(mpKey, conflictLocal);
                        overwritten++;
                    }
                    case CREATE -> {
                        MockEndpoint inserted = insertNew(in, normalizedPath, UUID.randomUUID());
                        byId.put(inserted.getId(), inserted);
                        byMethodPath.putIfAbsent(mpKey, inserted);
                        createdFromConflict++;
                    }
                }
            } else {
                UUID id =
                        in.id() != null && !byId.containsKey(in.id())
                                ? in.id()
                                : UUID.randomUUID();
                MockEndpoint inserted = insertNew(in, normalizedPath, id);
                byId.put(inserted.getId(), inserted);
                byMethodPath.put(mpKey, inserted);
                created++;
            }
        }

        boolean settingsImported = maybeImportSettings(importSettings, document.settings());
        return new ImportResult(created, overwritten, skipped, createdFromConflict, settingsImported);
    }

    private ImportResult applyReplace(ConfigPackageDocument document, boolean importSettings) {
        endpointRepository.deleteAllInBatch();
        endpointRepository.flush();

        int created = 0;
        List<PackageEndpoint> incoming =
                document.endpoints() == null ? List.of() : document.endpoints();
        for (PackageEndpoint in : incoming) {
            if (in == null) {
                continue;
            }
            String normalizedPath = PathNormalizer.normalize(in.path());
            UUID id = in.id() != null ? in.id() : UUID.randomUUID();
            insertNew(in, normalizedPath, id);
            created++;
        }

        boolean settingsImported = maybeImportSettings(importSettings, document.settings());
        return new ImportResult(created, 0, 0, 0, settingsImported);
    }

    private MockEndpoint insertNew(PackageEndpoint in, String normalizedPath, UUID id) {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setId(id);
        endpoint.markNewForImport();
        applyFields(endpoint, in, normalizedPath);
        return endpointRepository.save(endpoint);
    }

    private static void applyFields(MockEndpoint target, PackageEndpoint in, String normalizedPath) {
        target.setMethod(in.method() == null ? null : in.method().trim().toUpperCase());
        target.setPath(normalizedPath);
        target.setPriority(in.priority() != null ? in.priority() : 5);
        target.setEnabled(in.enabled() != null ? in.enabled() : true);
        MockConfig config =
                MockConfig.ensureResponses(in.config() != null ? in.config() : new MockConfig(null));
        target.setConfig(config);
        target.setUpdatedBy("import");
    }

    private boolean maybeImportSettings(boolean importSettings, PackageSettings settings) {
        if (!importSettings) {
            return false;
        }
        globalSettingsService.upsertWithoutRebuild(
                new UpdateGlobalSettingsRequest(
                        settings.fallbackStatus(),
                        settings.fallbackBody(),
                        settings.fallbackContentType()));
        return true;
    }

    private static void enforceSettingsPresence(boolean importSettings, PackageSettings settings) {
        if (importSettings && settings == null) {
            throw new ImportValidationException(
                    "settings required when importSettings is true",
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "settings", "must not be null when importSettings=true")));
        }
    }

    private void enforceMaxBytes(ConfigPackageDocument document) {
        byte[] bytes = objectMapper.writeValueAsBytes(document);
        if (bytes.length > imexProperties.getMaxBytes()) {
            throw new ImportValidationException(
                    "Package exceeds max size of " + imexProperties.getMaxBytes() + " bytes",
                    ImportValidationException.CODE_PAYLOAD_TOO_LARGE,
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "document",
                                    "payload size "
                                            + bytes.length
                                            + " exceeds maxBytes "
                                            + imexProperties.getMaxBytes())));
        }
    }

    private static void enforceSchemaVersion(ConfigPackageDocument document) {
        if (document.schemaVersion() != ConfigPackageDocument.CURRENT_SCHEMA_VERSION) {
            throw new ImportValidationException(
                    "Unsupported schemaVersion: " + document.schemaVersion(),
                    List.of(
                            new ImportValidationException.ErrorEntry(
                                    "schemaVersion",
                                    "must be " + ConfigPackageDocument.CURRENT_SCHEMA_VERSION)));
        }
    }

    private void validateAllEndpoints(ConfigPackageDocument document) {
        List<PackageEndpoint> endpoints =
                document.endpoints() == null ? List.of() : document.endpoints();
        for (int i = 0; i < endpoints.size(); i++) {
            PackageEndpoint ep = endpoints.get(i);
            if (ep == null) {
                continue;
            }
            String pathPrefix = "endpoints[" + i + "]";
            try {
                String normalized = PathNormalizer.normalize(ep.path());
                PathPatternClassifier.validate(normalized);
                MockConfig config =
                        MockConfig.ensureResponses(
                                ep.config() != null ? ep.config() : new MockConfig(null));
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

    private static Map<String, ConflictAction> toResolutionMap(List<Resolution> resolutions) {
        Map<String, ConflictAction> map = new HashMap<>();
        if (resolutions == null) {
            return map;
        }
        for (Resolution resolution : resolutions) {
            if (resolution == null || resolution.conflictKey() == null) {
                continue;
            }
            map.put(resolution.conflictKey(), resolution.action());
        }
        return map;
    }

    private static String methodPathKey(String method, String path) {
        String m = method == null ? "" : method.trim().toUpperCase();
        return m + " " + PathNormalizer.normalize(path);
    }
}
