package com.mockboard.repository;

import com.mockboard.domain.MockEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Storage seam (DATA-02): all persistence flows through this Spring Data JPA repository, keeping
 * the rest of the app dialect-agnostic so "H2 now, PostgreSQL later" requires no call-site changes.
 */
public interface MockEndpointRepository extends JpaRepository<MockEndpoint, UUID> {

    Optional<MockEndpoint> findByMethodAndPath(String method, String path);

    List<MockEndpoint> findByEnabledTrue();

    List<MockEndpoint> findAllByMethodAndPath(String method, String path);
}
