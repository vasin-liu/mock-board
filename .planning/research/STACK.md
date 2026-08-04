# Stack Research

**Domain:** mock-board v2.3 — Matching Debug Depth (confirmed live send, panel near-miss, request snapshot)  
**Researched:** 2026-08-04  
**Confidence:** HIGH  
**Milestone scope:** Subsequent milestone on shipped Matching Studio. Locked features: **MATCH-F06** (confirmed live send; default dry-run), **MATCH-F08** (panel-only near-miss / failed-assert summary), **TRY-F01** (optional truncated request snapshot on call logs). Out: MATCH-F04/F05/F07, log-detail near-miss, new protocols.

> **Verdict:** v2.3 needs **zero new Maven or npm dependencies**. Live send is an **admin-mediated** HTTP hop to `localhost:${mock.port}` via Spring **`RestClient`** (already on classpath via `spring-boot-starter-web`) plus Ant Design **Modal** confirmation — not a browser CORS fetch to the mock plane, and not WireMock/MockServer embedding. Near-miss diagnostics are a **first-party DTO extension** of `TryMatchResponse` (MockServer `debugMismatch` / WireMock near-misses as *shape* inspiration only). Request snapshot is a **Flyway + entity/DTO** additive change on `request_log` (size/truncated flags already exist; body content was intentionally omitted). Do **not** add TanStack Query, axios, JsonPath client libs, ranking libraries, or HAR parsers.

## Baseline (validated — do not re-select)

| Layer | Locked stack | In-repo evidence |
|-------|--------------|------------------|
| Runtime | JDK 21, Spring Boot 4.1.0 MVC + virtual threads | `pom.xml` parent |
| Dual plane | `server.port` (admin) + `mock.port` (dispatch filter) | `application.yml`, `MockDispatchFilter` |
| Engine | Custom `RoutingTable.matchContext` / `BranchSelector` / `BodyMatcher` | `engine/matching`, `engine/routing` |
| Try-match | Evaluate-only admin API; **no** dispatch / log / fault side effects | `TryMatchService` javadoc TRY-05 |
| Call logs | Method/path/attribution; **bodies/headers/query not stored** | `RequestLog` D-02–D-04; size+truncated flags only |
| Admin UI | React 19, Ant Design **6.4.x**, Vite 8, plain `fetch` | `mock-board-ui/package.json` |
| Tests | JUnit / failsafe IT, Vitest + RTL, Playwright | existing suites; ITs already use `RestClient` → mock port |

## Recommended Stack

### Core Technologies (v2.3 — keep as-is; extend application code)

