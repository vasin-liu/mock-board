package com.mockboard.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class MockEndpointPersistableTest {

    @Test
    void clearNewForImportAfterPersistLifecycle() {
        MockEndpoint endpoint = new MockEndpoint();
        endpoint.setId(UUID.randomUUID());
        endpoint.markNewForImport();
        assertThat(endpoint.isNew()).isTrue();

        endpoint.clearNewForImport();
        assertThat(endpoint.isNew()).isFalse();
    }
}
