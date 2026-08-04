# Phase 18: Try-match / dry-run - Research

**Researched:** 2026-07-31
**Domain:** Admin evaluate-only dry-run over shared `RoutingTable.matchContext` + Matching Studio `TryMatchPanel` wiring
**Confidence:** HIGH (locked CONTEXT + verified engine/UI seams; zero new deps)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
### Admin dry-run API contract (TRY-01, TRY-05)
- **D-01:** Add **`POST /api/endpoints/try-match`** (collection-level, not nested under `{id}`). Request body carries `sample` (method, path, query, headers, body) plus match target (`draft` payload and/or `endpointId`). Response returns hit/miss outcome, winning `branchId` / default / no-match, and **`AttributionPayload`** from `AttributionBuilder` (same shape as call logs). Cap sample body size using existing request-body limits; reject oversized with ProblemDetail.
- **D-02:** Dry-run **must** build `MatchRequest` and call the same **`RoutingTable.matchContext` / `BranchSelector` / `BodyMatcher`** path as mock dispatch. **No** client-side JsonPath / assert eval. **Never** enter `MockDispatchFilter`; **never** schedule faults/delays/timeouts; **never** render template/script; **never** write `request_log`.
- **D-03:** Extract shared **`EndpointIndexer`** (or equivalent helper) from `RouteRegistry.rebuild` so draft → `IndexedEndpoint` cannot drift from live rebuild. Golden parity IT: same fixture request → dry-run `branchId` ≡ mock-plane hit for that endpoint config.

### Draft vs saved config (TRY-02)
- **D-04:** Inside EndpointDrawer, try-match is **draft-first**: when the form has endpoint config (create or dirty edit), send `scope: "draft"` with the current Form-mapped endpoint config and evaluate against an **ephemeral single-endpoint** `RoutingTable` (ignore sibling routes for branch clarity). Label result source as **未保存草稿** when draft was used.
- **D-05:** When no draft payload is sent (e.g. saved-only fallback), use `scope: "endpoint"` + `endpointId` against a live-table constraint to that endpoint’s current registry entry; label **已保存**. Do **not** default drawer try-match to full multi-endpoint `live` scoring (sibling priority overlay) — that remains optional later / logs-page tooling, not Phase 18 drawer default.

### Result surface (TRY-03)
- **D-06:** Panel shows: predicted hit **branch** (id + display name/order if available), miss / default-branch outcome, and attribution fields (`explanation`, `scoringNarrative`, matched query/header/body rule strings) using the **same vocabulary** as call-log detail — reuse `AttributionPayload` types from `api/logs.ts`; do not invent a parallel “原因” string builder in React.
- **D-07:** Optional lightweight meta only: HTTP status code configured on the winning branch (config preview). **No** response-body preview, script/template render, or fault simulation in Phase 18.

### Log seed (TRY-04) — no TRY-F01 snapshot
- **D-08:** Seed from recent call-log rows via existing **`GET /api/logs`** (filter by `endpointId` when editing a saved endpoint). Prefill **at least method + path** (`normalizedPath`). Show a Chinese **Alert** when query/headers/body are unavailable for full replay; include API `warnings[]` (or equivalent) so UI and server agree. User pastes missing dimensions manually before run.
- **D-09:** **Do not** add Flyway/`RequestLog` request snapshot columns in Phase 18 — **TRY-F01 stays Future**. Honest partial seed + warning satisfies TRY-04 without privacy/schema expansion.

### TryMatchPanel UI (mount contract from Phase 17)
- **D-10:** Keep locked title **试匹配（不发真实请求）** and `data-testid="try-match-panel"`. Replace Empty placeholder with: sample editors (method, path, query, headers, body), log-seed control, enabled **运行试匹配** (disabled only while request in flight / missing required method+path), and result region. Props from `EndpointDrawer`: draft config getter / form values, optional `endpointId`, dirty vs saved hint.
- **D-11:** Zero new npm/Maven dependencies — Ant Design form controls + existing Monaco/textarea patterns for body; new thin `api/tryMatch.ts` client only.

