---
phase: 07-call-logs-attribution
plan: 01
subsystem: api
tags: [call-logs, attribution, async-writer, dispatch]
requires:
  - phase: 06-fault-injection
    provides: async delay dispatch and fault path markers
provides:
  - Flyway V3 request_log table with JSONB attribution
  - Async bounded RequestLogWriter (queue + batch JPA + FIFO retention)
  - AttributionBuilder with Stage 1/2 narratives and static fallback explanations
  - RoutingTable.matchContext() for rich match snapshots
  - Admin GET/DELETE /api/logs with server pagination and filters
  - MockDispatchFilter logging on all five LogOutcome paths
tech-stack:
  added: []
  patterns: [offer-drop queue, dispatch-time attribution, paginated admin API]
key-files:
  created:
    - src/main/resources/db/migration/V3__request_log.sql
    - src/main/java/com/mockboard/domain/RequestLog.java
    - src/main/java/com/mockboard/repository/RequestLogRepository.java
    - src/main/java/com/mockboard/logging/LogOutcome.java
    - src/main/java/com/mockboard/logging/CallLogEvent.java
    - src/main/java/com/mockboard/logging/AttributionPayload.java
    - src/main/java/com/mockboard/logging/AttributionBuilder.java
    - src/main/java/com/mockboard/logging/RequestLogWriter.java
    - src/main/java/com/mockboard/engine/matching/MatchContext.java
    - src/main/java/com/mockboard/admin/RequestLogController.java
    - src/main/java/com/mockboard/admin/RequestLogService.java
    - src/main/java/com/mockboard/admin/dto/RequestLogResponse.java
    - src/main/java/com/mockboard/admin/dto/RequestLogPageResponse.java
    - src/test/java/com/mockboard/logging/RequestLogWriterTest.java
    - src/test/java/com/mockboard/logging/AttributionBuilderTest.java
    - src/test/java/com/mockboard/admin/RequestLogIT.java
  modified:
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java
    - src/main/java/com/mockboard/engine/routing/RoutingTable.java
    - src/main/resources/application.yml
requirements-completed: [LOG-01, LOG-02, LOG-03]
completed: 2026-07-01
---

# Plan 07-01 Summary

**Backend vertical slice: async bounded call logging, match attribution, dispatch hook on all outcome paths, and admin logs API.**

## Accomplishments

- Added `request_log` Flyway migration and JPA entity capturing metadata only (no bodies/response headers per D-02–D-04)
- Implemented `RequestLogWriter` mirroring `DelayScheduler` semantics: `ArrayBlockingQueue`, `offer()` drop-new, daemon worker batch flush, FIFO retention at configurable cap
- Built `AttributionBuilder` for Stage 1 scoring narrative + Stage 2 rule summaries; static explanations for fallback paths
- Extended `RoutingTable` with `matchContext()` while keeping `match()` backward-compatible
- Exposed `GET /api/logs` (paginated, filtered) and `DELETE /api/logs` (clear all) on admin plane
- Wired `MockDispatchFilter.finalizeLog()` across matched, catchall, global_fallback, no_match, and delay_saturated paths; delayed logs enqueue only in async `onFire` finally

## Tests

- `RequestLogWriterTest` — non-blocking enqueue, batch flush, queue-full drop counter
- `AttributionBuilderTest` — scoring narrative, rule summaries, default branch, catchall detection, static explanations
- `RequestLogIT` — end-to-end mock call → persisted log → API read; all five outcomes; delay duration; pagination; FIFO retention; delay saturation (nested context)

## Deviations

- V3 migration and entity landed in Task 1 RED commit (required for Spring context + IT compilation)
- `RequestLogIT` uses `@BeforeEach` endpoint wipe + global settings reset for test isolation
- `RequestLogIT` nested `@SpringBootTest` classes for delay-saturated pool and low retention-limit scenarios
- Frontend `CallLogsPage` deferred to plan 07-02 per phase split
