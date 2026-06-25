package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.OptimisticLockException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Admin write path: normalize path, persist, then synchronously rebuild the routing snapshot
 * (LIVE-01, D-08/D-09).
 */
@Service
public class MockEndpointService {

    private final MockEndpointRepository repository;
    private final RouteRegistry registry;

    public MockEndpointService(MockEndpointRepository repository, RouteRegistry registry) {
        this.repository = repository;
        this.registry = registry;
    }

    public CreateResult create(CreateMockEndpointRequest request) {
        String normalizedPath = PathNormalizer.normalize(request.path());
        PathPatternClassifier.validate(normalizedPath);

        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod(request.method());
        endpoint.setPath(normalizedPath);
        endpoint.setPriority(request.priority() != null ? request.priority() : 5);
        endpoint.setEnabled(request.enabled() != null ? request.enabled() : true);
        MockConfig config =
                MockConfig.ensureResponses(
                        request.config() != null ? request.config() : new MockConfig(null));
        endpoint.setConfig(config);
        endpoint.setUpdatedBy("system");

        MockEndpoint saved = repository.save(endpoint);
        registry.rebuild();

        boolean duplicateWarning =
                repository.findAllByMethodAndPath(saved.getMethod(), saved.getPath()).size() > 1;
        return new CreateResult(saved, duplicateWarning);
    }

    public MockEndpoint update(UUID id, UpdateMockEndpointRequest request) {
        MockEndpoint endpoint =
                repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));

        if (endpoint.getVersion() != request.version()) {
            throw new OptimisticLockException("Version mismatch for endpoint " + id);
        }

        String normalizedPath = PathNormalizer.normalize(request.path());
        PathPatternClassifier.validate(normalizedPath);

        MockConfig config = MockConfig.ensureResponses(request.config() != null ? request.config() : new MockConfig(null));
        validateExactlyOneDefaultBranch(config);

        endpoint.setMethod(request.method());
        endpoint.setPath(normalizedPath);
        endpoint.setPriority(request.priority() != null ? request.priority() : endpoint.getPriority());
        endpoint.setEnabled(request.enabled() != null ? request.enabled() : endpoint.isEnabled());
        endpoint.setConfig(config);
        endpoint.setUpdatedBy("system");

        MockEndpoint saved = repository.save(endpoint);
        registry.rebuild();
        return saved;
    }

    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw new EntityNotFoundException("Mock endpoint not found: " + id);
        }
        repository.deleteById(id);
        registry.rebuild();
    }

    public MockEndpoint patchEnabled(UUID id, boolean enabled) {
        MockEndpoint endpoint =
                repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));
        endpoint.setEnabled(enabled);
        endpoint.setUpdatedBy("system");
        MockEndpoint saved = repository.save(endpoint);
        registry.rebuild();
        return saved;
    }

    private static void validateExactlyOneDefaultBranch(MockConfig config) {
        long defaultCount =
                config.responses().stream().filter(MockConfig.ResponseBranch::isDefault).count();
        if (defaultCount != 1) {
            throw new IllegalArgumentException("Exactly one response branch must have isDefault=true");
        }
    }

    public record CreateResult(MockEndpoint endpoint, boolean duplicateWarning) {}
}
