package com.mockboard.admin;

import com.mockboard.admin.dto.RequestLogPageResponse;
import com.mockboard.admin.dto.RequestLogResponse;
import com.mockboard.domain.RequestLog;
import com.mockboard.repository.RequestLogRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class RequestLogService {

    private static final Set<String> ALLOWED_METHODS =
            Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS", "ANY");

    private final RequestLogRepository repository;
    private final int retentionLimit;

    public RequestLogService(
            RequestLogRepository repository,
            @Value("${mock.logs.retention-limit:10000}") int retentionLimit) {
        this.repository = repository;
        this.retentionLimit = retentionLimit;
    }

    public RequestLogPageResponse list(
            UUID endpointId,
            String method,
            Integer status,
            Instant from,
            Instant to,
            Pageable pageable) {
        validateFilters(method, status, pageable);
        Specification<RequestLog> spec = buildSpec(endpointId, method, status, from, to);
        Page<RequestLog> page = repository.findAll(spec, pageable);
        List<RequestLogResponse> content =
                page.getContent().stream().map(RequestLogResponse::fromList).toList();
        return new RequestLogPageResponse(
                content,
                page.getTotalElements(),
                page.getNumber(),
                page.getSize(),
                retentionLimit);
    }

    public RequestLogResponse get(UUID id) {
        RequestLog entity = repository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Request log not found: " + id));
        return RequestLogResponse.fromDetail(entity);
    }

    @Transactional
    public void deleteAll() {
        repository.deleteAllInBatch();
    }

    private static void validateFilters(String method, Integer status, Pageable pageable) {
        if (pageable.getPageNumber() < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > 200) {
            throw new IllegalArgumentException("size must be between 1 and 200");
        }
        if (method != null && !ALLOWED_METHODS.contains(method.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("invalid method filter: " + method);
        }
        if (status != null && (status < 100 || status > 599)) {
            throw new IllegalArgumentException("status must be between 100 and 599");
        }
    }

    private static Specification<RequestLog> buildSpec(
            UUID endpointId, String method, Integer status, Instant from, Instant to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (endpointId != null) {
                predicates.add(cb.equal(root.get("endpointId"), endpointId));
            }
            if (method != null) {
                predicates.add(cb.equal(cb.upper(root.get("method")), method.toUpperCase(Locale.ROOT)));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("statusCode"), status));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
