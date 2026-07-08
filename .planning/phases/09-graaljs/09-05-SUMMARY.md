---
phase: 09-graaljs
plan: 05
subsystem: persistence
tags: [flyway, call-logs, dynamic-render, migration]

requires: [09-03]
provides:
  - Flyway V4 dynamic_render_failed + render_failure_kind/message (D-17)
  - RenderFailureKind enum with lowercase JPA converter
  - CallLogEvent / RequestLogWriter / RequestLogResponse generalized chain (D-18 backend)
  - MigrationPostgresIT V4 column assertions
  - RequestLogIT script/template failure persistence proofs
affects: [09-04, 09-06]

tech-stack:
  added: []
  patterns:
    - "template_render_failed renamed to dynamic_render_failed with kind+message columns"
    - "RenderFailureKindConverter stores lowercase API values in VARCHAR(16)"
    - "RequestLogWriter truncates render_failure_message to 1024 on persist"

key-files:
  created:
    - src/main/resources/db/migration/V4__request_log_dynamic_render.sql
    - src/main/java/com/mockboard/domain/RenderFailureKind.java
    - src/main/java/com/mockboard/domain/RenderFailureKindConverter.java
    - src/test/java/com/mockboard/logging/RequestLogIT.java
  modified:
    - src/main/java/com/mockboard/domain/RequestLog.java
    - src/main/java/com/mockboard/logging/CallLogEvent.java
    - src/main/java/com/mockboard/logging/RequestLogWriter.java
    - src/main/java/com/mockboard/admin/dto/RequestLogResponse.java
    - src/main/java/com/mockboard/dispatch/MockDispatchFilter.java
    - src/test/java/com/mockboard/MigrationPostgresIT.java
    - src/test/java/com/mockboard/logging/RequestLogWriterTest.java

key-decisions:
  - "Partial index on dynamic_render_failed omitted — H2 PG mode compatibility (documented in V4 SQL)"
  - "MockDispatchFilter ResponseWriteResult wired with kind/message for compile + log attribution ahead of 09-04 polish"

patterns-established:
  - "dynamicRenderFailed + renderFailureKind + renderFailureMessage end-to-end from CallLogEvent to admin API"

requirements-completed: [DYN-06]

coverage:
  - id: L1
    description: "V4 migration applies on H2 and PostgreSQL with renamed column + new fields"
    requirement: DYN-06
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/MigrationPostgresIT.java"
        status: pass
    human_judgment: false
  - id: L2
    description: "SCRIPT/TEMPLATE failure kind and message persist via writer and admin API"
    requirement: DYN-06
    verification:
      - kind: integration
        ref: "src/test/java/com/mockboard/logging/RequestLogIT.java"
        status: pass
    human_judgment: false

duration: 40min
completed: 2026-07-08
---

# Plan 09-05 Summary: Flyway V4 Log Generalization

## What was built

Generalized call-log schema and Java model from template-only `templateRenderFailed` to dynamic render failure with kind and message (D-17/D-18 data layer).

- **V4 migration** — renames `template_render_failed` → `dynamic_render_failed`; adds `render_failure_kind` and `render_failure_message`; backfills `template` kind for existing failure rows.
- **RenderFailureKind** — `TEMPLATE` | `SCRIPT` enum with lowercase JPA converter matching API values.
- **Entity/DTO/event chain** — `RequestLog`, `CallLogEvent`, `RequestLogWriter`, `RequestLogResponse` expose `dynamicRenderFailed`, `renderFailureKind`, `renderFailureMessage`.
- **RequestLogIT** — writer persistence + admin GET `/api/logs` JSON assertions; message truncated to 1024 chars.
- **MigrationPostgresIT** — asserts V4 columns on `postgres:16-alpine`.

## Deviations

1. **MockDispatchFilter updated** — Plan deferred dispatch to 09-04, but `CallLogEvent` signature change and verification (`rg templateRenderFailed`) required minimal `ResponseWriteResult` + `finalizeLog` wiring with kind/message from `writeDynamicRenderFailure`.
2. **Partial index skipped** — Research suggested `CREATE INDEX ... WHERE dynamic_render_failed`; omitted with SQL comment for H2 MODE=PostgreSQL compatibility.
3. **RequestLogIT** — Removed `@AfterEach shutdownWriter()` on shared Spring bean (was stopping worker between tests).

## Verification

```
./build.ps1 -q test                                              → PASS
./build.ps1 -q "-Dit.test=MigrationPostgresIT,RequestLogIT" verify → PASS (15 IT tests)
rg "templateRenderFailed" src/main/java                          → no matches
```

## Self-Check: PASSED
