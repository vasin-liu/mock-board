package com.mockboard.admin;

import com.mockboard.admin.dto.LogNearMissResponse;
import com.mockboard.admin.dto.RequestLogPageResponse;
import com.mockboard.admin.dto.RequestLogResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/logs")
@Tag(name = "Call logs", description = "Mock plane request logs and match attribution")
public class RequestLogController {

    private final RequestLogService service;
    private final RequestLogNearMissService nearMissService;

    public RequestLogController(RequestLogService service, RequestLogNearMissService nearMissService) {
        this.service = service;
        this.nearMissService = nearMissService;
    }

    @GetMapping
    public RequestLogPageResponse list(
            @RequestParam(required = false) UUID endpointId,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(endpointId, method, status, from, to, pageable);
    }

    @GetMapping("/{id}")
    public RequestLogResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    /** Lazy diagnose-from-log near-miss (LOGN-02/03) — recompute only; never persists. */
    @GetMapping("/{id}/near-miss")
    public LogNearMissResponse nearMiss(@PathVariable UUID id) {
        return nearMissService.diagnose(id);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearAll() {
        service.deleteAll();
    }
}
