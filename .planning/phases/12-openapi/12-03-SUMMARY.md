---
phase: 12-openapi
plan: 03
subsystem: api
tags: [openapi, schema-example, operation-mapper, warnings, static-body, oas-02, oas-05]

requires:
  - phase: 12-openapi
    provides: OpenAPI DTOs including OpenApiWarningItem; DocumentGate parse entry; swagger-parser fixtures
provides:
  - SchemaExampleGenerator deterministic example/schema→compact JSON (D-10)
  - OpenApiOperationMapper Operation→MockConfig STATIC branches (D-09..D-12)
  - OpenApiUnsupportedScanner soft warnings for callbacks/webhooks/non-HTTP (OAS-05/D-17)
affects: [12-04, 12-05, 12-08]

tech-stack:
  added: []
  patterns:
    - "Prefer MediaType/Schema examples before schema walk; $ref depth 8 + cycle→null"
    - "Force BodyMode.STATIC on all generated branches; ignore servers; keep {param}"
    - "Soft-warn unsupported constructs without dropping HTTP path ops"

key-files:
  created:
    - src/main/java/com/mockboard/admin/openapi/SchemaExampleGenerator.java
    - src/main/java/com/mockboard/admin/openapi/OpenApiOperationMapper.java
    - src/main/java/com/mockboard/admin/openapi/OpenApiUnsupportedScanner.java
  modified:
    - src/test/java/com/mockboard/admin/openapi/SchemaExampleGeneratorTest.java
    - src/test/java/com/mockboard/admin/openapi/OpenApiOperationMapperTest.java

key-decisions:
  - "Non-JSON schema-only MediaTypes yield empty body string with that contentType (RESEARCH Q2)"
  - "Default branch prefers literal name 200, then any statusCode 200, then first 2xx"
  - "Non-HTTP warnings use kind 非 HTTP for ws/wss server URLs"

patterns-established:
  - "SchemaExampleGenerator.MediaBody pairs contentType + body for mapper consumption"
  - "OpenApiOperationMapper.groupingTags maps empty tags to 未分组 (D-06)"
  - "OpenApiUnsupportedScanner returns OpenApiWarningItem records for preview Alert"

requirements-completed: [OAS-02, OAS-05]

coverage:
  - id: D1
    description: Deterministic schema/example→compact JSON placeholder bodies (D-10)
    requirement: OAS-02
    verification:
      - kind: unit
        ref: "SchemaExampleGeneratorTest#prefersExample|cycleYieldsStablePlaceholder|depthLimitStopsNesting|objectArrayAdditionalPropertiesDeterministic"
        status: pass
    human_judgment: false
  - id: D2
    description: Operation→MockConfig with STATIC branches, 200-preferring default, {param} paths, empty fallback
    requirement: OAS-02
    verification:
      - kind: unit
        ref: "OpenApiOperationMapperTest#oneBranchPerStatusPrefer200Default|bodyModeStatic|pathParamsBraceFormIgnoreServers|emptyResponsesFallback"
        status: pass
    human_judgment: false
  - id: D3
    description: Unsupported callbacks/webhooks/non-HTTP emit warnings while HTTP ops remain mappable
    requirement: OAS-05
    verification:
      - kind: unit
        ref: "OpenApiOperationMapperTest#unsupportedWarningsForCallbacksAndWebhooks|nonHttpServerEmitsWarning"
        status: pass
    human_judgment: false

duration: 27min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 03: SchemaExampleGenerator + OperationMapper + UnsupportedScanner Summary

**In-repo schema example generation, STATIC branch mapping, and OAS-05 soft-warning scanner — no swagger-inflector**

## Performance

- **Duration:** 27 min
- **Started:** 2026-07-24T12:49:18Z
- **Completed:** 2026-07-24T13:16:29Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments

- `SchemaExampleGenerator` locks D-10 rules: example preference, depth-8 `$ref`, cycle→null, additionalProperties, allOf/oneOf, format hints, compact Jackson 3 JSON
- `OpenApiOperationMapper` maps HTTP ops to `MockConfig` with one STATIC branch per status, 200-preferring default, empty/`default` fallbacks, `{param}` paths, servers ignored
- `OpenApiUnsupportedScanner` emits `OpenApiWarningItem` for callbacks, webhooks, and ws/wss servers without dropping HTTP ops

## Task Commits

Each task was committed atomically (TDD RED→GREEN):

1. **Task 1 RED: SchemaExampleGenerator tests** - `1715eab` (test)
2. **Task 1 GREEN: SchemaExampleGenerator** - `a10b242` (feat)
3. **Task 2 RED: OperationMapper/Scanner tests** - `8e2febd` (test)
4. **Task 2 GREEN: OperationMapper + UnsupportedScanner** - `9c20a63` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/openapi/SchemaExampleGenerator.java` - deterministic example/schema→JSON
- `src/main/java/com/mockboard/admin/openapi/OpenApiOperationMapper.java` - Operation→draft MockConfig
- `src/main/java/com/mockboard/admin/openapi/OpenApiUnsupportedScanner.java` - OAS-05 warning collector
- `src/test/java/com/mockboard/admin/openapi/SchemaExampleGeneratorTest.java` - unskipped + full D-10 coverage
- `src/test/java/com/mockboard/admin/openapi/OpenApiOperationMapperTest.java` - unskipped + mapper/scanner coverage

## Decisions Made

- Non-JSON schema-only responses use empty body + that contentType (RESEARCH open Q2)
- Default-branch preference: literal `"200"` → any status 200 → first 2xx → first branch
- Non-HTTP soft-warn kind is `非 HTTP` for UI-SPEC Alert formatting

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Draft mapping + warnings ready for `OpenApiImportService.preview` (12-04)
- DTOs and DocumentGate from 12-02 unchanged as required

## Self-Check: PASSED

- [x] SchemaExampleGeneratorTest + OpenApiOperationMapperTest green (20 tests)
- [x] No swagger-inflector in pom.xml
- [x] Key files exist with `generate` / `STATIC` / `callbacks`
- [x] git log contains 12-03 commits

---
*Phase: 12-openapi*
*Completed: 2026-07-24*
