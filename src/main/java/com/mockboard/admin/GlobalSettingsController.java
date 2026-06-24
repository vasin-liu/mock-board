package com.mockboard.admin;

import com.mockboard.admin.dto.GlobalSettingsResponse;
import com.mockboard.admin.dto.UpdateGlobalSettingsRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin API for global fallback settings (D-27/D-28).
 */
@RestController
@RequestMapping("/api/settings")
public class GlobalSettingsController {

    private final GlobalSettingsService service;

    public GlobalSettingsController(GlobalSettingsService service) {
        this.service = service;
    }

    @GetMapping
    public GlobalSettingsResponse get() {
        return GlobalSettingsResponse.from(service.getOrDefault());
    }

    @PutMapping
    public GlobalSettingsResponse update(@Valid @RequestBody UpdateGlobalSettingsRequest request) {
        return GlobalSettingsResponse.from(service.upsert(request));
    }
}
