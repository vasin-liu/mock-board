package com.mockboard.admin;

import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import com.mockboard.domain.GlobalSettings;
import com.mockboard.engine.routing.RouteRegistry;
import com.mockboard.repository.GlobalSettingsRepository;
import org.springframework.stereotype.Service;

/**
 * Admin write path for singleton global fallback settings (D-27/D-28, LIVE-02).
 */
@Service
public class GlobalSettingsService {

    private final GlobalSettingsRepository repository;
    private final RouteRegistry registry;

    public GlobalSettingsService(GlobalSettingsRepository repository, RouteRegistry registry) {
        this.repository = repository;
        this.registry = registry;
    }

    public GlobalSettings getOrDefault() {
        return repository.findById(1L).orElseGet(GlobalSettings::new);
    }

    public GlobalSettings upsert(UpdateGlobalSettingsRequest request) {
        GlobalSettings saved = upsertWithoutRebuild(request);
        registry.rebuild();
        return saved;
    }

    /**
     * Persist settings fields without rebuilding the routing snapshot. Used inside IMEX
     * {@code @Transactional} apply so {@link RouteRegistry#rebuild()} runs once after commit
     * (D-17, Pitfall 2).
     */
    public GlobalSettings upsertWithoutRebuild(UpdateGlobalSettingsRequest request) {
        GlobalSettings settings = repository.findById(1L).orElseGet(GlobalSettings::new);
        settings.setId(1L);
        settings.setFallbackStatus(request.fallbackStatus());
        settings.setFallbackBody(request.fallbackBody());
        settings.setFallbackContentType(request.fallbackContentType());
        return repository.save(settings);
    }
}
