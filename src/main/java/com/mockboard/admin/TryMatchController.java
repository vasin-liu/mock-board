package com.mockboard.admin;

import com.mockboard.admin.dto.TryMatchLiveRequest;
import com.mockboard.admin.dto.TryMatchLiveResponse;
import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Admin try-match API: evaluate-only dry-run plus confirmed live send (D-01, LIVE-01/02/04).
 *
 * <p>{@code POST /api/endpoints/try-match} remains evaluate-only via {@link TryMatchService}.
 * {@code POST /api/endpoints/try-match/live} requires {@code confirm:true} and loopbacks to the
 * mock plane via {@link TryMatchLiveSender}.
 */
@RestController
@RequestMapping("/api/endpoints")
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class TryMatchController {

    private final TryMatchService tryMatchService;
    private final TryMatchLiveSender tryMatchLiveSender;
    private final ObjectMapper objectMapper;

    public TryMatchController(
            TryMatchService tryMatchService,
            TryMatchLiveSender tryMatchLiveSender,
            ObjectMapper objectMapper) {
        this.tryMatchService = tryMatchService;
        this.tryMatchLiveSender = tryMatchLiveSender;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/try-match")
    public TryMatchResponse tryMatch(@Valid @RequestBody TryMatchRequest request) {
        return tryMatchService.evaluate(request);
    }

    /**
     * Confirmed live send (D-01/D-02/D-04). JsonNode bind so {@link TryMatchLiveSender#validateSavedOnly}
     * can reject draft/scope with Chinese ProblemDetail before typed conversion.
     */
    @PostMapping("/try-match/live")
    public TryMatchLiveResponse tryMatchLive(@RequestBody JsonNode body) {
        tryMatchLiveSender.validateSavedOnly(body);
        TryMatchLiveRequest request;
        try {
            request = objectMapper.convertValue(body, TryMatchLiveRequest.class);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("真发请求格式无效");
        }
        return tryMatchLiveSender.send(request);
    }
}
