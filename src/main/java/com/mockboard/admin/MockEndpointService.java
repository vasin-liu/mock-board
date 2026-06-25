package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.engine.matching.PathPatternClassifier;
import com.mockboard.engine.routing.PathNormalizer;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.MockEndpointRepository;
import org.springframework.stereotype.Service;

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

    public record CreateResult(MockEndpoint endpoint, boolean duplicateWarning) {}
}
