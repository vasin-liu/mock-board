package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin dry-run try-match API (D-01, TRY-01/02/03/05).
 *
 * <p>Collection-level {@code POST /api/endpoints/try-match} — evaluate-only via
 * {@link TryMatchService}; never invokes mock dispatch or persists request logs.
 */
@RestController
@RequestMapping("/api/endpoints")
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class TryMatchController {

    private final TryMatchService tryMatchService;

    public TryMatchController(TryMatchService tryMatchService) {
        this.tryMatchService = tryMatchService;
    }

    @PostMapping("/try-match")
    public TryMatchResponse tryMatch(@Valid @RequestBody TryMatchRequest request) {
        return tryMatchService.evaluate(request);
    }
}