### Testing
- **D-12:** Backend: MockMvc (or WebTestClient) for try-match contract + failsafe IT proving no log write and branch-id parity vs mock hit. Frontend: Vitest + RTL on `TryMatchPanel` (paste → run mock → attribution render; log seed warning; run CTA enablement) and keep EndpointDrawer studio tab gates green. Prefer existing `--maxWorkers=1 --pool=threads` host pattern. Playwright optional unless already cheap.

### Claude's Discretion
- Exact query/header paste UX (KV rows vs raw text) — prefer simple Ant Design Form lists consistent with MatchingRuleFields density.
- Whether create-mode (no `endpointId`) hides log-seed or shows global recent logs with clear “仅方法/路径” warning.
- Exact ProblemDetail type/title strings for oversized body / invalid sample.
- Whether `scope: "live"` is implemented in the API for future use but unused by drawer UI in Phase 18.

### Deferred Ideas (OUT OF SCOPE)
- OR assert groups + OR-aware attribution strings → Phase 19
- Request snapshot on call logs for one-click full replay → TRY-F01 Future
- Panel live send to mock plane → MATCH-F06 Future
- Drawer try-match against full live multi-endpoint sibling priority → later / logs tooling
- Response body / script/template preview mode → Future
- Near-miss ranking / boolean AST → Future
</user_constraints>

## Project Constraints (from .cursor/rules/)

- All new **features** and **UI behavior** must include automated tests in the same change. [VERIFIED: `.cursor/rules/automated-testing.mdc`]
- **Backend**: JUnit (`*Test.java`), integration (`*IT.java` via failsafe). [VERIFIED: same]
- **Frontend**: Vitest + RTL for components; Playwright for user journeys. [VERIFIED: same]
- Pure visual style/layout verification is **not** required (human UI-SPEC); interactive behavior (submit, validation, API errors, list refresh) **is** required. [VERIFIED: same]
- Do not mark work complete without passing tests; bug fixes need regression tests. [VERIFIED: same]

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| TRY-01 | Paste sample (method, path, query, headers, body) and run evaluate-only try-match against endpoint under edit | Admin `POST /api/endpoints/try-match` + `TryMatchPanel` sample editors; server builds `MatchRequest` → `matchContext` |
| TRY-02 | Prefer unsaved drawer draft; else last-saved endpoint config | `scope: draft` ephemeral single-endpoint table; `scope: endpoint` + `endpointId` fallback; labels **未保存草稿** / **已保存** |
| TRY-03 | Show predicted hit branch (or miss/default) + attribution consistent with call logs | Reuse Java/TS `AttributionPayload`; optional `statusCode` meta only |
| TRY-04 | Seed from recent call-log (at least method+path); warn when body/query/headers unavailable | `GET /api/logs?endpointId=`; partial seed + Chinese Alert + `warnings[]`; no Flyway snapshot |
| TRY-05 | Never mock plane, never write call logs, never execute fault delays/timeouts | Match-only service path; never call `MockDispatchFilter` / `DelayScheduler` / render / `RequestLogWriter` |
</phase_requirements>

## Summary

Phase 18 wires the Phase 17 `TryMatchPanel` shell to a **control-plane** dry-run: `POST /api/endpoints/try-match` builds a production `MatchRequest`, runs the same `RoutingTable.matchContext` → `BranchSelector` → `BodyMatcher` path as mock dispatch, and returns `AttributionBuilder` output — without entering `MockDispatchFilter`, writing `request_log`, rendering bodies, or scheduling faults. [VERIFIED: codebase] [CITED: `.planning/research/ARCHITECTURE.md` Pattern 1]

The critical engineering seam is extracting **`EndpointIndexer`** from private `RouteRegistry.toIndexedEndpoint` so draft configs compile identically to live rebuild. Drawer UX is draft-first (ephemeral single-endpoint table) with saved `endpoint` scope fallback; log seed is honest partial (method + `normalizedPath` only today). [VERIFIED: `RouteRegistry.java`, `RequestLog.java`]

