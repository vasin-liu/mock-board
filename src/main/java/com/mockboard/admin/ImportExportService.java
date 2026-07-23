package com.mockboard.admin;

import com.mockboard.admin.dto.imex.ConfigPackageDocument;
import com.mockboard.admin.dto.imex.ExportRequest;
import com.mockboard.admin.dto.imex.PackageEndpoint;
import com.mockboard.admin.dto.imex.PackageSettings;
import com.mockboard.domain.GlobalSettings;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Config package export (IMEX-01 / D-01–D-04). Preview/import land in later plans.
 */
@Service
public class ImportExportService {

    private final MockEndpointRepository endpointRepository;
    private final GlobalSettingsService globalSettingsService;

    public ImportExportService(
            MockEndpointRepository endpointRepository, GlobalSettingsService globalSettingsService) {
        this.endpointRepository = endpointRepository;
        this.globalSettingsService = globalSettingsService;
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
