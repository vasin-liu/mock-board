---
phase: 11-config-import-export
plan: 04
subsystem: api
tags: [imex, export, schemaVersion, anonymize, ContentDisposition]

requires:
  - phase: 11-config-import-export
    provides: ConfigPackageDocument / ExportRequest DTOs (11-02) and ImexProperties/validation (11-03)
provides:
  - ImportExportService.exportPackage with selection, settings include, anonymize
  - ImportExportController POST /api/import-export/export with Content-Disposition attachment
  - Green export ApiTest cases (schemaVersion, anonymize, selectedIds, omitSettings)
affects: [11-05, 11-06, 11-07, 11-09]

tech-stack:
  added: []
  patterns:
    - "Thin ImportExportController delegates to ImportExportService; Spring ContentDisposition.attachment() for filename"
    - "Export maps MockEndpoint → PackageEndpoint omitting pathType/version/audit; anonymize regenerates endpoint + responses[].id"

key-files:
  created:
    - src/main/java/com/mockboard/admin/ImportExportService.java
    - src/main/java/com/mockboard/admin/ImportExportController.java
  modified:
    - src/test/java/com/mockboard/admin/ImportExportApiTest.java

key-decisions:
  - "includeSettings null defaults to true; anonymize null/false preserves UUIDs (D-01/D-03)"
  - "Anonymize regenerates both endpoint UUID and every responses[].id (RESEARCH A3)"

patterns-established:
  - "POST /api/import-export/export returns ConfigPackageDocument + mock-board-export-YYYYMMDD-HHmmss.json disposition"
  - "Export ApiTests seed via /api/endpoints then assert package JSON paths"

requirements-completed: [IMEX-01, IMEX-04]

coverage:
  - id: D1
    description: POST /export returns schemaVersion 1 with endpoints config/responses and settings when includeSettings true
    requirement: IMEX-01
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#exportIncludesSchemaVersion"
        status: pass
    human_judgment: false
  - id: D2
    description: Export with endpointIds returns only selected endpoints
    requirement: IMEX-01
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#exportSelectedIds"
        status: pass
    human_judgment: false
  - id: D3
    description: anonymize=true regenerates endpoint and branch IDs while preserving method/path
    requirement: IMEX-01
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#exportAnonymize"
        status: pass
    human_judgment: false
  - id: D4
    description: includeSettings false omits settings from package (schemaVersion still present)
    requirement: IMEX-04
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/admin/ImportExportApiTest.java#exportOmitSettings"
        status: pass
    human_judgment: false

duration: 11min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 04: Export API — schemaVersion package + anonymize + selection Summary

**POST `/api/import-export/export` produces versioned `ConfigPackageDocument` (schemaVersion 1) with optional settings, endpoint selection, and anonymize ID regeneration**

## Performance

- **Duration:** 11 min
- **Started:** 2026-07-23T14:27:16Z
- **Completed:** 2026-07-23T14:38:30Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- Fleshed out export ApiTest contracts (seed endpoints → assert schemaVersion, settings, selection, anonymize)
- Implemented `ImportExportService.exportPackage` mapping entities → package DTOs
- Shipped `ImportExportController` POST `/export` with JSON body + Content-Disposition attachment filename

## Task Commits

Each task was committed atomically:

1. **Task 1: GREEN export ApiTest cases** - `dd60774a109e554da1b5da11d55d3795c339b096` (test)
2. **Task 2: ImportExportService.exportPackage + Controller POST /export** - `46dfd6cacce928761ac634d97c62d32481d74e0d` (feat)

**Plan metadata:** (this commit)

_Note: TDD tasks may have multiple commits (test → feat → refactor)_

## Files Created/Modified
- `src/main/java/com/mockboard/admin/ImportExportService.java` - exportPackage load/filter/map/anonymize
- `src/main/java/com/mockboard/admin/ImportExportController.java` - POST /api/import-export/export
- `src/test/java/com/mockboard/admin/ImportExportApiTest.java` - export* contract assertions (preview/import remain RED)

## Decisions Made
- `includeSettings` null → true; `anonymize` null/false → preserve UUIDs
- Anonymize regenerates endpoint UUID and every `responses[].id` (method/path/config otherwise unchanged)
- Filename via Spring `ContentDisposition.attachment()` — `mock-board-export-yyyyMMdd-HHmmss.json`

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- Dual constructors (`ImportExportService` + `Clock`) caused Spring Boot bean instantiation failure ("No default constructor found"); dropped Clock injection and used `LocalDateTime.now()` for the disposition timestamp (testability not required by plan).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Export path ready for 11-05 preview and 11-06 import to consume the same `ConfigPackageDocument` shape
- Preview/import ApiTest methods intentionally still RED until those plans

## Self-Check: PASSED

- key-files.created exist on disk
- `git log --grep=11-04` returns task commits
- Acceptance: exportIncludesSchemaVersion + exportAnonymize + exportSelectedIds green via `./build.ps1 -q -Dtest=...`

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*
