---
phase: 18-try-match-dry-run
plan: 01
subsystem: engine
tags: [EndpointIndexer, RouteRegistry, matching, D-03, try-match]

requires:
  - phase: 17-matching-studio-drawer-ia
    provides: TryMatchPanel shell mount contract; live RouteRegistry rebuild path
provides:
  - Shared EndpointIndexer.index compile path for live rebuild and future draft try-match
  - RouteRegistry.rebuild delegates indexing (no duplicated toIndexedEndpoint)
  - Unit parity/skip coverage for empty/disabled/invalid-path/idempotent compile
affects: [18-try-match-dry-run wave 2 TryMatchService, draft ephemeral RoutingTable]

tech-stack:
  added: []
  patterns:
    - "Single EndpointIndexer.index(id, version, method, path, priority, MockConfig) → Optional<IndexedEndpoint>"
    - "RouteRegistry.rebuild maps enabled MockEndpoint through EndpointIndexer; IllegalArgumentException skip/log unchanged"

key-files:
  created:
    - src/main/java/com/mockboard/engine/routing/EndpointIndexer.java
    - src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java
  modified:
    - src/main/java/com/mockboard/engine/routing/RouteRegistry.java

key-decisions:
  - "Public final EndpointIndexer (PathNormalizer style) so Wave 2 admin TryMatchService can call index cross-package"
  - "Moved empty-responses warn log into indexer with endpoint id; rebuild still logs invalid path skips"

patterns-established:
  - "Pattern: draft and live must share EndpointIndexer — never reimplement branch/path compile"
  - "Indexer is pure match-metadata compile (no template/script/GraalJS)"

requirements-completed: [TRY-01, TRY-02, TRY-05]

coverage:
  - id: D1
    description: EndpointIndexer.index is sole compile path from identity+MockConfig to Optional IndexedEndpoint
    requirement: TRY-01
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java#index_withEnabledNonDefaultBranch_returnsPresentIndexedEndpoint
        status: pass
    human_judgment: false
  - id: D2
    description: RouteRegistry.rebuild delegates to EndpointIndexer; private toIndexedEndpoint/compileBodyRegex removed
    requirement: TRY-02
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java#index_identicalInputs_produceEqualObservableCompileFields
        status: pass
      - kind: other
        ref: "grep RouteRegistry.java — EndpointIndexer present; toIndexedEndpoint absent"
        status: pass
    human_judgment: false
  - id: D3
    description: Empty responses / all-disabled skip semantics; invalid path throws IllegalArgumentException
    requirement: TRY-05
    verification:
      - kind: unit
        ref: src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java#index_withEmptyResponses_returnsEmpty
        status: pass
      - kind: unit
        ref: src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java#index_withAllBranchesDisabled_returnsEmpty
        status: pass
      - kind: unit
        ref: src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java#index_withInvalidPathPattern_throwsIllegalArgumentException
        status: pass
    human_judgment: false

duration: 5min
completed: 2026-07-31
status: complete
---

# Phase 18 Plan 01: Extract EndpointIndexer Summary

**Shared `EndpointIndexer` extracted from `RouteRegistry` so draft try-match and live rebuild cannot diverge (D-03)**

## Performance

- **Duration:** 5 min
- **Started:** 2026-07-31T16:14:57Z
- **Completed:** 2026-07-31T16:20:02Z
- **Tasks:** 2
- **Files modified:** 3 (+ SUMMARY)

## Accomplishments

- Extracted path normalize/classify/validate/compile + branch compile (query/header/body regex) into `EndpointIndexer.index`
- Slimmed `RouteRegistry.rebuild` to delegate indexing while keeping invalid-path skip logging
- Added `EndpointIndexerTest` covering present fields, empty/disabled skip, invalid path throw, and identical-input compile parity

## Task Commits

Single atomic commit for this plan (per executor instructions):

1. **Task 1+2: RED/GREEN EndpointIndexer extract** - (see git log for `feat(18-01):`)

**Plan metadata:** included in same commit as SUMMARY

## Files Created/Modified

- `src/main/java/com/mockboard/engine/routing/EndpointIndexer.java` - Shared indexer (D-03)
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` - rebuild → EndpointIndexer; removed private duplicate methods
- `src/test/java/com/mockboard/engine/routing/EndpointIndexerTest.java` - Parity / skip unit coverage
- `.planning/phases/18-try-match-dry-run/18-01-SUMMARY.md` - This summary

## Decisions Made

- Made `EndpointIndexer` a public final helper (like `PathNormalizer`) rather than package-private so Wave 2 `TryMatchService` in `admin` can call it without relocating
- Preserved byte-for-byte observable compile semantics from former `toIndexedEndpoint` / `compileBodyRegex`

## Deviations from Plan

None - plan executed exactly as written.

**Total deviations:** 0
**Impact on plan:** N/A

## Issues Encountered

None — set `JAVA_HOME` to Zulu JDK 21.0.9 for Maven (shell default was JDK 8).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

Ready for Wave 2 TryMatchService ephemeral single-endpoint tables using `EndpointIndexer.index`. No TryMatch API, Flyway, or Maven deps in this plan.

## Verification

```text
mvn -Dtest=EndpointIndexerTest test  (JAVA_HOME=zulu-jdk21.0.9)
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

## Self-Check: PASSED

- [x] EndpointIndexer.java exists with `index` method
- [x] RouteRegistry references EndpointIndexer; no private `toIndexedEndpoint`
- [x] EndpointIndexerTest green (5 tests)
- [x] No Flyway / RequestLog / pom.xml changes

---
*Phase: 18-try-match-dry-run*
*Completed: 2026-07-31*
