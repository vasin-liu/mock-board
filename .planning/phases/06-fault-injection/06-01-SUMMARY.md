---
phase: 06-fault-injection
plan: 01
subsystem: api
tags: [delay, async, bulkhead, fault-injection]
requires:
  - phase: 05-template-dynamic-response
    provides: template dispatch spine and ResponseBranch model
provides:
  - Nullable per-branch delayMs (1–60000 ms) with Bean Validation
  - DelayScheduler bulkhead (platform-thread STPE + bounded queue)
  - Async delayed dispatch path in MockDispatchFilter (Servlet AsyncContext)
tech-stack:
  added: []
  patterns: [match -> delay -> render/write, saturation 503 fast-fail]
key-files:
  created:
    - src/main/java/com/mockboard/dispatch/DelayScheduler.java
    - src/main/java/com/mockboard/dispatch/DelayHandle.java
    - src/main/java/com/mockboard/dispatch/DelayResult.java
    - src/test/java/com/mockboard/dispatch/DelaySchedulerTest.java
    - src/test/java/com/mockboard/dispatch/FaultDispatchIT.java
    - src/test/java/com/mockboard/dispatch/FaultDispatchSaturatedIT.java
  modified:
    - src/main/java/com/mockboard/domain/MockConfig.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilterConfig.java
    - src/main/java/com/mockboard/engine/matching/IndexedBranch.java
    - src/main/java/com/mockboard/engine/matching/MatchResult.java
    - src/main/java/com/mockboard/engine/routing/RouteRegistry.java
    - src/main/resources/application.yml
requirements-completed: [FAULT-01, FAULT-03]
completed: 2026-06-30
---

# Plan 06-01 Summary

**Backend vertical slice: fixed per-branch `delayMs`, async bulkhead scheduling, and non-blocking mock dispatch.**

## Accomplishments

- Added nullable `responses[].delayMs` (`Integer`, `@Min(1)` `@Max(60000)`, OpenAPI `@Schema`) on `ResponseBranch`
- Propagated `delayMs` through `IndexedBranch`, `MatchResult`, and `RouteRegistry` snapshot rebuild (D-33)
- Implemented `DelayScheduler` with `ScheduledThreadPoolExecutor`, semaphore slots, bounded queue, cancel-on-abort
- Refactored `MockDispatchFilter` delayed path: enqueue → `AsyncContext` → render/write after delay; saturated → immediate 503 JSON
- Configured `mock.delay.pool-size` / `mock.delay.queue-capacity` in `application.yml`

## Tests

- `DelaySchedulerTest` — schedule, cancel, saturation, non-blocking enqueue
- `FaultDispatchIT` — delay timing, live reload, concurrency
- `FaultDispatchSaturatedIT` — 503 when pool+queue full (tiny pool via `@DynamicPropertySource`)
- `MockEndpointApiTest` — delayMs null ok, 0 and out-of-range rejected

## Deviations

- Saturation IT extracted to `FaultDispatchSaturatedIT` (separate Spring context with `pool-size=1`, `queue-capacity=0`) because nested `@DynamicPropertySource` did not isolate pool settings reliably
- `DelayScheduler` registered as `@Bean` in `MockDispatchFilterConfig` (not `@Component`) to avoid Spring constructor-injection issues
- Frontend/UI deferred to plans 06-02+ per plan scope
