package com.mockboard.admin.dto;

import com.mockboard.domain.MockConfig;
import com.mockboard.domain.MockEndpoint;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-only view of a {@link MockEndpoint} returned by the admin API. Decouples the wire contract
 * from the JPA entity so persistence-internal concerns never leak to clients.
 */
public record MockEndpointResponse(
        UUID id,
        String method,
        String path,
        int priority,
        boolean enabled,
        MockConfig config,
        long version,
        Instant createdAt,
        Instant updatedAt,
        String updatedBy) {

    public static MockEndpointResponse from(MockEndpoint e) {
        return new MockEndpointResponse(
                e.getId(),
                e.getMethod(),
                e.getPath(),
                e.getPriority(),
                e.isEnabled(),
                e.getConfig(),
                e.getVersion(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getUpdatedBy());
    }
}