| Technology | Version | Purpose in v2.3 | Why Recommended |
|------------|---------|-----------------|-----------------|
| Existing `TryMatchController` / `TryMatchService` | in-app | Keep **default** evaluate-only path; extend response for near-miss | Shipped dry-run is the safe default; live send must be opt-in + confirmed. (HIGH) |
| Spring `RestClient` | Boot 4.1 / Spring Framework 7 (BOM) | Server-side live send: admin → `http://127.0.0.1:${mock.port}` | Same client ITs already use; no new HTTP client library; avoids browser CORS / dual-origin URL discovery. WireMock GUI “Test mapping” / Test Requester *semantics* without embedding WireMock. (HIGH) |
| `MockDispatchFilter` + `RouteRegistry` | in-app | Live send must hit **saved** mock plane (logs, faults, render) | Only path that produces real side effects; draft-only configs are not on the plane until save/rebuild. (HIGH) |
| `BranchSelector` / `QueryMatcher` / `HeaderMatcher` / `BodyMatcher` | in-app | Near-miss diagnostic pass over non-winning branches | Matchers today return `boolean`; add diagnose/collect APIs alongside — do not fork a second engine. MockServer `debugMismatch` pattern (ranked field diffs) without MockServer. (HIGH) |
| Flyway + JPA (`RequestLog`) | BOM-managed | Optional request snapshot columns + writer path | Storage change, not stack change; H2 `MODE=PostgreSQL` + JSONB already proven. (HIGH) |
| Ant Design Modal / Popconfirm / Alert / Descriptions | **6.4.x** | Confirm live send; show near-miss list + failed asserts; warn draft≠live | Already in UI stack; no new confirmation library. (HIGH) |
| React 19 + Vite 8 + Vitest + Playwright | locked | Panel confirm UX, near-miss rendering, snapshot-seeded replay | Automated-testing rule; extend existing `TryMatchPanel` / `CallLogsPage` / E2E helpers. (HIGH) |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| *(none new)* | — | — | Prefer first-party modules under `admin/`, `logging/`, `engine/matching/`, `mock-board-ui/src/`. |
| Existing Jayway JsonPath **3.0.0** + Jackson 3 | pinned / BOM | Failed-assert summaries still evaluate via `evalOne` | Diagnostic mode collects which assert/op/path failed — same engine. (HIGH) |
| Existing `@JdbcTypeCode(SqlTypes.JSON)` | Hibernate via Boot | Persist query/headers snapshot as JSONB | Same pattern as `attribution` column — no new JSON column type lib. (HIGH) |
| Existing `api/tryMatch.ts` + `api/logs.ts` | N/A | Extend types; add live-send client; consume snapshot fields | Keep plain `fetch`; do not introduce TanStack Query for these POSTs. (HIGH) |
| Existing `mock.matching.request-body-max-bytes` | config | Cap live-send / try-match sample bodies | Reuse; add separate **snapshot** cap (e.g. 64 KiB) under `mock.logs.*`. (HIGH) |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| MockMvc / admin API tests | Live-send confirmation contract (reject without flag); near-miss DTO shape | Mirror `TryMatchApiTest`; assert dry-run still never hits mock port. |
| RestClient / dual-port IT | Live send → mock plane writes `request_log` + may apply delay/fault | Pattern already in `BranchDispatchIT`, `TryMatchApiTest` DynamicPropertySource. |
| `BodyMatcher` / branch diagnose unit tests | Failed assert paths, OR-group near-miss ranking | Keep production match path fail-fast boolean; diagnose path collects all failures for panel. |
| Vitest + RTL | Modal confirm gate, near-miss empty/hit states, log seed with snapshot | Extend `TryMatchPanel.test.tsx`, `CallLogsPage.test.tsx`. |
| Playwright | Journey: dry-run → confirm live send → assert call log; optional snapshot → full replay seed | Use existing `MOCK_PLANE_BASE_URL` / admin proxy helpers. |
| Flyway `V5__…` (next after V4) | Snapshot columns | Required for TRY-F01 only; F06/F08 need **no** schema change. |

## Installation

```bash
# ---- Backend: NO new Maven dependencies ----
# Reuse: spring-boot-starter-web (RestClient), Jackson 3, json-path:3.0.0,
#        Flyway, JPA, validation
# Add first-party only:
#   - TryMatch live-send mode / admin proxy to mock.port (confirmed)
#   - NearMissDiagnostic DTOs + diagnose pass on matchers
#   - Request snapshot fields on CallLogEvent / RequestLog / RequestLogWriter
#   - Flyway migration for snapshot columns + mock.logs.request-snapshot.* config

# ---- Frontend: NO new npm packages ----
# Reuse: antd Modal/Popconfirm/Alert/Descriptions/Tag
# Reuse: fetch helpers in mock-board-ui/src/api/
# Add first-party: live-send confirm UX, near-miss panel section, snapshot-aware log seed

# Verify baseline only (expect no new packages):
cd mock-board-ui && npm ls antd
./mvnw -q dependency:tree -Dincludes=com.jayway.jsonpath:json-path
```

## Integration Points (where stack meets code)