**Primary recommendation:** Implement `TryMatchService` as match+attribution only; extract `EndpointIndexer.index(...)` used by both `RouteRegistry.rebuild` and draft dry-run; wire UI via thin `api/tryMatch.ts` + Form.List sample editors; test with **RestClient RANDOM_PORT** (project pattern) + Vitest RTL — not a second matcher.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Sample paste + run CTA + result render | Browser / Client | — | Form UX lives in Matching Studio drawer |
| Log list seed (method/path) | Browser / Client | API / Backend | UI calls existing `GET /api/logs`; no new snapshot storage |
| Dry-run match evaluation | API / Backend | — | Must share `matchContext` / `BranchSelector` / `BodyMatcher` (Pitfall 1) |
| Draft → `IndexedEndpoint` compile | API / Backend | — | Same indexer as `RouteRegistry.rebuild` |
| Attribution narrative | API / Backend | Browser / Client | Server `AttributionBuilder`; UI displays payload fields only |
| Call-log persistence | — (explicitly unused) | — | TRY-05: dry-run must not write |
| Mock-plane dispatch / faults | — (explicitly unused) | — | Never enter `MockDispatchFilter` |
| Request snapshot schema | Database / Storage | Deferred TRY-F01 | Out of Phase 18 |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK 21 + Spring Boot 4.1 | project baseline | Admin REST + DI | Locked stack; try-match is another `/api` controller [CITED: `CLAUDE.md` / STACK] |
| Spring Web MVC | BOM | `TryMatchController` | Same plane as `/api/endpoints`, `/api/logs` [VERIFIED: codebase] |
| Existing match engine | in-repo | `MatchRequest`, `RoutingTable.matchContext`, `BranchSelector`, `BodyMatcher` | Single source of truth (D-02) [VERIFIED: codebase] |
| `AttributionBuilder` / `AttributionPayload` | in-repo | Result vocabulary | Same as call logs (D-06) [VERIFIED: codebase] |
| React 19 + Ant Design 6 + Vitest | UI package | Panel editors + tests | Zero new npm deps (D-11) [VERIFIED: `package.json`] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Jakarta Validation | BOM | Validate sample method/path/body size | Controller `@Valid` DTOs [VERIFIED: `CreateMockEndpointRequest` pattern] |
| RFC 7807 `ProblemDetail` | Spring | Oversized/invalid sample errors | Via `GlobalExceptionHandler` [VERIFIED: codebase] |
| RestClient + `@SpringBootTest(RANDOM_PORT)` | test | Admin contract + parity IT | **Prefer over MockMvc** — Boot 4 project already documents MockMvc autoconfig relocation [VERIFIED: `MockEndpointApiTest.java`] |
| `listLogs` (`api/logs.ts`) | in-repo | Log seed | Filter `endpointId` when editing [VERIFIED: codebase] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Admin dry-run | Live fetch to mock port | Forbidden (MATCH-F06 / dual-plane side effects) [CITED: PITFALLS Anti-Pattern / CONTEXT] |
| Server `matchContext` | Client JsonPath eval | Dual-matcher drift (Pitfall 1) — **do not** |
| MockMvc | RestClient RANDOM_PORT | CONTEXT allows MockMvc/WebTestClient; codebase standard is RestClient — **use RestClient** [VERIFIED: codebase] |
| Flyway request snapshot | Partial seed + warnings | Locked deferred TRY-F01 (D-09) |

**Installation:**

```bash
# None — D-11 zero new npm/Maven dependencies
```

**Version verification:** No new packages. Existing: Vitest `^4.1.9`, Ant Design `^6.4.5`, React `^19.2.6` in `mock-board-ui/package.json`. [VERIFIED: `package.json`]

## Package Legitimacy Audit

> Phase installs **zero** external packages (D-11).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
┌─ Matching Studio (EndpointDrawer / 试匹配 tab) ─────────────────┐
│  sample editors │ log seed (GET /api/logs) │ 运行试匹配 CTA       │
│  draft = Form → buildConfig(+method/path/priority)              │
└───────────────────────────────┬─────────────────────────────────┘
                                │ POST /api/endpoints/try-match
                                ▼
┌─ TryMatchController / TryMatchService (admin port) ─────────────┐
│  validate sample (method, path, body ≤ max-bytes)               │
│  build MatchRequest (PathNormalizer.normalizeDecode,            │
│    query multi-map, lowercased headers, BodySnapshot)           │
│  scope=draft → EndpointIndexer → ephemeral RoutingTable(1 ep)   │
│  scope=endpoint → filter RouteRegistry.current() to endpointId  │
│  Optional: scope=live → full table (API only; drawer unused)    │
│  table.matchContext(request) → AttributionBuilder.build|static  │
│  return { matched, branchId, defaultBranch, statusCode?,        │
│           attribution, sourceLabel hint, warnings[] }           │
│  ✗ MockDispatchFilter ✗ DelayScheduler ✗ render ✗ RequestLogWriter│
└─────────────────────────────────────────────────────────────────┘

