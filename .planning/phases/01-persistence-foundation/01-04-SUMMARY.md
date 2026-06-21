---
phase: 01-persistence-foundation
plan: 04
subsystem: api
tags: [problem-detail, rfc7807, openapi, springdoc, validation]

requires: [01-02 /api/endpoints]
provides:
  - GlobalExceptionHandler (RFC 7807 ProblemDetail for 404/400)
  - OpenApiConfig (mock-board API metadata)
  - /v3/api-docs + Swagger UI reachability
affects: [Phase 2+ admin API endpoints inherit error + doc contract]

requirements-completed: [DATA-03]

duration: 15min
completed: 2026-06-21
---

# Phase 1 Plan 04: ProblemDetail + OpenAPI Summary

**Unified admin API errors as RFC 7807 ProblemDetail (404/400, no stack leakage) and springdoc v3 OpenAPI + Swagger UI describing `/api/endpoints`.**

## Task Commits
- `feat(api): ProblemDetail errors + springdoc OpenAPI (01-04)`

## Tests
- `OpenApiAndProblemDetailTest`: 4/4 green (404/400 ProblemDetail + api-docs + swagger-ui)

## Self-Check: PASSED
