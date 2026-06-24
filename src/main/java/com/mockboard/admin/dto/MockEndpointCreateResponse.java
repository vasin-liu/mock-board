package com.mockboard.admin.dto;

/**
 * POST /api/endpoints response with optional non-blocking warnings (D-16).
 */
public record MockEndpointCreateResponse(MockEndpointResponse endpoint, Warnings warnings) {

    public record Warnings(boolean duplicateMethodPath) {}

    public static MockEndpointCreateResponse of(MockEndpointResponse endpoint, boolean duplicateMethodPath) {
        return new MockEndpointCreateResponse(endpoint, new Warnings(duplicateMethodPath));
    }
}
