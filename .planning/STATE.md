---
gsd_state_version: 1.0
milestone: v2.0
milestone_name: Production Power & Extensibility
current_phase: 12.1
current_phase_name: INSERTED
status: phase_inserted
stopped_at: Phase 12.1 planned — 3 plans ready
last_updated: "2026-07-28T09:45:39.819Z"
last_activity: 2026-07-28
last_activity_desc: Phase 12.1 directory + ROADMAP entry created
progress:
  total_phases: 5
  completed_phases: 5
  total_plans: 33
  completed_plans: 33
  percent: 100
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-07-24)

**Core value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。
**Current focus:** Phase 12.1 — Address tech debt: IMEX/OAS WR polish

## Current Position

Phase: 12.1 — Address tech debt: IMEX/OAS WR polish (INSERTED)
Plan: 0 plans (not planned yet)
Status: Inserted after v2.0 audit option B — discuss then plan
Last activity: 2026-07-28 — Phase 12.1 directory + ROADMAP entry created

## Performance Metrics

**Velocity:**

- Total plans completed: 30+ (v1 + v2 through Phase 10)
- Average duration: ~45 min/plan (inline sequential)

**By Phase:**

| Phase | Plans | Status |
|-------|-------|--------|
| 01 | 6/6 | Complete |
| 02 | 7/7 | Complete |
| 08 | 3/3 | Complete |
| 09 | 7/7 | Complete |
| 10 | 6/6 | Complete |
| 11 | 3/9 | In Progress |
| Phase 10 P01 | 25min | 2 tasks | 19 files |
| Phase 10 P02 | 22min | 2 tasks | 4 files |
| Phase 10 P05 | 35min | 2 tasks | 3 files |
| Phase 10 P03 | 55min | 2 tasks | 4 files |
| Phase 10 P04 | 25min | 2 tasks | 5 files |
| Phase 10 P06 | 90min | 2 tasks | 3 files |
| Phase 11-config-import-export P01 | 9 min | 2 tasks | 8 files |
| Phase 11 P02 | 8 min | 1 tasks | 13 files |
| Phase 11-config-import-export P03 | 11 min | 1 tasks | 7 files |
| Phase 11-config-import-export P04 | 11 min | 2 tasks | 3 files |
| Phase 11-config-import-export P05 | 20 min | 2 tasks | 3 files |
| Phase 11-config-import-export P06 | 20 min | 2 tasks | 6 files |
| Phase 11-config-import-export P07 | 12 min | 2 tasks | 4 files |
| Phase 11-config-import-export P08 | 18 min | 2 tasks | 2 files |
| Phase 11-config-import-export P09 | 38min | 2 tasks | 6 files |
| Phase 12-openapi P01 | 14 min | 2 tasks | 12 files |
| Phase 12-openapi P02 | 18 min | 2 tasks | 11 files |
| Phase 12-openapi P03 | 27min | 2 tasks | 5 files |
| Phase 12-openapi P04 | 28min | 2 tasks | 4 files |
| Phase 12-openapi P05 | 50 min | 2 tasks | 5 files |
| Phase 12-openapi P06 | 7 min | 2 tasks | 5 files |
| Phase 12-openapi P07 | 10 min | 2 tasks | 2 files |
| Phase 12-openapi P08 | 26 min | 2 tasks | 3 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- Phase 2 routing spine: immutable `RoutingTable` + `AtomicReference` (D-08)
- Mock plane 404 is plain JSON, not ProblemDetail (D-03)
- Path normalization shared between store and dispatch (D-11)
- Dev/E2E ports: 18080/18081/15173 to avoid 8080 conflicts
- Mandatory automated testing for features/UI (CONVENTIONS.md)
- [Phase 08-postgresql]: PG profile sets flyway jsonFormat empty string for PostgreSQL seed INSERTs — v1 Pitfall 2/4 — PG rejects H2 FORMAT JSON clause
- [Phase 10]: MalformedPayload + Tomcat close vs RST helpers unit-locked in 10-02; FAULT-04/05/06/07 proven observable in ExtendedFaultDispatchIT (10-03)
- [Phase 10]: FAULT-08 Alert uses AntD 6 title prop; timeout Radio.Button for RTL aria — message deprecated; options API lacked accessible names in Vitest
- [Phase 10]: startAsync before DelayScheduler.schedule for waitMs=0 faults — schedule(0) raced past unset AsyncContext; clients hung without RST/close
- [Phase 10]: 10-04: status sentinel from executor; summary prefix only; DELAY_SATURATED unprefixed — Pattern 7 minimal logging without Flyway
- [Phase 10]: 10-06: E2E uses Radio.Button wrapper click + textbox body selector; gateway 504 preferred for D-19 journey
- [Phase 11]: Seed UUID `11111111-1111-4111-8111-111111111111` + path `GET /imex/seed-conflict` for conflict fixtures (documented in ImportExportApiTest javadoc; JSON comments forbidden)
- [Phase 11]: RoundTrip IT uses Assumptions.abort until 11-09; ApiTest methods stay RED (404) until 11-04+; Vitest/Playwright use skip stubs so UI suite stays green
- [Phase 11]: Reuse domain MockConfig on PackageEndpoint.config — no second wire config model (D-01) — IMEX package embeds existing admin/domain shape; parallel DTO would drift from create/update validation
- [Phase 11]: ConfigPackageDocument rejects unknown top-level keys; nested MockConfig keeps ignoreUnknown — Pitfall 5 — strict package envelope, evolvable nested config
- [Phase 11]: ImexProperties uses @ConfigurationProperties(prefix=mock.imex) + @EnableConfigurationProperties on MockBoardApplication — Project had no prior ConfigurationProperties beans (only @Value); Boot-native binding matches plan and keeps maxBytes injectable for 11-05/11-06
- [Phase 11]: ImportValidationException carries optional code IMEX_VALIDATION or PAYLOAD_TOO_LARGE plus ErrorEntry path/message list — Mirrors OptimisticLockException code property pattern; UI maps errors[] for IMEX-05 recoverable validation
- [Phase 11]: includeSettings null defaults to true; anonymize null/false preserves UUIDs (D-01/D-03) — Matches ExportRequest javadoc and CONTEXT defaults for backup vs share
- [Phase 11]: Anonymize regenerates both endpoint UUID and every responses[].id (RESEARCH A3) — Share packages must not leak branch correlation ids
- [Phase 11]: conflictKey uses local endpoint UUID; previewConflicts substitutes seeded UUID into fixture — Hibernate @GeneratedValue rejects assigned-id save; Resolution matching prefers local id
- [Phase 11]: Dedicated ImportTransactionApplier bean avoids Spring self-invocation defeating @Transactional — Facade calls applier then registry.rebuild() once after commit (D-17)
- [Phase 11]: MockEndpoint PrePersist + Persistable.markNewForImport for assigned-id IMEX inserts — GenerationType.UUID caused Detached entity on persist; PrePersist preserves UUID round-trip
- [Phase 11]: Client imex.ts mirrors endpoints.ts Result union + ProblemDetail errors[] for IMEX-05 — Unlocks 11-08 ConfigMigrationPage without inventing fetch/error patterns
- [Phase 11]: AppShell refetch on pathname === / for LIVE list after return from /migration (D-16) — Endpoints state lives in AppShell; EndpointsPage does not remount-refetch on revisit
- [Phase 11]: Only D-09 Vitest unskipped in 11-08; remaining ConfigMigrationPage stubs for 11-09 — Plan 11-08 requires at least D-09 green; success/ProblemDetail/export-selected deferred to 11-09 Task 1
- [Phase 11]: Paste JSON TextArea; Vitest uses fireEvent.change for package JSON — userEvent.type treats brace as keyboard descriptor; TextArea matches UI-SPEC no-Monaco
- [Phase 11]: SpaFallback /migration forward for Spring-static SPA deep links — Parity with /logs and /settings; Playwright deep link otherwise 404s as static resource
- [Phase 11]: E2E empty REPLACE unchecks importSettings — Empty package has no settings; importSettings=true triggers IMEX_VALIDATION
- [Phase 12]: ApiTest stubs assert 404 until 12-04/12-05 — Keeps surefire green while naming Nyquist targets for later waves
- [Phase 12]: swagger-parser 2.1.45 coexists with springdoc jakarta swagger-core — dependency:tree green without dependencyManagement alignment
- [Phase 12-openapi]: Sniff with tools.jackson JSON + SnakeYAML before OpenAPIParser — Keeps swagger Jackson 2 isolated to parser; D-19 sniff before conversion
- [Phase 12-openapi]: safelyResolveURL empty allowList + hard-fail external ref messages — SSRF A1: no readLocation; unresolved http(s) refs fail preview without network
- [Phase 12-openapi]: Non-JSON schema-only MediaTypes yield empty body; default branch prefers literal 200 then first 2xx; soft-warn kind 非 HTTP for ws/wss — Locks RESEARCH Q2 + D-09 preference + UI-SPEC Alert kind for OAS-05
- [Phase 12-openapi]: Omit POST /import until 12-05; preview defaultAction SKIP when exists else null — Avoid half-wired writes; D-13 conflict default; UI hides action on non-conflict
- [Phase 12-openapi]: OpenAPI import: applier.apply then RouteRegistry.rebuild once; SKIP default; OVERWRITE keeps UUID — IMEX D-17 pattern; D-13/D-15/D-21
- [Phase 12-openapi]: findAllByMethodAndPath for OAS conflict detect; Jackson-2 JsonNode examples via toString in writeCompact — File H2 duplicates + swagger-parser Jackson 2 isolation
- [Phase 12-openapi]: Stub OpenApiImportPage Title-only until 12-07; keep AppShell / refetch for D-04 — Plan 12-06 wires nav+client only; full wizard is 12-07; list freshness already handled by pathname === /
- [Phase 12-openapi]: OpenApiImportPage groups by first tag; AntD Alert title; Rule 4 invalidate — Avoids multi-tag duplicate keys; AntD 6 deprecates message; UI-SPEC Rule 4
- [Phase 12-openapi]: LiveIT OVERWRITE-if-exists for file H2 /pets residue — Ensures fixture Fluffy body is asserted on mock plane after prior runs
- [Phase 12-openapi]: E2E clears /pets via admin DELETE before paste journey — AntD Select OVERWRITE option not reliably visible in Playwright

### Pending Todos

- Manual: retry `podman build -t mock-board:phase1 .` when ghcr pull network stable (01-06 Dockerfile)
- Manual UI-SPEC: Tag color / Chinese help readability sign-off (FAULT-08)

### Blockers/Concerns

(none — v1.0 shipped; Phase 10 automated gate green)

### Roadmap Evolution

- Phase 12.1 inserted after Phase 12: Address tech debt: IMEX/OAS WR polish (URGENT)

## Deferred Items

| Category | Item | Status | Deferred At |
|----------|------|--------|-------------|
| Deploy | Podman image build local verify | retry when network stable | Phase 1 01-06 |

## Session Continuity

**Stopped at:** Phase 12.1 planned — 3 plans ready

Last session: 2026-07-28T09:45:39.740Z
Resume file: .planning/phases/12.1-address-tech-debt-imex-oas-wr-polish/12.1-01-PLAN.md

## Operator Next Steps

- `/gsd-discuss-phase 12.1` — scope which WR-* / isolation items to fix vs defer
- Then `/gsd-plan-phase 12.1` → `/gsd-execute-phase 12.1`
- After 12.1: `/gsd-audit-milestone` → `/gsd-complete-milestone v2.0`
