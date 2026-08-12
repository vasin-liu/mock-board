---
phase: 23-multipart-engine-model
plan: 02
subsystem: infra
tags: [tomcat, multipart, spring-boot, allowCasualMultipartParsing, hard-caps, dos]

requires:
  - phase: 23-multipart-engine-model/01
    provides: "MULTIPART_FIELDS BodyRule domain (parallel wave; compile baseline)"
provides:
  - "Tomcat Context allowCasualMultipartParsing for Filter-time getParts (D-02)"
  - "yml/env multipart-max-parts / multipart-max-part-bytes keys (D-04)"
  - "spring.servlet.multipart max-* aligned to MOCK_REQUEST_BODY_MAX_BYTES (T-23-03)"
affects:
  - 23-03 RequestBodyReader Parts path + cap enforcement
  - 23-08 MultipartDispatchIT live mock.port proof

tech-stack:
  added: []
  patterns:
    - "DualConnectorConfig addContextCustomizers for shared Tomcat Context flags"
    - "mock.matching.* yml/env caps beside request-body-max-bytes; Boot multipart max mirrors total ceiling"

key-files:
  created:
    - src/test/java/com/mockboard/config/DualConnectorConfigMultipartTest.java
  modified:
    - src/main/java/com/mockboard/config/DualConnectorConfig.java
    - src/main/resources/application.yml

key-decisions:
  - "Casual multipart enabled on shared Context (admin+mock) per RESEARCH A5; Boot max sizes bound uploads"
  - "Cap property keys locked: multipart-max-parts=32, multipart-max-part-bytes=65536; total=request-body-max-bytes"
  - "Over-cap documented as soft-miss (D-05), not product HTTP 413"

patterns-established:
  - "Filter-plane Parts require setAllowCasualMultipartParsing(true) when terminating Filter skips DispatcherServlet multipart-config"
  - "Container spring.servlet.multipart.max-* must match app body ceiling before app soft-miss caps apply"

requirements-completed: [MPART-04]

duration: 44min
completed: 2026-08-09
---

# Phase 23 Plan 02: Tomcat casual multipart + yml hard caps Summary

**Tomcat `allowCasualMultipartParsing` on the shared Context plus documented `multipart-max-*` yml/env caps aligned with Boot multipart max sizes (D-02/D-04 / MPART-04)**

## Performance

- **Duration:** 44 min
- **Started:** 2026-08-09T12:31:27Z
- **Completed:** 2026-08-09T05:15:55Z
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments

- Enabled Filter-time `getParts()` on mock.port via `context.setAllowCasualMultipartParsing(true)` without new Maven MIME deps (D-02, D-19)
- Published `mock.matching.multipart-max-parts` (32) and `multipart-max-part-bytes` (65536) for plan 03 `RequestBodyReader` injection (D-04)
- Aligned `spring.servlet.multipart.max-file-size` / `max-request-size` to `MOCK_REQUEST_BODY_MAX_BYTES` (1 MiB default) to mitigate unbounded container buffering (T-23-03)

## Task Commits

Each task was committed atomically:

1. **Task 1: Enable Tomcat allowCasualMultipartParsing (D-02)** - `44c7878` (feat)
2. **Task 2: Publish multipart hard-cap yml keys + Boot multipart max alignment (D-04)** - `2ddf8cf` (feat)

**Plan metadata:** (pending docs commit)

## Files Created/Modified

- `src/main/java/com/mockboard/config/DualConnectorConfig.java` - Context customizer sets casual multipart parsing
- `src/test/java/com/mockboard/config/DualConnectorConfigMultipartTest.java` - Unit proof via `StandardContext`
- `src/main/resources/application.yml` - multipart cap keys + Boot multipart max alignment + D-05 soft-miss comment

## Decisions Made

- Shared Context enablement accepted (RESEARCH A5 / T-23-04 accept) — Boot max sizes still bound admin uploads
- Zero new Maven dependencies (D-19); no Commons FileUpload / mime4j
- Cap enforcement remains plan 03 — this plan only publishes knobs + container enablement

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- First Maven run failed because parallel plan 23-01 had incomplete working-tree model changes (`MultipartFieldOp` mid-flight). Retried after sibling WIP stabilized; Task 1 test then green. No code from 23-01 was included in 23-02 commits.

## User Setup Required

None - no external service configuration required. Operators may optionally override:
- `MOCK_MULTIPART_MAX_PARTS`
- `MOCK_MULTIPART_MAX_PART_BYTES`
- `MOCK_REQUEST_BODY_MAX_BYTES` (also drives Boot multipart max)

## Next Phase Readiness

Plan 03 can inject the new yml keys into `RequestBodyReader` and implement capped Parts parse. Live `getParts()` on mock.port still proven in plan 08.

## Self-Check: PASSED

- FOUND: `src/main/java/com/mockboard/config/DualConnectorConfig.java`
- FOUND: `src/test/java/com/mockboard/config/DualConnectorConfigMultipartTest.java`
- FOUND: `src/main/resources/application.yml`
- FOUND: `.planning/phases/23-multipart-engine-model/23-02-SUMMARY.md`
- FOUND: commit `44c7878`
- FOUND: commit `2ddf8cf`

---
*Phase: 23-multipart-engine-model*
*Completed: 2026-08-09*
