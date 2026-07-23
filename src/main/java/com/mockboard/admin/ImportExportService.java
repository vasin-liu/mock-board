package com.mockboard.admin;

import com.mockboard.admin.dto.imex.ConflictAction;
import com.mockboard.admin.dto.imex.ConflictItem;
import com.mockboard.admin.dto.imex.ConflictType;
import com.mockboard.admin.dto.imex.ConfigPackageDocument;
import com.mockboard.admin.dto.imex.ExportRequest;
import com.mockboard.admin.dto.imex.ImportRequest;
import com.mockboard.admin.dto.imex.ImportResult;
import com.mockboard.admin.dto.imex.PackageEndpoint;
import com.mockboard.admin.dto.imex.PackageSettings;
import com.mockboard.admin.dto.imex.PreviewRequest;
import com.mockboard.admin.dto.imex.PreviewResponse;
import com.mockboard.domain.GlobalSettings;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Config package export, read-only import preview, and transactional import commit (IMEX-01–05).
 */
@Service
public class ImportExportService {

    private final MockEndpointRepository endpointRepository;
    private final GlobalSettingsService globalSettingsService;
    private final ImexProperties imexProperties;
    private final BranchConfigValidator branchConfigValidator;
    private final ObjectMapper objectMapper;
    private final ImportTransactionApplier importTransactionApplier;
    private final RouteRegistry routeRegistry;

    public ImportExportService(
            MockEndpointRepository endpointRepository,
            GlobalSettingsService globalSettingsService,
            ImexProperties imexProperties,
            BranchConfigValidator branchConfigValidator,
            ObjectMapper objectMapper,
            ImportTransactionApplier importTransactionApplier,
            RouteRegistry routeRegistry) {
        this.endpointRepository = endpointRepository;
        this.globalSettingsService = globalSettingsService;
        this.imexProperties = imexProperties;
        this.branchConfigValidator = branchConfigValidator;
        this.objectMapper = objectMapper;
        this.importTransactionApplier = importTransactionApplier;
        this.routeRegistry = routeRegistry;
    }

    /**
     * Builds a versioned config package from all or selected endpoints, optionally including
     * global settings and optionally anonymizing endpoint/branch IDs.
     */
    public ConfigPackageDocument exportPackage(ExportRequest request) {
        ExportRequest req = request != null ? request : new ExportRequest(null, null, null);
        boolean includeSettings = req.includeSettings() == null || Boolean.TRUE.equals(req.includeSettings());
        boolean anonymize = Boolean.TRUE.equals(req.anonymize());

        List<MockEndpoint> entities = loadEndpoints(req.endpointIds());
        List<PackageEndpoint> endpoints =
                entities.stream().map(e -> toPackageEndpoint(e, anonymize)).toList();

        PackageSettings settings = null;
        if (includeSettings) {
            GlobalSettings current = globalSettingsService.getOrDefault();
            settings =
                    new PackageSettings(
                            current.getFallbackStatus(),
                            current.getFallbackBody(),
                            current.getFallbackContentType());
        }

        return new ConfigPackageDocument(
                ConfigPackageDocument.CURRENT_SCHEMA_VERSION, Instant.now(), endpoints, settings);
    }

