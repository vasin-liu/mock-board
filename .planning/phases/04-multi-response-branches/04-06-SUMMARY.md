---
phase: 04-multi-response-branches
plan: 06
subsystem: api
tags: [bean-validation, response-headers, branch-invariants, crlf-mitigation]

requires:
  - phase: 04-01
    provides: MockConfig ResponseBranch/ResponseHeader schema
  - phase: 04-05
    provides: PUT/POST admin write path and default-branch hook
provides:
  - "@AssertNoDuplicateHeaderLines rejects identical (name,value) pairs (D-23)"
  - BranchConfigValidator enforces exactly one isDefault and CRLF-free header names on save
  - statusCode 100-599 via Bean Validation; null defaults to 200 at compile (D-20)
  - ResponseHeaderValidatorTest and extended MockEndpointApiTest header/status coverage
affects: [04-08]

key-files:
  created:
    - src/main/java/com/mockboard/admin/validation/AssertNoDuplicateHeaderLines.java
    - src/main/java/com/mockboard/admin/validation/NoDuplicateHeaderLinesValidator.java
    - src/main/java/com/mockboard/admin/BranchConfigValidator.java
    - src/test/java/com/mockboard/admin/validation/ResponseHeaderValidatorTest.java
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/admin/MockEndpointService.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java

requirements-completed: [RESP-02, RESP-03, EP-02]

duration: 45min
completed: 2026-06-25
---

# Phase 4 Plan 06 Summary

**Admin-plane validation for per-branch response headers and branch invariants — duplicate name+value rows rejected, duplicate names allowed, status 100–599 enforced, exactly one default branch required on save.**

## Accomplishments

- Added `@AssertNoDuplicateHeaderLines` custom constraint with case-sensitive `(name, value)` duplicate detection (Chinese UI message per 04-UI-SPEC)
- Applied constraint and `@Size(max=64)` on `ResponseBranch.headers` in `MockConfig`
- Introduced `BranchConfigValidator` for exactly-one-default and CRLF-in-header-name rejection on create/update
- Wired validation into `MockEndpointService.create()` and `update()`
- Added `ResponseHeaderValidatorTest` (3 cases) and 6 new `MockEndpointApiTest` cases for headers, status codes, and CRLF injection

## Self-Check: PASSED

- `mvn -q "-DforkCount=1" "-Dtest=ResponseHeaderValidatorTest" test` — GREEN (3 tests)
- `mvn -q "-DforkCount=1" "-Dtest=MockEndpointApiTest" test` — GREEN (24 tests)
- `mvn -q "-DforkCount=1" test` — GREEN (119 tests)
