---
phase: 12-openapi
plan: 04
subsystem: api
tags: [openapi, preview-api, conflict-annotate, oas-validation, warnings]

requires:
  - phase: 12-openapi
    provides: OpenApiDocumentGate; DTOs; OperationMapper; UnsupportedScanner; fixtures
provides:
  - POST /api/openapi/preview read-only orchestration (gate → map → exists/SKIP → warnings)
  - Green OpenApiImportApiTest preview/reject/warning/conflict/maxBytes cases
affects: [12-05, 12-06, 12-07]

tech-stack:
  added: []
  patterns:
    - "Thin OpenApiImportController mirrors ImportExportController; omit /import until 12-05"
    - "Preview never calls MockEndpointRepository.save; conflict via findByMethodAndPath only"
    - "@Autowired on DocumentGate public ctor when a package-private test ctor also exists"

key-files:
  created:
    - src/main/java/com/mockboard/admin/OpenApiImportController.java
    - src/main/java/com/mockboard/admin/OpenApiImportService.java
  modified:
    - src/test/java/com/mockboard/admin/OpenApiImportApiTest.java
    - src/main/java/com/mockboard/admin/openapi/OpenApiDocumentGate.java

key-decisions:
  - "Omit POST /import until 12-05 — avoid half-wired writes"
  - "defaultAction SKIP when exists; null when not (UI hides action Select)"
  - "Mapper/scanner constructed inside OpenApiImportService (not Spring beans yet)"

patterns-established:
  - "OpenApiImportService.preview: DocumentGate.parse → UnsupportedScanner.scan → mapAll → annotate exists"
  - "Selection key = METHOD + space + normalizedPath on preview rows"

requirements-completed: [OAS-01, OAS-03, OAS-05]

coverage:
  - id: D1
    description: POST /api/openapi/preview returns selectable ops for petstore JSON/YAML (OAS-01)
    requirement: OAS-01
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#previewPetstoreJson|previewPetstoreYaml"
        status: pass
    human_judgment: false
  - id: D2
    description: Existing method+path annotates exists=true with defaultAction SKIP (D-13)
    requirement: OAS-03
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#conflictAnnotate"
        status: pass
    human_judgment: false
  - id: D3
    description: Unsupported features in warnings[] while HTTP ops remain listed (OAS-05)
    requirement: OAS-05
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#unsupportedWarnings"
        status: pass
    human_judgment: false
  - id: D4
    description: Malformed/Swagger2 → 400 OAS_VALIDATION; oversized → PAYLOAD_TOO_LARGE; no DB insert on preview
    requirement: OAS-01
    verification:
      - kind: integration
        ref: "OpenApiImportApiTest#rejectMalformed|rejectSwagger2|payloadTooLarge|previewPetstoreJson"
        status: pass
    human_judgment: false

duration: 28min
completed: 2026-07-24
status: complete
---

# Phase 12 Plan 04: Preview API — parse ops, conflicts, unsupported warnings Summary

**Read-only `POST /api/openapi/preview` orchestrates DocumentGate → UnsupportedScanner → OperationMapper → method+path exists/SKIP annotate, with green ApiTests for petstore/reject/warnings/conflict/maxBytes**

## Performance

- **Duration:** 28 min
- **Started:** 2026-07-24T13:36:52Z
- **Completed:** 2026-07-24T14:05:50Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Preview API lists OAS 3.x HTTP operations with method/path/operationId/statusCodes/tags without DB writes
- Conflict rows get `exists=true` + `defaultAction=SKIP` via read-only repository lookup
- Soft unsupported warnings returned alongside still-listed HTTP ops; Swagger2/malformed/oversized rejected via ProblemDetail codes

## Task Commits

Each task was committed atomically:

1. **Task 1 (deviation fix): DocumentGate Spring DI** - `2dc8473` (fix)
2. **Task 1: ApiTests for preview success, rejects, unsupported warnings** - `13ab67b` (test)
3. **Task 2: OpenApiImportService.preview + POST /preview controller** - `77085c0` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `OpenApiImportController.java` - `POST /api/openapi/preview` thin controller
- `OpenApiImportService.java` - read-only preview orchestration
- `OpenApiImportApiTest.java` - green preview/reject/warning/conflict/maxBytes; import stubs still 404
- `OpenApiDocumentGate.java` - `@Autowired` on public ctor for multi-constructor Spring DI

## Decisions Made

- Omitted `/import` mapping until 12-05 (plan preference)
- Non-conflict `defaultAction` left null; conflict defaults SKIP (D-13)
- Mapper and scanner instantiated inside the service (same as unit-test construction)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] DocumentGate multi-constructor Spring DI**
- **Found during:** Task 1 (RED ApiTest context load)
- **Issue:** Package-private 2-arg test constructor plus public 1-arg ctor made Spring look for a no-arg constructor → ApplicationContext failed before assertion RED
- **Fix:** Annotate public `OpenApiDocumentGate(ImexProperties)` with `@Autowired`
- **Files modified:** `OpenApiDocumentGate.java`
- **Verification:** Context loads; RED then failed on expected 200/400 vs 404
- **Committed in:** `2dc8473`

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Required for ApiTests; no scope creep.

## Issues Encountered

None beyond the DocumentGate DI deviation above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Preview contract green for OAS-01/OAS-03/OAS-05 selection inputs
- Ready for 12-05 import commit (`POST /import` + SKIP/OVERWRITE + rebuild)

## Self-Check: PASSED

- Key files exist: `OpenApiImportController.java`, `OpenApiImportService.java`, `OpenApiImportApiTest.java`
- Commits present: `git log --grep=12-04` → fix/test/feat
- Verification: `OpenApiImportApiTest` preview methods — Tests run: 7, Failures: 0, Errors: 0

---
*Phase: 12-openapi*
*Completed: 2026-07-24*
