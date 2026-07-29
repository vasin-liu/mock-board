---
phase: 11-config-import-export
plan: 03
subsystem: api
tags: [imex, ProblemDetail, ImportValidationException, ImexProperties, RFC7807]

requires:
  - phase: 11-config-import-export
    provides: IMEX package DTOs (11-02) consumed by later preview/import services that throw this exception
provides:
  - ImportValidationException with code + errors[] ErrorEntry list
  - GlobalExceptionHandler IMEX ProblemDetail mapping (400, IMEX_VALIDATION / PAYLOAD_TOO_LARGE)
  - ImexProperties.maxBytes bound from mock.imex.max-bytes (default 10485760)
affects: [11-04, 11-05, 11-06]

tech-stack:
  added: []
  patterns:
    - "ImportValidationException → ProblemDetail code + errors[] via setProperty"
    - "@ConfigurationProperties(prefix=mock.imex) for operator-tunable max-bytes"

key-files:
  created:
    - src/main/java/com/mockboard/admin/ImportValidationException.java
    - src/main/java/com/mockboard/admin/ImexProperties.java
    - src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java
    - src/test/java/com/mockboard/admin/ImexPropertiesTest.java
  modified:
    - src/main/java/com/mockboard/admin/GlobalExceptionHandler.java
    - src/main/java/com/mockboard/MockBoardApplication.java
    - src/main/resources/application.yml

key-decisions:
  - "ImexProperties via @ConfigurationProperties + @EnableConfigurationProperties on MockBoardApplication"
  - "ImportValidationException optional code IMEX_VALIDATION or PAYLOAD_TOO_LARGE plus ErrorEntry path/message list"

patterns-established:
  - "IMEX errors: throw ImportValidationException; handler sets code + errors maps"
  - "mock.imex.max-bytes sibling to mock.matching.request-body-max-bytes"

requirements-completed: [IMEX-04, IMEX-05]

coverage:
  - id: D1
    description: ImportValidationException maps to ProblemDetail with code IMEX_VALIDATION and errors[] path/message
    requirement: IMEX-05
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java#mapsImexValidationToProblemDetailWithCodeAndErrors"
        status: pass
    human_judgment: false
  - id: D2
    description: PAYLOAD_TOO_LARGE code supported on ImportValidationException ProblemDetail
    requirement: IMEX-05
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java#mapsPayloadTooLargeCode"
        status: pass
    human_judgment: false
  - id: D3
    description: mock.imex.max-bytes defaults to 10485760 and binds via ImexProperties.getMaxBytes
    requirement: IMEX-04
    verification:
      - kind: unit
        ref: "src/test/java/com/mockboard/admin/ImexPropertiesTest.java#defaultsMaxBytesTo10MiB"
        status: pass
      - kind: other
        ref: "./build.ps1 -q -DskipTests compile"
        status: pass
    human_judgment: false

duration: 11min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 03: IMEX validation errors + max-bytes config Summary

**ImportValidationException → RFC 7807 ProblemDetail (`code` + `errors[]`) and bindable `mock.imex.max-bytes` (10 MiB default) via ImexProperties**

## Performance

- **Duration:** 11 min
- **Started:** 2026-07-23T14:09:07Z
- **Completed:** 2026-07-23T14:20:36Z
- **Tasks:** 1
- **Files modified:** 7

## Accomplishments
- Recoverable IMEX validation surface: `ImportValidationException` with `IMEX_VALIDATION` / `PAYLOAD_TOO_LARGE` and path/message `errors[]`
- `GlobalExceptionHandler` maps to 400 ProblemDetail (mirrors `VERSION_CONFLICT` code pattern)
- `ImexProperties` + `application.yml` `mock.imex.max-bytes` ready for size enforcement in 11-05/11-06

## Task Commits

Each task was committed atomically:

1. **Task 1: ImportValidationException, handler, ImexProperties** - `8503b26` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified
- `src/main/java/com/mockboard/admin/ImportValidationException.java` - Exception + ErrorEntry record
- `src/main/java/com/mockboard/admin/ImexProperties.java` - `@ConfigurationProperties(prefix = "mock.imex")`
- `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` - `@ExceptionHandler(ImportValidationException.class)`
- `src/main/java/com/mockboard/MockBoardApplication.java` - `@EnableConfigurationProperties(ImexProperties.class)`
- `src/main/resources/application.yml` - `mock.imex.max-bytes`
- `src/test/java/com/mockboard/admin/ImportValidationExceptionHandlerTest.java` - Handler unit tests
- `src/test/java/com/mockboard/admin/ImexPropertiesTest.java` - Default 10 MiB binding test

## Decisions Made
- First project `@ConfigurationProperties` bean for IMEX max-bytes (existing mock.* still `@Value`) — plan asked for ImexProperties binding
- Handler serializes `errors` as list of `{path, message}` maps for UI mapping (IMEX-05)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 2 - Missing Critical] Added unit tests for handler + ImexProperties**
- **Found during:** Task 1 (ImportValidationException, handler, ImexProperties)
- **Issue:** Plan verify was compile-only; workspace automated-testing rule requires tests for API error behavior
- **Fix:** `ImportValidationExceptionHandlerTest` + `ImexPropertiesTest`
- **Files modified:** the two test files above
- **Verification:** `./build.ps1 -q "-Dtest=ImportValidationExceptionHandlerTest,ImexPropertiesTest" test` exit 0
- **Committed in:** `8503b26` (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 missing critical)
**Impact on plan:** Tests prove IMEX-05 ProblemDetail shape and A5 default binding; no scope creep into size enforcement.

## Issues Encountered
None

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
Ready for 11-04 (export API / controller). Preview/import services can throw `ImportValidationException`; size gate uses `ImexProperties.getMaxBytes()` in 11-05/11-06.

## Self-Check: PASSED

- [x] `ImportValidationException.java` exists
- [x] `GlobalExceptionHandler` handles `ImportValidationException`
- [x] `application.yml` contains `imex.max-bytes`
- [x] `ImexProperties.getMaxBytes()` present
- [x] Compile + handler/properties tests green
- [x] `git log --grep="11-03"` has feat commit

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*