Mock plane (mock.port) remains untouched — parity IT may hit it separately
to assert branchId ≡ dry-run for same fixture.
```

### Recommended Project Structure

```text
src/main/java/com/mockboard/
├── admin/
│   ├── TryMatchController.java          # NEW — POST /api/endpoints/try-match
│   ├── TryMatchService.java             # NEW — match-only orchestration
│   └── dto/
│       ├── TryMatchRequest.java         # NEW
│       └── TryMatchResponse.java        # NEW
├── engine/routing/
│   ├── EndpointIndexer.java             # NEW extract from RouteRegistry
│   ├── RouteRegistry.java               # MODIFY — call EndpointIndexer
│   └── RoutingTable.java                # reuse matchContext (unchanged API)
└── logging/AttributionBuilder.java      # reuse (no OR changes in P18)

mock-board-ui/src/
├── api/tryMatch.ts                      # NEW thin client
├── api/logs.ts                          # reuse AttributionPayload + listLogs
└── components/
    ├── TryMatchPanel.tsx                # MODIFY — real UI
    ├── TryMatchPanel.test.tsx           # MODIFY — TRY behaviors
    └── EndpointDrawer.tsx               # MODIFY — pass draft props to panel
```

### Pattern 1: Admin dry-run over shared `matchContext`

**What:** Service builds `MatchRequest` + scoped `RoutingTable`, calls `matchContext`, maps to `AttributionPayload`. [CITED: ARCHITECTURE Pattern 1] [VERIFIED: `RoutingTable.java` L41–59]

**When to use:** Always for TRY-01..05.

**Example contract (locked path):**

```http
POST /api/endpoints/try-match
Content-Type: application/json

