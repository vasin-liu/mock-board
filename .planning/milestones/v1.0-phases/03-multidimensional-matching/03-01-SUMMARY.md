---
phase: 03-multidimensional-matching
plan: 01
subsystem: api
tags: [jsonpath, flyway, path-matching, spring-pathpattern, h2]

requires:
  - phase: 02-end-to-end-skeleton
    provides: PathNormalizer baseline, Flyway V1 schema, UNIQUE(method,path) routing spine
provides:
  - Jayway JsonPath 3.0.0 with Jackson3JsonProvider startup config
  - Flyway V2 drops method+path unique index and creates global_settings table
  - PathType enum and PathPatternClassifier (classify, validate, compile, specificityScore)
  - PathNormalizer.normalizeDecode for URL decode and double-slash collapse
affects: [03-02, 03-03, 03-04, 03-05, 03-06]

tech-stack:
  added: [com.jayway.jsonpath:json-path:3.0.0]
  patterns: [static utility classifier SP-8, Flyway portable DDL, case-sensitive PathPatternParser]

key-files:
  created:
    - src/main/resources/db/migration/V2__phase3_schema.sql
    - src/main/java/com/mockboard/config/JsonPathConfig.java
    - src/main/java/com/mockboard/engine/matching/PathType.java
    - src/main/java/com/mockboard/engine/matching/PathPatternClassifier.java
    - src/test/java/com/mockboard/config/JsonPathConfigTest.java
    - src/test/java/com/mockboard/engine/matching/PathPatternClassifierTest.java
  modified:
    - pom.xml
    - src/main/java/com/mockboard/engine/routing/PathNormalizer.java
    - src/test/java/com/mockboard/admin/MockEndpointApiTest.java
    - src/test/java/com/mockboard/engine/routing/PathNormalizerTest.java

key-decisions:
  - "H2 PRIMARY KEY DEFAULT syntax uses DEFAULT before PRIMARY KEY for PostgreSQL-mode portability"
  - "PathPatternParser configured caseSensitive=true per D-06"
  - "Duplicate method+path allowed after V2; MockEndpointApiTest expects 201 not 409"

patterns-established:
  - "PathPatternClassifier: final static utility for classify/validate/compile/score (SP-8)"
  - "Regex paths scored at 1000+length; non-regex uses per-segment weights + length bonus"

requirements-completed: [MATCH-01, MATCH-02, MATCH-05, MATCH-07, LIVE-02]

duration: 28min
completed: 2026-06-24
---

# Phase 3 Plan 1: Schema migration + json-path dep + PathPatternClassifier + PathNormalizer decode Summary

**Phase 3 foundation: Jayway JsonPath 3 Jackson 3 wiring, Flyway V2 schema for overlapping patterns, and path classification/scoring utilities with URL-decode normalization.**

## Performance

- **Duration:** 28 min
- **Started:** 2026-06-24T08:58:00Z
- **Completed:** 2026-06-24T09:26:00Z
- **Tasks:** 3
- **Files modified:** 10

## Accomplishments

- Added `json-path:3.0.0` with `JsonPathConfig` setting `Jackson3JsonProvider` defaults at startup
- Flyway V2 drops `idx_mock_endpoint_method_path` and creates `global_settings` for MATCH-07 fallback
- Implemented `PathPatternClassifier` with EXACT/PARAM/WILDCARD/REGEX detection, validation, compilation, and D-04 specificity scoring
- Extended `PathNormalizer.normalizeDecode` for percent-decoding and `//` collapse

## Task Commits

Each task was committed atomically:

1. **Task 1: json-path dependency + JsonPathConfig** - `2b4e257` (feat)
2. **Task 2: Flyway V2 migration + duplicate test update** - `26e17c5` (feat)
3. **Task 3: PathType + PathPatternClassifier + PathNormalizer decode** - `5ba6dfe` (feat)

**Plan metadata:** pending (docs commit)

## Files Created/Modified

- `pom.xml` - Jayway JsonPath 3.0.0 dependency
- `src/main/java/com/mockboard/config/JsonPathConfig.java` - Jackson 3 provider bootstrap
- `src/main/resources/db/migration/V2__phase3_schema.sql` - Drop unique index, add global_settings
- `src/main/java/com/mockboard/engine/matching/PathType.java` - Path classification enum
- `src/main/java/com/mockboard/engine/matching/PathPatternClassifier.java` - Classify, validate, compile, score
- `src/main/java/com/mockboard/engine/routing/PathNormalizer.java` - Added normalizeDecode()
- `src/test/java/com/mockboard/config/JsonPathConfigTest.java` - Provider verification
- `src/test/java/com/mockboard/engine/matching/PathPatternClassifierTest.java` - Classifier unit tests
- `src/test/java/com/mockboard/engine/routing/PathNormalizerTest.java` - Decode normalization tests
- `src/test/java/com/mockboard/admin/MockEndpointApiTest.java` - Duplicate method+path now allowed (201)

## Decisions Made

- H2 in PostgreSQL mode requires `DEFAULT 1 PRIMARY KEY` column order (not `PRIMARY KEY DEFAULT 1`)
- PathPatternParser uses `setCaseSensitive(true)` per D-06
- `{param}` segments are match-only in Phase 3 — no capture maps (D-03 deferred to Phase 5)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] H2 DDL syntax for global_settings primary key**
- **Found during:** Task 2 (Flyway V2 migration)
- **Issue:** `PRIMARY KEY DEFAULT 1` syntax rejected by H2 MODE=PostgreSQL
- **Fix:** Reordered to `BIGINT NOT NULL DEFAULT 1 PRIMARY KEY`
- **Files modified:** `src/main/resources/db/migration/V2__phase3_schema.sql`
- **Verification:** `mvn -q test` green after H2 DB reset
- **Committed in:** `26e17c5` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 bug)
**Impact on plan:** Required for migration portability on H2+PostgreSQL. No scope creep.

## Issues Encountered

- Failed V2 migration left H2 file DB in failed state; resolved by fixing DDL and deleting `data/mockboard.*.db` for clean re-migrate

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Ready for 03-02 (PathMatcher, QueryMatcher, HeaderMatcher) — classifier and compiled pattern objects available
- `global_settings` table exists; entity/API wiring deferred to 03-04/03-06
- JsonPath provider ready for 03-03 BodyMatcher

## Verification Results

| Check | Command | Result |
|-------|---------|--------|
| Task 1 compile | `mvn -q compile` | PASS |
| Task 1 dependency | `mvn dependency:tree -Dincludes=com.jayway.jsonpath:json-path` | PASS (3.0.0) |
| Task 1 provider | `mvn -q -Dtest=JsonPathConfigTest test` | PASS |
| Task 2 migration | `mvn -q test` | PASS |
| Task 3 unit tests | `mvn -q -Dtest=PathPatternClassifierTest,PathNormalizerTest test` | PASS |

## Self-Check: PASSED

---
*Phase: 03-multidimensional-matching*
*Completed: 2026-06-24*
