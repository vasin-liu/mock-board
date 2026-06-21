package com.mockboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Persistence-layer configuration.
 *
 * <p>Enables Spring Data JPA auditing so {@code @CreatedDate} / {@code @LastModifiedDate}
 * fields on the {@code MockEndpoint} aggregate (D-08, populated in 01-02) are filled
 * declaratively rather than by hand.
 */
@Configuration
@EnableJpaAuditing
public class PersistenceConfig {
}
