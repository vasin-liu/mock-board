package com.mockboard.admin.dto;

import java.util.List;

/** Paginated call log list response (LOG-01, D-19). */
public record RequestLogPageResponse(
        List<RequestLogResponse> content,
        long totalElements,
        int page,
        int size,
        int retentionLimit) {}
