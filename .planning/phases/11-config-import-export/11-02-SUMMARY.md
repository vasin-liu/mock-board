---
phase: 11-config-import-export
plan: 02
subsystem: api
tags: [imex, dto, schemaVersion, ImportStrategy, ConflictAction, MockConfig, jackson]

requires:
  - phase: 11-config-import-export
    provides: Golden schemaVersion=1 fixtures that these DTOs deserialize
  - phase: 02-end-to-end-skeleton
    provides: CreateMockEndpointRequest / MockEndpointResponse Jakarta record style
provides:
  - ConfigPackageDocument with schemaVersion CURRENT_SCHEMA_VERSION=1
  - PackageEndpoint embedding domain MockConfig (no parallel model)
  - Export/Preview/Import request-response DTOs and MERGE/REPLACE conflict enums
affects: [11-03, 11-04, 11-05, 11-06]

tech-stack:
  added: []
  patterns:
    - "Native package DTOs under admin/dto/imex reuse domain MockConfig"
    - "ConfigPackageDocument @JsonIgnoreProperties(ignoreUnknown=false); nested MockConfig stays ignoreUnknown=true"

key-files:
  created:
    - src/main/java/com/mockboard/admin/dto/imex/ConfigPackageDocument.java
    - src/main/java/com/mockboard/admin/dto/imex/PackageEndpoint.java
    - src/main/java/com/mockboard/admin/dto/imex/PackageSettings.java
    - src/main/java/com/mockboard/admin/dto/imex/ExportRequest.java
    - src/main/java/com/mockboard/admin/dto/imex/PreviewRequest.java
    - src/main/java/com/mockboard/admin/dto/imex/PreviewResponse.java
    - src/main/java/com/mockboard/admin/dto/imex/ConflictItem.java
    - src/main/java/com/mockboard/admin/dto/imex/ImportRequest.java
    - src/main/java/com/mockboard/admin/dto/imex/ImportResult.java
    - src/main/java/com/mockboard/admin/dto/imex/Resolution.java
    - src/main/java/com/mockboard/admin/dto/imex/ImportStrategy.java
    - src/main/java/com/mockboard/admin/dto/imex/ConflictAction.java
    - src/main/java/com/mockboard/admin/dto/imex/ConflictType.java
  modified: []

key-decisions:
  - "Reuse domain MockConfig on PackageEndpoint.config — no second wire config model (D-01)"
  - "ConfigPackageDocument rejects unknown top-level keys; MockConfig keeps ignoreUnknown for nested evolution"
  - "PreviewResponse includes localEndpointCount plus optional wouldCreate/Overwrite/Skip summary ints"

patterns-established:
  - "IMEX wire types live in com.mockboard.admin.dto.imex as Jakarta records + enums"
  - "ConflictItem.defaultAction null-coalesces to OVERWRITE (D-05/D-07)"

requirements-completed: [IMEX-04]

coverage:
  - id: D1
    description: ConfigPackageDocument exposes integer schemaVersion and CURRENT_SCHEMA_VERSION=1 (D-04)
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "./build.ps1 -q -DskipTests compile + grep schemaVersion ConfigPackageDocument"
        status: pass
    human_judgment: false
  - id: D2
    description: PackageEndpoint.config type is com.mockboard.domain.MockConfig
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "src/main/java/com/mockboard/admin/dto/imex/PackageEndpoint.java#MockConfig config"
        status: pass
    human_judgment: false
  - id: D3
    description: ImportStrategy MERGE/REPLACE and ConflictAction OVERWRITE/SKIP/CREATE enums
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "./build.ps1 -q -DskipTests compile + enum member greps"
        status: pass
    human_judgment: false
  - id: D4
    description: ConflictType ID and PATH_METHOD for D-06 alignment
    requirement: IMEX-04
    verification:
      - kind: other
        ref: "src/main/java/com/mockboard/admin/dto/imex/ConflictType.java"
        status: pass
    human_judgment: false

duration: 8min
completed: 2026-07-23
status: complete
---

# Phase 11 Plan 02: IMEX package DTOs and enums Summary

**Native config-package Java wire contract locked: `schemaVersion` 1 document embedding domain `MockConfig`, plus MERGE/REPLACE and conflict-action enums for export/preview/import.**

## Performance

- **Duration:** 8 min
- **Started:** 2026-07-23T13:49:34Z
- **Completed:** 2026-07-23T13:58:28Z
- **Tasks:** 1
- **Files modified:** 13 (all created)

## Accomplishments

- Added `com.mockboard.admin.dto.imex` Jakarta records for package document, endpoint/settings rows, and export/preview/import payloads
- Locked D-04 via `ConfigPackageDocument.CURRENT_SCHEMA_VERSION = 1` and `schemaVersion` field
- Locked D-05/D-07 enums: `ImportStrategy` (MERGE/REPLACE), `ConflictAction` (OVERWRITE/SKIP/CREATE), `ConflictType` (ID/PATH_METHOD)
- Reused domain `MockConfig` on `PackageEndpoint` — no parallel config DTO

## Task Commits

Each task was committed atomically:

1. **Task 1: dto/imex package records and enums** - `3c13af3` (feat)

**Plan metadata:** (this commit)

## Files Created/Modified

- `src/main/java/com/mockboard/admin/dto/imex/ConfigPackageDocument.java` - schemaVersion + endpoints + settings; reject unknown top-level keys
- `src/main/java/com/mockboard/admin/dto/imex/PackageEndpoint.java` - endpoint row with `@Valid MockConfig`
- `src/main/java/com/mockboard/admin/dto/imex/PackageSettings.java` - fallback fields aligned with GlobalSettingsResponse
- `src/main/java/com/mockboard/admin/dto/imex/ExportRequest.java` - endpointIds / includeSettings / anonymize
- `src/main/java/com/mockboard/admin/dto/imex/PreviewRequest.java` / `PreviewResponse.java` / `ConflictItem.java` - preview contract
- `src/main/java/com/mockboard/admin/dto/imex/ImportRequest.java` / `ImportResult.java` / `Resolution.java` - import commit contract
- `src/main/java/com/mockboard/admin/dto/imex/ImportStrategy.java` / `ConflictAction.java` / `ConflictType.java` - enums

## Decisions Made

- Reuse domain `MockConfig` on `PackageEndpoint.config` (D-01) — plan mandated; no second model
- `@JsonIgnoreProperties(ignoreUnknown = false)` on `ConfigPackageDocument` only; nested `MockConfig` retains ignoreUnknown=true (Pitfall 5)
- `PreviewResponse` carries `localEndpointCount` plus optional summary ints (`conflictCount`, `wouldCreate`, `wouldOverwrite`, `wouldSkip`) with a 2-arg convenience constructor

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Wire types ready for 11-03 (`ImportValidationException` / `ImexProperties`) and 11-04+ controller/service plans
- No blockers; compile green with new `dto/imex` types

## Self-Check: PASSED

- [x] `ConfigPackageDocument` contains `schemaVersion`; compile green
- [x] `PackageEndpoint.config` is `com.mockboard.domain.MockConfig`
- [x] `ImportStrategy` has MERGE/REPLACE; `ConflictAction` has OVERWRITE/SKIP/CREATE; `ConflictType` has ID/PATH_METHOD
- [x] Task commit present: `git log --grep="11-02"` includes feat commit
- [x] Key files exist under `src/main/java/com/mockboard/admin/dto/imex/`

---
*Phase: 11-config-import-export*
*Completed: 2026-07-23*