| Capability | Integration | Stack usage |
|------------|-------------|-------------|
| **MATCH-F06** default dry-run | Keep `POST` evaluate-only (`TryMatchService.evaluate`) | No dispatch, no `RequestLogWriter.enqueue`, no DelayScheduler — unchanged TRY-05. |
| **MATCH-F06** confirmed live send | New admin action (e.g. `mode=live` / dedicated `POST …/live-send`) that **requires explicit confirm flag** | Server builds HTTP request from sample → `RestClient` to `127.0.0.1:${mock.port}` → return status/headers/body summary (+ optional log id). UI: Ant Design `Modal.confirm` before POST. Browser must **not** call mock port directly (Vite proxies only `/api`; dual-port CORS/host discovery is fragile for shared servers). |
| Live send vs draft | Live send only against **saved** registry | If drawer has unsaved draft, warn “真发使用已保存配置，请先保存” (WireMock Test Requester also hits live stubs, not unsaved editor state). Dry-run keeps draft-first. |
| Live send side effects | Intentional: call log + faults + template/script | Confirmation copy must state 写日志 / 可触发延迟与故障. Cap timeouts in UI/tests for timeout/RST faults. |
| **MATCH-F08** near-miss (panel only) | Extend `TryMatchResponse` with ranked near-miss list + failed assert summaries | On miss or non-default soft paths: walk scoped endpoint branches, count matched dimensions, collect first failed query/header/body asserts. Cap top-N (WireMock-style ≤3). **Do not** persist near-miss on `request_log` this milestone. |
| Near-miss ranking | First-party score (matched dims / failed assert count) | Inspiration: MockServer `matchedFieldCount` + WireMock near-miss distance. Do **not** embed WireMock distance APIs or MockServer. Prefer MockServer-style field diffs over WireMock’s opaque distance for assert UX. |
| Failed assert summary | Diagnostic sibling of `BodyMatcher.evalOne` / group AND | Return path + op + expected vs actual (when cheap); OR groups: summarize which groups failed. Keep live `matches()` boolean fail-fast for dispatch perf. |
| **TRY-F01** request snapshot | Flyway add nullable JSON/text columns; opt-in via config | Persist truncated body (e.g. 64 KiB) + query map + headers; set existing `request_body_truncated` when capped; keep size bytes. Default **off** or team-opt-in to preserve v1 privacy posture until enabled. |
| Snapshot → try-match seed | Extend `listLogs` / detail DTO | When snapshot present, seed method/path/**query/headers/body**; when absent, keep v2.2 Alert (“日志不含请求体”). |
| Auth headers in snapshot | Prefer redact `Authorization` / `Cookie` on persist | v1 LAN assumption (D-05) becomes riskier once bodies/headers stored; redaction is application logic, not a new lib. |

### Critical stack constraint: live send plane

| Approach | New deps? | Recommendation |
|----------|-----------|----------------|
| A. Admin `RestClient` → `localhost:mock.port` + Modal confirm | None | **Choose for v2.3** — WireMock Test Requester UX; dual-port safe; works when UI is proxied to admin only. |
| B. Browser `fetch` to mock plane URL | None (but needs CORS + base URL config) | Reject for shared deploy — Vite has no mock proxy today; SPA origin ≠ mock port. |
| C. In-process “fake dispatch” without HTTP | None | Tempting for tests; **wrong** for F06 — must exercise real filter path (logs/faults). Use HTTP loopback. |
| D. Embed WireMock / MockServer | Forbidden | Project constraint; ownership of matching model. |

### Critical stack constraint: near-miss scope

Panel-only (MATCH-F08). Do not expand call-log detail UI this milestone. Persist nothing new for near-miss — compute on evaluate (and optionally on live-send response if useful, still not stored as near-miss rows).

### Critical stack constraint: snapshot storage

`RequestLog` already has `request_body_size_bytes` + `request_body_truncated` but **never** stores body content (D-02). TRY-F01 is the deliberate reversal under a size cap — still **no** third-party storage/compression libs. Use TEXT/CLOB or JSONB string for body; JSONB for query/headers maps.

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| Admin-mediated live send (`RestClient` loopback) | Browser → mock port | Only if product later unifies origins (single reverse-proxy path for mock) **and** adds CORS — not v2.3. |
| Confirm via Ant Design `Modal.confirm` | Separate “danger zone” page / Postman deep-link | Overkill; WireMock GUI tests in-place. |
| First-party near-miss DTO on try-match | WireMock `/__admin/near-misses/*` or MockServer `PUT /mockserver/debugMismatch` | Inspiration only; embedding forbidden and would fork data model. |
| MockServer-style field diffs | WireMock distance-ranked near misses only | Prefer explicit failed assert/path list for JSON_ASSERT Studio UX. |
| Flyway snapshot columns | External request-bin / MinIO / HAR upload npm | Overkill; team already has `request_log` retention + async writer. |
| Opt-in snapshot config | Always-on full body capture (Mockoon desktop default) | Mockoon stores full transactions locally; mock-board is **shared server** — default must stay lean/safe. |
| Plain `fetch` API modules | `@tanstack/react-query` / axios | Still absent from `package.json`; POST mutations don’t need a cache layer. |
| Diagnose APIs next to matchers | Second matching engine / SpEL / JSON Logic | Drift risk; F07 boolean AST is out of scope. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| New Maven HTTP clients (OkHttp, Apache HttpClient5 explicit) | `RestClient` already available via starter-web | Spring `RestClient` |
| Browser CORS + `VITE_MOCK_PLANE_URL` as primary live-send | Dual-port + shared-host fragility; Vite proxies `/api` only | Admin live-send proxy |
| Embedding WireMock / MockServer | PROJECT constraint; near-miss APIs would lock model | First-party diagnose + DTO |
| npm near-miss / diff libs | Ranking is domain-specific (query/header/assert) | Server-computed diagnostics |
| Client JsonPath for failed asserts | Engine is source of truth | Extend `BodyMatcher` diagnose |
| `@tanstack/react-query` / axios / RHF-Zod **for this milestone** | Not required; drawer already Ant Form + fetch | Extend `api/*.ts` + antd Modal |
| Always storing full unbounded bodies | Disk / privacy / retention blow-up | 64 KiB (or config) truncate + flag |
| Persisting near-miss into call logs | Explicitly out of F08 scope | Panel-only on try-match response |
| Multipart parsers / OAS→assert / boolean AST | F04/F05/F07 out | Defer |
| New UI layout kits | Try-match panel already exists | Ant Design primitives |

## Stack Patterns by Variant

**If live send must support unsaved draft:**
- Require save + registry rebuild first (preferred), **or** temporarily index draft then still dispatch via HTTP only after rebuild.
- Because: mock plane reads `RouteRegistry` snapshot; in-memory draft match ≠ live side effects. Do not invent a parallel dispatch path.

**If product wants Mockoon-like always-on full transaction logs:**
- Still no new deps — widen snapshot defaults and retention — but treat as ops/privacy decision, not a library choice.
- Because: Mockoon desktop assumption ≠ shared-server mock-board.

**If near-miss must explain “why not this branch” for a hit winner’s siblings:**
- Rank non-winning enabled non-default branches by how many dimensions passed; show first failing assert/rule.
- Because: useful when wrong branch wins; still panel-only.

**If snapshot enabled in multi-tenant / stricter environments later:**
- Keep redaction hooks + opt-in flag; consider encrypt-at-rest via DB — still not an app-level crypto dependency for v2.3.
- Because: v2.3 is team LAN debugging depth, not compliance program.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| Spring Boot 4.1.0 `RestClient` | JDK 21, dual-port Tomcat | Already used in test code against `mock.port`. (HIGH) |
| `json-path:3.0.0` | Jackson 3, Boot 4.1 | Unchanged; diagnose uses same `evalOne`. (HIGH) |
| `antd` 6.4.x | React 19 | Modal/Popconfirm/Alert sufficient for confirm + near-miss UI. (HIGH) |
| Flyway 11.x + H2 `MODE=PostgreSQL` | JSONB columns via existing INIT domain | Same pattern as `attribution` JSONB. (HIGH) |
| Existing try-match body cap (1 MiB) | Snapshot cap (e.g. 64 KiB) | Separate knobs: match buffer ≠ log retention body. (HIGH) |
| Vite `/api` proxy | Live send | Live send stays under `/api` → admin; mock plane remains server-local. (HIGH) |

## Sources

- In-repo `TryMatchService.java`, `TryMatchResponse.java`, `TryMatchPanel.tsx`, `RequestLog.java`, `CallLogEvent.java`, `RequestLogWriter.java`, `MockDispatchFilter.java`, `RoutingTable.java`, `BranchSelector.java`, `BodyMatcher.java`, `V3__request_log.sql`, `application.yml`, `pom.xml`, `mock-board-ui/package.json`, `vite.config.ts` — codebase verification (HIGH)
- WireMock verifying / near-misses admin API (`/__admin/near-misses/request`, unmatched near-misses) — inspiration for ranked near-miss **shape**; do not embed (MEDIUM — websearch verified)
- holomekc/wiremock GUI “Test mapping” — in-UI send that hits live stubs and shows which mapping answered — live-send UX precedent (MEDIUM — websearch)
- MockServer `PUT /mockserver/debugMismatch` / troubleshooting matching — per-field diffs, closeness ranking, remediation hints — preferred diagnostic inspiration for assert summaries (MEDIUM — websearch verified)
- Mockoon requests logging — full request/response transaction capture in desktop logs — motivates **optional** truncated snapshot, not always-on unbounded storage on a shared server (MEDIUM — websearch)
- Prior `.planning/research/STACK.md` (v2.2) — zero-new-deps + call-log body gap flagged as Future TRY-F01 (HIGH)
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth scope & non-goals (HIGH)

---
*Stack research for: mock-board v2.3 Matching Debug Depth (live send + panel near-miss + request snapshot)*  
*Researched: 2026-08-04*  
*Confidence: HIGH — zero new dependencies; RestClient loopback live send; first-party near-miss DTOs; Flyway snapshot columns only*
