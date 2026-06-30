package com.mockboard.admin;

import com.mockboard.admin.dto.CreateMockEndpointRequest;
import com.mockboard.admin.dto.MockEndpointCreateResponse;
import com.mockboard.admin.dto.MockEndpointResponse;
import com.mockboard.admin.dto.PatchEndpointEnabledRequest;
import com.mockboard.admin.dto.UpdateMockEndpointRequest;
import com.mockboard.domain.MockEndpoint;
import com.mockboard.repository.MockEndpointRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class MockEndpointController {

    private final MockEndpointRepository repository;
    private final MockEndpointService service;

    public MockEndpointController(MockEndpointRepository repository, MockEndpointService service) {
        this.repository = repository;
        this.service = service;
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
    public ResponseEntity<MockEndpointCreateResponse> create(@Valid @RequestBody CreateMockEndpointRequest request,
                                                             UriComponentsBuilder uriBuilder) {
        MockEndpointService.CreateResult result = service.create(request);
        URI location = uriBuilder.path("/api/endpoints/{id}")
                .buildAndExpand(result.endpoint().getId())
                .toUri();
        MockEndpointCreateResponse body = MockEndpointCreateResponse.of(
                MockEndpointResponse.from(result.endpoint()), result.duplicateWarning());
        return ResponseEntity.created(location).body(body);
    }

    @PutMapping("/{id}")
    public MockEndpointResponse update(
            @PathVariable UUID id, @Valid @RequestBody UpdateMockEndpointRequest request) {
        return MockEndpointResponse.from(service.update(id, request));
    }

    @PatchMapping("/{id}")
    public MockEndpointResponse patchEnabled(
            @PathVariable UUID id, @Valid @RequestBody PatchEndpointEnabledRequest request) {
        return MockEndpointResponse.from(service.patchEnabled(id, request.enabled()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
