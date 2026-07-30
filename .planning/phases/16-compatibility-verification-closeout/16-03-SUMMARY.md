---
phase: 16-compatibility-verification-closeout
plan: 03
subsystem: docs
tags: [imex, compatibility, schemaVersion, JSON_ASSERT, COMPAT-01]

requires:
  - phase: 13-json-assert-engine-admin-api
    provides: JSON_ASSERT BodyMatchType + asserts[] additive shape
provides:
  - docs/imex-compatibility.md operator contract (D-04)
  - README discoverability link to IMEX compatibility
affects:
  - 16-04 verification closeout (COMPAT-01 docs half)
  - operators importing packages across runtimes

tech-stack:
  added: []
  patterns:
    - "DEPLOY.md-style operator docs with tables for contracts"
    - "README sibling section next to Deployment for durable docs links"

key-files:
  created:
    - docs/imex-compatibility.md
  modified:
    - README.md

key-decisions:
  - "D-04 docs are primary older-runtime COMPAT-01 deliverable; no simulator (D-05)"
  - "Document ignoreUnknown keys on MockConfig vs fail-loud unknown BodyMatchType enums"
  - "Silent strip called out as a bug, not a compatibility feature"

patterns-established:
  - "IMEX compatibility contract lives in docs/imex-compatibility.md linked from README"

requirements-completed: [COMPAT-01]

coverage:
  - id: D1
    description: "docs/imex-compatibility.md states schemaVersion 1 additive JSON_ASSERT, fail-loud older runtimes, never silent strip, ignoreUnknown vs enum mechanism, OpenAPI not required to emit JSON_ASSERT"
    requirement: COMPAT-01
    verification:
      - kind: other
        ref: "powershell content checks: schemaVersion, JSON_ASSERT, BodyMatchType, silently"
        status: pass
    human_judgment: false
  - id: D2
    description: "README sibling Compatibility section links docs/imex-compatibility.md; DEPLOY.md link retained"
    requirement: COMPAT-01
    verification:
      - kind: other
        ref: "Select-String README.md docs/imex-compatibility.md + docs/DEPLOY.md"
        status: pass
    human_judgment: false

duration: 16min
completed: 2026-07-30
status: complete
---

# Phase 16 Plan 03: docs/imex-compatibility.md + README link Summary

**Shipped durable COMPAT-01 operator docs: schemaVersion 1 additive JSON_ASSERT, fail-loud older runtimes (never silent strip), ignoreUnknown vs enum mechanism, README discoverability.**

## Performance

- **Duration:** 16 min
- **Started:** 2026-07-30T08:07:54Z
- **Completed:** 2026-07-30T08:24:13Z
- **Tasks:** 2/2
- **Files modified:** 2

## Accomplishments

- Created `docs/imex-compatibility.md` covering D-01/D-03/D-04 (additive schemaVersion 1, older-runtime fail-loud, mechanism, round-trip, OpenAPI deferral, Config Migration UI note)
- Linked the doc from README as a sibling of Deployment without removing DEPLOY.md

## Task Commits

1. **Task 1: Create docs/imex-compatibility.md** - `c1878be` (docs)
2. **Task 2: Link imex-compatibility from README** - `beaa18c` (docs)

**Plan metadata:** see final `docs(16-03): complete …` commit after state updates

## Files Created/Modified

- `docs/imex-compatibility.md` - Operator/dev IMEX compatibility contract
- `README.md` - Compatibility / Import-Export section linking the doc

## Decisions Made

- Followed PATTERNS.md outline and DEPLOY.md tone; no Java/TS production changes
- Explicit anti-patterns: enum-as-null and strip-on-unknown for body match types
- Silent strip documented as a bug (T-16-01 mitigation)

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None.

## Threat Flags

None beyond plan threat model (docs mitigate T-16-01; no sample secrets).

## Self-Check: PASSED

- FOUND: `docs/imex-compatibility.md`
- FOUND: README link `docs/imex-compatibility.md` (DEPLOY.md retained)
- FOUND: commit `c1878be`
- FOUND: commit `beaa18c`
