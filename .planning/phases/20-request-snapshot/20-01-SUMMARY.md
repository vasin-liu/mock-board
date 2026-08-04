---
phase: 20-request-snapshot
plan: 01
subsystem: database
tags: [flyway, jpa, request-log, seed-completeness, snapshot, SNAP-01]

requires:
  - phase: 20-request-snapshot
    provides: Wave 0 Nyquist stubs + CallLogEvent fixture inventory (20-00)
  - phase: 07-call-logs-attribution
    provides: request_log table + RequestLog entity + JSONB attribution pattern
provides:
  - Flyway V5 additive request_log snapshot columns (D-05)
  - RequestLog JPA mapping + D-04 revised privacy javadoc
  - SeedCompleteness enum with snake_case toApiValue (D-11)
affects:
  - 20-02 RequestSnapshotCapture (already parallel)
  - 20-03 finalizeLog + writer wiring
  - 20-04 RequestLogResponse / GET detail seedCompleteness

tech-stack:
  added: []
  patterns:
    - "Additive Flyway ALTER only (V4 lineage); no partial indexes on H2"
    - "@JdbcTypeCode(SqlTypes.JSON) jsonb maps + @JdbcTypeCode(SqlTypes.CLOB) for body text"
    - "LogOutcome-style enum toApiValue snake_case for admin JSON"

key-files:
  created:
    - src/main/resources/db/migration/V5__request_log_snapshot.sql
    - src/main/java/com/mockboard/logging/SeedCompleteness.java
  modified:
    - src/main/java/com/mockboard/domain/RequestLog.java

key-decisions:
  - "request_body_text stays CLOB in V5; entity uses SqlTypes.CLOB + columnDefinition clob so Hibernate validate matches H2"
  - "Do not mark SNAP-01/SNAP-04 requirement checkboxes complete yet — schema/contract only; capture/default-off ITs land in later waves (align with 20-02)"

patterns-established:
  - "Snapshot columns nullable/false-by-default until mock.logs.snapshot-enabled (T-20-01)"
  - "SeedCompleteness wire values: method_path_only | query_headers | body_partial | body_full"

requirements-completed: []  # SNAP-01/04 partial (storage only); full reqs close in 20-03..20-06

coverage:
  - id: D1
    description: Flyway V5 adds query/headers JSON, body CLOB, present/truncated NOT NULL false
    requirement: SNAP-01
    verification:
      - kind: integration
        ref: mvn -q -Dtest=RequestLogWriterTest failsafe:integration-test failsafe:verify -Dit.test=com.mockboard.admin.RequestLogIT (Flyway → version v5)
        status: pass
    human_judgment: false
  - id: D2
    description: RequestLog maps five snapshot fields; javadoc D-04 opt-in + D-08 no response body
    requirement: SNAP-01
    verification:
      - kind: unit
        ref: mvn -q -Dtest=RequestLogWriterTest test
        status: pass
      - kind: integration
        ref: RequestLogIT boots with Hibernate validate against V5
        status: pass
    human_judgment: false
  - id: D3
    description: SeedCompleteness four constants + snake_case toApiValue
    requirement: SNAP-01
    verification:
      - kind: other
        ref: SeedCompleteness.java METHOD_PATH_ONLY..BODY_FULL + toApiValue
        status: pass
    human_judgment: false

duration: 50min
completed: 2026-08-04
status: complete
---

# Phase 20 Plan 01: Flyway V5 + RequestLog + SeedCompleteness Summary

**Additive V5 snapshot columns on `request_log`, JPA-mapped with D-04 opt-in privacy javadoc, plus `SeedCompleteness` snake_case API enum — storage contract only, capture still off.**

## Performance

- **Duration:** 50 min
- **Started:** 2026-08-04T12:02:46Z
- **Completed:** 2026-08-04T12:52:00Z
- **Tasks:** 2/2
- **Files modified:** 3

## Accomplishments

- Added `V5__request_log_snapshot.sql` with nullable query/headers JSONB, body CLOB, and NOT NULL false present/truncated flags (D-05)
- Mapped all five columns on `RequestLog`; revised class javadoc for opt-in snapshot path; response body/headers remain unstored (D-04/D-08)
- Introduced `SeedCompleteness` (`METHOD_PATH_ONLY` | `QUERY_HEADERS` | `BODY_PARTIAL` | `BODY_FULL`) with `toApiValue` snake_case (D-11)
- Hibernate validate green after CLOB typing on `request_body_text`

## Task Commits

Each task was committed atomically:

1. **Task 1: Create V5__request_log_snapshot.sql (D-05)** - `1b28ab4` (feat)
2. **Task 2: Map RequestLog entity + SeedCompleteness enum** - `d4eeb1f` (feat)

**Plan metadata:** `e4ce313` (docs: complete Flyway V5 RequestLog SeedCompleteness plan)

## Files Created/Modified

- `src/main/resources/db/migration/V5__request_log_snapshot.sql` — additive snapshot columns
- `src/main/java/com/mockboard/domain/RequestLog.java` — fields + D-04 javadoc + CLOB mapping
- `src/main/java/com/mockboard/logging/SeedCompleteness.java` — completeness contract enum

## Decisions Made

- Keep Flyway body column as `CLOB`; map with `@JdbcTypeCode(SqlTypes.CLOB)` + `columnDefinition = "clob"` so H2 Hibernate validate does not expect `varchar(255)`
- Leave SNAP-01 / SNAP-04 REQUIREMENTS checkboxes open — this plan delivers schema/entity/enum only

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Hibernate schema validation CLOB vs VARCHAR**
- **Found during:** Task 2 verify (`RequestLogIT`)
- **Issue:** Bare `String requestBodyText` mapped as VARCHAR(255); Flyway V5 created CLOB → SessionFactory failed to start
- **Fix:** `@JdbcTypeCode(SqlTypes.CLOB)` + `columnDefinition = "clob"` on the entity field (plan discretionary CLOB/TEXT path)
- **Files modified:** `RequestLog.java`
- **Commit:** `d4eeb1f`

**2. [Rule 3 - Blocking] Verify lifecycle skips frontend npm + scopes surefire**
- **Found during:** Task 1/2 verify
- **Issue:** Full `mvn verify` hit `frontend-maven-plugin` `npm ci` exit -4051 on prepare-package; parallel 20-02 WIP briefly broke compile-safe Wave 0 capture tests
- **Fix:** Ran `mvn -Dtest=RequestLogWriterTest test failsafe:integration-test failsafe:verify -Dit.test=com.mockboard.admin.RequestLogIT` under JDK 21 (same gate intent as plan; skip unrelated npm / capture WIP)
- **Files modified:** none (verify invocation only)
- **Commit:** n/a

## Threat Flags

None beyond plan register — schema defaults preserve capture-off until 20-03 config wiring (T-20-01).

## Known Stubs

None in this plan's artifacts. Capture/redact/writer wiring remains in later plans (intentional).

## Self-Check: PASSED

- FOUND: `src/main/resources/db/migration/V5__request_log_snapshot.sql`
- FOUND: `src/main/java/com/mockboard/domain/RequestLog.java` (`requestSnapshotPresent`, CLOB body)
- FOUND: `src/main/java/com/mockboard/logging/SeedCompleteness.java` (`BODY_FULL`, `toApiValue`)
- FOUND commits: `1b28ab4`, `d4eeb1f`