{
  "sample": {
    "method": "POST",
    "path": "/pay/notify",
    "query": { "channel": ["wx"] },
    "headers": { "content-type": "application/json" },
    "body": "{\"status\":\"FAIL\"}"
  },
  "scope": "draft",
  "draft": {
    "method": "POST",
    "path": "/pay/notify",
    "priority": 5,
    "config": { "responses": [ /* MockConfig shape */ ] }
  }
}
```

```json
{
  "matched": true,
  "scopeUsed": "draft",
  "endpointId": null,
  "branchId": "fail",
  "branchListIndex": 1,
  "branchName": "失败",
  "defaultBranch": false,
  "statusCode": 200,
  "attribution": { /* AttributionPayload */ },
  "warnings": []
}
```

[CITED: ARCHITECTURE.md sketch; field names above are planner-ready recommendations — `warnings` locked by D-08]

### Pattern 2: Extract `EndpointIndexer` (draft ≡ rebuild)

**What:** Move `RouteRegistry.toIndexedEndpoint` (+ `compileBodyRegex`) into a package-visible helper that accepts `(UUID id, long version, String method, String path, int priority, MockConfig config)` → `Optional<IndexedEndpoint>`. [VERIFIED: `RouteRegistry.java` L101–163]

**When to use:** `rebuild()` and draft try-match must both call it.

**Draft ID strategy:** Use `endpointId` from edit mode when present; else a stable ephemeral UUID (e.g. random per call or nil UUID) — only used for attribution `endpointVersion`/id fields, not persisted. [ASSUMED: ephemeral UUID choice OK as long as indexer parity holds]

### Pattern 3: Log seed ≠ live send

**What:** Prefill sample from `RequestLogEntry.method` + `normalizedPath`; always show incomplete warning because query/headers/body are **not stored**. [VERIFIED: `RequestLog.java` javadoc D-02–D-04; entity fields]

**When to use:** Edit mode with `endpointId`; create-mode per discretion below.

### Anti-Patterns to Avoid

- **Client-side JsonPath / assert eval:** Pitfall 1 — dual matcher. [CITED: PITFALLS.md]
- **Calling mock port from panel:** MATCH-F06 deferred; dual-plane faults/logs. [CITED: CONTEXT deferred]
- **Reusing `MockDispatchFilter` with a dry-run flag:** Still risks delays/logs/render (Pitfall 6). Call `matchContext` only. [CITED: PITFALLS.md]
- **Claiming full log replay:** Logs lack body/query/headers — always warn (Pitfall 7). [VERIFIED: codebase]
- **Unlabeled draft vs saved:** Pitfall 8 — always show **未保存草稿** / **已保存**. [CITED: PITFALLS.md]
- **Adding Flyway snapshot columns:** D-09 / TRY-F01. [VERIFIED: CONTEXT]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Branch / body matching | JS JsonPath or simplified rules | `RoutingTable.matchContext` | Parity; soft-miss; default branch; header case |
| Attribution copy | React “原因” string builder | `AttributionPayload` fields from server | Same vocabulary as call logs; Phase 19 OR extends one place |
| Path normalization | Ad-hoc trim | `PathNormalizer.normalizeDecode` on sample path | Dispatch uses decode path [VERIFIED: `MockDispatchFilter` L107] |
| Body size cap | New constant | `mock.matching.request-body-max-bytes` (default 1MiB) | Same limit as mock plane [VERIFIED: `application.yml`, `RequestBodyReader`] |
| Index compile | Copy-paste of rebuild logic | Shared `EndpointIndexer` | Drift is the #1 failure mode (D-03) |
| Admin HTTP test harness | New MockMvc module chase | RestClient + RANDOM_PORT | Established Boot 4 pattern in-repo |

**Key insight:** Dry-run trust equals production matcher identity — extract indexer + reuse `matchContext`, never approximate.

## Runtime State Inventory

> Triggered: extract/refactor `EndpointIndexer` from `RouteRegistry`.

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| Stored data | No DB keys/names tied to “RouteRegistry.toIndexedEndpoint”; `request_log` has no snapshot columns | Code edit only — **no** Flyway for try-match (D-09) |
| Live service config | In-memory `AtomicReference<RoutingTable>` rebuilt on save | After extract, `rebuild()` must still produce identical tables; no external UI config |
| OS-registered state | None — verified by scope (app-local JVM index) | none |
| Secrets/env vars | `MOCK_REQUEST_BODY_MAX_BYTES` / `mock.matching.request-body-max-bytes` | Reuse for sample cap; do not rename |
| Build artifacts | None specific to indexer name | none |

**Nothing found requiring data migration.** Extract is compile-time refactor + parity tests.

## Common Pitfalls

### Pitfall 1: Dual matcher (fork live path)
**What goes wrong:** UI or alternate service evaluates asserts differently than mock plane.  
**Why:** Draft Form feels heavy to send server-side.  
**How to avoid:** Server-only eval; golden IT branchId parity.  
**Warning signs:** New npm JsonPath dep; tests only assert UI text.  
[CITED: PITFALLS.md Pitfall 1]

### Pitfall 2: Side effects on dry-run
**What goes wrong:** Delays fire, scripts run, call logs grow while editing.  
**How to avoid:** Match + attribution only; assert log count unchanged in IT.  
[CITED: PITFALLS.md Pitfall 6] [VERIFIED: `MockDispatchFilter` owns delay/render/log]

### Pitfall 3: Incomplete log seed presented as full replay
**What goes wrong:** Seed method/path only → wrong branch; user trusts “replay”.  
**How to avoid:** Chinese Alert + `warnings[]` (e.g. `log_seed_missing_query`, `log_seed_missing_headers`, `log_seed_missing_body`); keep run enabled so user can paste.  
[CITED: PITFALLS.md Pitfall 7] [VERIFIED: no query/header/body on `RequestLog`]

### Pitfall 4: Draft vs saved false confidence
**What goes wrong:** Preview uses saved registry while Form shows dirty asserts.  
**How to avoid:** Drawer always sends `scope: draft` when Form can map config (create + edit); label **未保存草稿**. Saved-only when explicitly no draft payload.  
[CITED: PITFALLS.md Pitfall 8] [VERIFIED: CONTEXT D-04/D-05]

### Pitfall 5: Sample → `MatchRequest` shape drift
**What goes wrong:** Header case, multi-value query, path decode, or Content-Type missing → body soft-miss.  
**How to avoid:** Mirror `MockDispatchFilter` helpers: lowercase header keys; `Map<String,List<String>>` query; `PathNormalizer.normalizeDecode`; `BodySnapshot` with content-type from sample headers. [VERIFIED: `MockDispatchFilter` L522–545]

### Pitfall 6: Ephemeral table path miss confused with branch miss
**What goes wrong:** Sample path ≠ draft endpoint path → `matchContext` empty even when branch rules would match.  
**How to avoid:** UI default sample path from Form identity strip; result copy distinguishes **无接口匹配** (`AttributionBuilder.buildStatic(NO_MATCH)`) vs default-branch explanation. [VERIFIED: `AttributionBuilder.buildStatic`]

### Pitfall 7: Empty / disabled-only draft responses
**What goes wrong:** Indexer returns empty (same as rebuild skip) → opaque miss.  
**How to avoid:** Return ProblemDetail or explicit warning when draft has no enabled branches / fails path validate. [VERIFIED: `RouteRegistry` skips empty/disabled responses]

## Code Examples

### MatchRequest construction (parity with dispatch)

```java
// Source: MockDispatchFilter.java (verified pattern) — adapt for JSON sample
String path = PathNormalizer.normalizeDecode(sample.path());
BodySnapshot body = toBodySnapshot(sample.body(), sample.headers()); // UTF-8 bytes + content-type
MatchRequest matchRequest = new MatchRequest(
    sample.method(),
    path,
    sample.query() != null ? sample.query() : Map.of(),
    lowercaseHeaders(sample.headers()),
    body);
