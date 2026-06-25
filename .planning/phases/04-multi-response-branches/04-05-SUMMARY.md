---
phase: 04-multi-response-branches
plan: 05
subsystem: api
tags: [admin-crud, optimistic-lock, put-delete-patch, version-conflict]

requires:
  - phase: 04-01
    provides: MockConfig responses[] schema and create auto-wrap
  - phase: 04-03
    provides: RouteRegistry rebuild from responses[] and live routing snapshot
provides:
  - PUT /api/endpoints/{id} whole-document replace with version optimistic lock (D-30)
  - DELETE /api/endpoints/{id} returns 204 No Content (D-28)
  - PATCH /api/endpoints/{id} toggles shell enabled only (D-31)
  - OptimisticLockException mapped to 409 VERSION_CONFLICT (D-32)
  - MockEndpointApiTest coverage for update, conflict, delete, patch, default-branch validation
affects: [04-06, 04-08]

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/UpdateMockEndpointRequest.java
    - src/main/java/com/mockboard/admin/dto/PatchEndpointEnabledRequest.java
  modified:
    - src/main/java/com/mockboard/admin/MockEndpointService.java
    - src/main/java/com/mockboard/admin/MockEndpointController.java
    - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java

requirements-completed: [EP-02, EP-03]

duration: 90min
completed: 2026-06-25
---

# Phase 4 Plan 05 Summary

**Admin endpoint edit and delete APIs with optimistic concurrency, plus PATCH for list-level enabled toggle — all write paths rebuild the routing snapshot before return (LIVE-01).**

## Accomplishments

- Added `UpdateMockEndpointRequest` (required `version`) and `PatchEndpointEnabledRequest` DTOs
- Implemented `MockEndpointService.update()`, `delete()`, and `patchEnabled()` with path normalization, single-default validation, and synchronous `registry.rebuild()`
- Exposed `PUT`, `DELETE`, and `PATCH` on `MockEndpointController`
- Mapped `OptimisticLockException` to 409 ProblemDetail with `code=VERSION_CONFLICT`
- Extended `MockEndpointApiTest` with mock-plane assertions for live reload after update, delete, and enabled toggle

## Self-Check: PASSED

- `mvn -q "-DforkCount=1" "-Dtest=MockEndpointApiTest" test` — GREEN (18 tests)
- `mvn -q "-DforkCount=1" test` — GREEN (110 tests)