    /**
     * Validates package size/schemaVersion and detects ID then method+path conflicts. Never writes
     * to the repository (D-05–D-07, IMEX-03, IMEX-04).
     */
    public PreviewResponse previewPackage(PreviewRequest request) {
        if (request == null || request.document() == null) {
            throw new ImportValidationException(
                    "document is required",
                    List.of(new ImportValidationException.ErrorEntry("document", "must not be null")));
        }

        ConfigPackageDocument document = request.document();
        enforceMaxBytes(document);
        enforceSchemaVersion(document);
        lightValidateEndpoints(document);

        List<MockEndpoint> existing = endpointRepository.findAll();
        Map<UUID, MockEndpoint> byId = new HashMap<>();
        Map<String, MockEndpoint> byMethodPath = new HashMap<>();
        for (MockEndpoint local : existing) {
            byId.put(local.getId(), local);
            byMethodPath.putIfAbsent(methodPathKey(local.getMethod(), local.getPath()), local);
        }

        List<ConflictItem> conflicts = new ArrayList<>();
        List<PackageEndpoint> incoming =
                document.endpoints() == null ? List.of() : document.endpoints();
        for (PackageEndpoint in : incoming) {
            if (in == null) {
                continue;
            }
            String normalizedPath = PathNormalizer.normalize(in.path());
            if (in.id() != null && byId.containsKey(in.id())) {
                MockEndpoint local = byId.get(in.id());
                conflicts.add(
                        new ConflictItem(
                                ConflictType.ID,
                                in.method(),
                                normalizedPath,
                                local.getId(),
                                in.id(),
                                ConflictAction.OVERWRITE,
                                local.getId().toString()));
            } else if (byMethodPath.containsKey(methodPathKey(in.method(), normalizedPath))) {
                MockEndpoint local = byMethodPath.get(methodPathKey(in.method(), normalizedPath));
                conflicts.add(
                        new ConflictItem(
                                ConflictType.PATH_METHOD,
                                in.method(),
                                normalizedPath,
                                local.getId(),
                                in.id(),
                                ConflictAction.OVERWRITE,
                                local.getId().toString()));
            }
        }

        return new PreviewResponse(conflicts, existing.size());
    }

    /**
     * Applies MERGE/REPLACE inside a transaction, then rebuilds LIVE routing once after commit
     * (D-05–D-11, D-17, IMEX-02/03/05).
     */
    public ImportResult importPackage(ImportRequest request) {
        ImportResult result = importTransactionApplier.apply(request);
        routeRegistry.rebuild();
        return result;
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

    private void lightValidateEndpoints(ConfigPackageDocument document) {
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
                if (ep.config() != null && ep.config().responses() != null) {
                    branchConfigValidator.validate(ep.config().responses());
                }
            } catch (IllegalArgumentException ex) {
                throw new ImportValidationException(
                        ex.getMessage(),
                        List.of(
                                new ImportValidationException.ErrorEntry(
                                        pathPrefix, ex.getMessage())));
            }
        }
    }

    private static String methodPathKey(String method, String path) {
        String m = method == null ? "" : method.trim().toUpperCase();
        return m + " " + PathNormalizer.normalize(path);
    }

    private List<MockEndpoint> loadEndpoints(List<UUID> endpointIds) {
        if (endpointIds == null || endpointIds.isEmpty()) {
            return endpointRepository.findAll();
        }
        Set<UUID> wanted = new HashSet<>(endpointIds);
        return endpointRepository.findAllById(wanted).stream()
                .filter(e -> wanted.contains(e.getId()))
                .toList();
    }

    private static PackageEndpoint toPackageEndpoint(MockEndpoint entity, boolean anonymize) {
        UUID id = anonymize ? UUID.randomUUID() : entity.getId();
        MockConfig config = anonymize ? anonymizeConfig(entity.getConfig()) : entity.getConfig();
        return new PackageEndpoint(
                id, entity.getMethod(), entity.getPath(), entity.getPriority(), entity.isEnabled(), config);
    }

    private static MockConfig anonymizeConfig(MockConfig config) {
        if (config == null) {
            return null;
        }
        if (config.responses() == null || config.responses().isEmpty()) {
            return config;
        }
        List<MockConfig.ResponseBranch> branches =
                config.responses().stream().map(ImportExportService::anonymizeBranch).toList();
        return new MockConfig(
                config.description(),
                branches,
                config.body(),
                config.contentType(),
                config.queryRules(),
                config.headerRules(),
                config.bodyRule());
    }

    private static MockConfig.ResponseBranch anonymizeBranch(MockConfig.ResponseBranch branch) {
        return new MockConfig.ResponseBranch(
                UUID.randomUUID().toString(),
                branch.name(),
                branch.enabled(),
                branch.description(),
                branch.isDefault(),
                branch.queryRules(),
                branch.headerRules(),
                branch.bodyRule(),
                branch.statusCode(),
                branch.contentType(),
                branch.headers(),
                branch.bodyMode(),
                branch.body(),
                branch.delayMs(),
                branch.faultMode(),
                branch.timeoutStyle(),
                branch.malformedPreset());
    }
}
