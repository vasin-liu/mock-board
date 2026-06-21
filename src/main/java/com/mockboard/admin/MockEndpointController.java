package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/**
 * Admin API for mock configurations (D-06 {@code /api} prefix). Exposes the persistence slice over
 * the {@link MockEndpointRepository} storage seam — all reads/writes are parameterized JPA calls
 * (T-1-04), never string-built SQL.
 */
@RestController
@RequestMapping("/api/endpoints")
public class MockEndpointController {

    private final MockEndpointRepository repository;

    public MockEndpointController(MockEndpointRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<MockEndpointResponse> list() {
        return repository.findAll().stream().map(MockEndpointResponse::from).toList();
    }

    @GetMapping("/{id}")
    public MockEndpointResponse get(@PathVariable UUID id) {
        MockEndpoint endpoint = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Mock endpoint not found: " + id));
        return MockEndpointResponse.from(endpoint);
    }

    @PostMapping
    public ResponseEntity<MockEndpointResponse> create(@Valid @RequestBody CreateMockEndpointRequest request,
                                                       UriComponentsBuilder uriBuilder) {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setMethod(request.method());
        endpoint.setPath(request.path());
        endpoint.setPriority(request.priority() != null ? request.priority() : 5);
        endpoint.setEnabled(request.enabled() != null ? request.enabled() : true);
        endpoint.setConfig(request.config() != null ? request.config() : new MockConfig(null));
        endpoint.setUpdatedBy("system");

        MockEndpoint saved = repository.save(endpoint);
        URI location = uriBuilder.path("/api/endpoints/{id}").buildAndExpand(saved.getId()).toUri();
        return ResponseEntity.created(location).body(MockEndpointResponse.from(saved));
    }
}