Optional<MatchContext> hit = table.matchContext(matchRequest);
AttributionPayload attribution = hit.isPresent()
    ? AttributionBuilder.build(hit.get(), matchRequest)
    : AttributionBuilder.buildStatic(LogOutcome.NO_MATCH, sample.method(), path);
```

[VERIFIED: codebase]

### EndpointIndexer extract target (from live rebuild)

```java
// Source: RouteRegistry.toIndexedEndpoint — move to EndpointIndexer
// Inputs: id, version, method, path, priority, MockConfig
// Steps: normalize path → classify/validate/compile → compile branches
//        (QueryMatcher/HeaderMatcher Compiled*Rule.from, body regex)
// Skip: empty responses[] or no enabled branch → Optional.empty()
```

[VERIFIED: `RouteRegistry.java` L101–163]

### Frontend draft payload (existing mappers)

```typescript
// Source: EndpointDrawer.tsx — reuse buildConfig / buildBranchPayload
const values = form.getFieldsValue(true) // include responses
const draft = {
  method: values.method,
  path: values.path,
  priority: resolvePriority(values),
  config: buildConfig({ ...values, responses: currentResponses() }),
}
```

[VERIFIED: `EndpointDrawer.tsx` `buildConfig` L350–355] — planner should **export or share** mappers rather than reimplement.

### Log seed incomplete warning (recommended Chinese copy)

```text
调用日志仅保存方法与路径，未包含 Query / Header / Body。
完整分支规则请手动粘贴后运行试匹配。
```

[ASSUMED: exact Alert wording — align with D-08 intent]

### Vitest host pattern

```bash
cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx
# vitest.config.ts already: pool threads, maxWorkers 1
```

[VERIFIED: `vitest.config.ts`]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Phase 17 Empty + disabled CTA | Real paste / seed / run / result | Phase 18 | Fulfills TRY-01..05 |
| WireMock Cloud Test Requester (live send) | Evaluate-only admin dry-run | v2.2 research | Safer on shared servers [CITED: SUMMARY.md] |
| Optional Flyway request snapshot | Partial seed + warnings | Locked discuss | TRY-F01 deferred |

**Deprecated/outdated:**
- Panel “真发” to mock plane for try-match — out of scope MATCH-F06
- Client-side matcher approximations — rejected by Pitfall 1

## Discretion Recommendations

| Area | Recommendation | Confidence |
|------|----------------|------------|
| Query/header paste UX | Ant Design `Form.List` name/value rows (MatchingRuleFields density); body = `Input.TextArea` (Monaco optional, not required) | HIGH |
| Create-mode log seed | **Hide** log-seed control when no `endpointId` (paste-only). Avoid global recent logs in P18 — reduces wrong-endpoint confusion | HIGH |
| ProblemDetail strings | Title `"Bad Request"` (existing handler); detail Chinese e.g. `试匹配请求体超过大小限制（最大 {n} 字节）` / `试匹配样本缺少 method 或 path`; throw `IllegalArgumentException` into `GlobalExceptionHandler` | HIGH |
| `scope: "live"` | **Implement** in service/DTO for future logs tooling + optional IT, but **drawer never sends it** (D-05) | MEDIUM-HIGH |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Ephemeral draft `endpointId` may be random UUID when create-mode | Pattern 2 | Low — only response echo; matching ignores siblings |
| A2 | Exact Chinese Alert string for incomplete log seed | Code Examples | Low — copy tweak only |
| A3 | Response may include `branchName` / `branchListIndex` looked up from draft/config | Pattern 1 | Low — UI can map id→name from Form if API omits |
| A4 | `scope: live` worth implementing unused by drawer | Discretion | Low — can stub enum and reject until needed |

**If wrong:** Prefer shipping without `live` rather than delaying draft/endpoint.

## Open Questions

1. **Should try-match response include `outcome` enum (`matched` / `default` / `no_match`) separately from `attribution.defaultBranch`?**
   - What we know: Call logs use `LogOutcome`; attribution already carries default-branch explanation.
   - What's unclear: Minimal DTO vs log-aligned enum.
   - Recommendation: Include `matched: boolean` + `defaultBranch` + attribution; optional `outcome` string for UI switch — keep lean.

2. **Draft validation depth (full `BranchConfigValidator` vs indexer-only)?**
   - What we know: Invalid path regex throws on index; save-time validator is stricter.
   - Recommendation: Reuse path/index failures as 400; do not block dry-run on unrelated save validators unless already cheap.

3. **JDK on researcher host is 8; project requires 21.**
   - What we know: `JAVA_HOME` → Zulu 8; Maven reports Java 1.8. [VERIFIED: environment probe]
   - Recommendation: Planner/executor must run tests with JDK 21 toolchain (user machine / CI). Document in Environment Availability.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Node.js | Vitest / UI | ✓ | v24.5.0 | — |
| Maven 3.9 | Backend tests | ✓ | 3.9.3 | — |
| JDK 21 | Compile/test Spring Boot 4 | ✗ on PATH | JAVA_HOME → JDK 8 | Switch `JAVA_HOME` to JDK 21 before `mvn test` / failsafe |
| External search MCP | research-plan | ✗ | providers disabled in config | Codebase-first research (this doc) |
| Codegraph index | symbol explore | ✗ | no `.codegraph/` | Grep/Read |
| New npm/Maven pkgs | — | N/A | — | Forbidden by D-11 |

**Missing dependencies with no fallback:**
- JDK 21 not active in this shell — **blocking for executing** backend tests until JAVA_HOME fixed (does not block planning).

**Missing dependencies with fallback:**
- Codegraph / web research providers — used codebase + planning research docs instead.

Step 2.6 note: Phase is code/config only regarding runtime services (H2 already used by ITs).

## Validation Architecture

> `workflow.nyquist_validation` is **true** in `.planning/config.json`. [VERIFIED: config]

### Test Framework

| Property | Value |
|----------|-------|
| Framework (BE) | JUnit Jupiter via `spring-boot-starter-test`; failsafe `*IT.java` |
| Framework (FE) | Vitest 4 + Testing Library + jsdom |
| Config file | `mock-board-ui/vitest.config.ts` (`pool: threads`, `maxWorkers: 1`) |
| Quick run (FE) | `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` |
| Quick run (BE unit) | `mvn -Dtest=EndpointIndexerTest,TryMatchServiceTest test` (names TBD) |
| Full suite | `mvn verify` + `cd mock-board-ui && npm test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TRY-01 | Paste sample → dry-run returns branch/attribution | IT + Vitest | RestClient POST try-match; RTL paste/run | ❌ Wave 0 |
| TRY-02 | Draft preferred; saved fallback labeled | IT + Vitest | Draft vs endpoint scope assertions | ❌ Wave 0 |
| TRY-03 | Attribution fields render / match payload shape | Unit + Vitest | `AttributionBuilder` reuse; panel render | ⚠️ payload exists; panel result ❌ |
| TRY-04 | Log seed method/path + incomplete warning | Vitest | Seed + Alert assert; no schema change | ❌ Wave 0 |
| TRY-05 | No log write; no delay; branchId ≡ mock hit | failsafe IT | Count logs before/after; parity vs mock.port | ❌ Wave 0 |
| D-03 | Indexer rebuild parity | Unit | Same config → same `IndexedEndpoint` fields | ❌ Wave 0 |
| STUDIO regress | Tabs / MatchingRuleFields / testid | Vitest | Existing EndpointDrawer STUDIO suite | ✅ |

### Sampling Rate

- **Per task commit:** FE targeted Vitest file(s); BE targeted `*Test`
- **Per wave merge:** `mvn test` + `npm test`
- **Phase gate:** `mvn verify` + full UI suite green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] `EndpointIndexer` (+ `EndpointIndexerTest`) — extract before/with API
- [ ] `TryMatchController` / `TryMatchService` / DTOs + `TryMatch*ApiTest` or `TryMatchIT`
- [ ] Parity IT: dry-run `branchId` ≡ mock-plane hit; assert `RequestLog` count unchanged
- [ ] `mock-board-ui/src/api/tryMatch.ts`
- [ ] Expand `TryMatchPanel.test.tsx` (replace “即将提供” / disabled-only assertions)
- [ ] `EndpointDrawer` props wiring tests (draft getter / optional endpointId) — keep STUDIO gates green

*(Existing shell test must be updated, not deleted — locked title + `try-match-panel` remain.)*

## Security Domain

> `security_enforcement` enabled; ASVS level 1. [VERIFIED: `.planning/config.json`]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | v1 team LAN; no new auth in phase |
| V3 Session Management | no | — |
| V4 Access Control | partial | Admin API already on server.port; no new privilege model — same as other `/api/*` |
| V5 Input Validation | yes | Jakarta Validation on sample; body size cap; path/method patterns |
| V6 Cryptography | no | — |

### Known Threat Patterns for try-match

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Oversized body → DoS / JsonPath cost | Denial of Service | Cap at `request-body-max-bytes`; 400 ProblemDetail [VERIFIED: limit exists] |
| Draft config injection / unsafe script execution | Elevation / Tampering | Dry-run **must not** execute script/template (D-02) |
| Log seed leaking secrets | Information Disclosure | Logs already omit bodies/headers (D-02–D-04); do not add snapshot (D-09) |
| Client matcher bypass | Spoofing trust | Server-only matchContext |
| ProblemDetail stack leak | Information Disclosure | Existing `include-stacktrace=never` + handler [VERIFIED: GlobalExceptionHandler javadoc] |

## Sources

### Primary (HIGH confidence)

- `.planning/phases/18-try-match-dry-run/18-CONTEXT.md` — D-01..D-12 locks
- `.planning/REQUIREMENTS.md` — TRY-01..05, TRY-F01
- `.planning/research/ARCHITECTURE.md` — Pattern 1/4, API sketch, EndpointIndexer
- `.planning/research/PITFALLS.md` — Pitfalls 1, 6, 7, 8
- `.planning/research/SUMMARY.md` — W2 deliverables
- Codebase: `RouteRegistry`, `RoutingTable`, `MatchRequest`, `AttributionBuilder`, `MockDispatchFilter`, `RequestLog`, `RequestBodyReader`, `TryMatchPanel`, `EndpointDrawer`, `api/logs.ts`, `MockEndpointApiTest`, `GlobalExceptionHandler`, `vitest.config.ts`, `application.yml`

### Secondary (MEDIUM confidence)

- Phase 17 `17-CONTEXT.md` / `17-03-SUMMARY.md` — mount contract (title, testid, no API in 17)

### Tertiary (LOW confidence)

- research-plan suggested websearch/context7 for ProblemDetail — **not fetched** (providers mostly disabled; in-repo handler already authoritative for this phase)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new deps; reuse verified seams
- Architecture: HIGH — CONTEXT + ARCHITECTURE + code agree
- Pitfalls: HIGH — W2 pitfalls mapped to concrete code risks
- Environment: MEDIUM — JDK 21 missing on researcher PATH

**Research date:** 2026-07-31
**Valid until:** 2026-08-30 (stable engine; revisit if `RequestLog` schema or indexer ownership changes)
