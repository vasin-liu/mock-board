# Stack Research

**Domain:** mock-board v2.2 — Matching Studio (EndpointDrawer IA, try-match/dry-run, OR assert groups)  
**Researched:** 2026-07-30  
**Confidence:** HIGH  
**Milestone scope:** Subsequent milestone on shipped stack — **not** greenfield. Locked: Drawer near-full IA + try-match (paste **or** replay last call-log; **no** live send from panel) + OR assert groups (MATCH-F03). Out: multipart, OAS→JSON_ASSERT, panel live send.

> **Verdict:** v2.2 needs **zero new Maven or npm dependencies**. Drawer IA and try-match UI stay on **Ant Design 6** + existing `fetch` admin clients. Dry-run is a **first-party admin POST** that reuses `MatchRequest` → `RoutingTable.matchContext` → `AttributionBuilder` (no WireMock, no client JsonPath). OR assert groups are an **additive `MockConfig.BodyRule` shape** evaluated in `BodyMatcher` with existing Jayway JsonPath 3.0.0 + Jackson 3. Do **not** add TanStack Query, RHF/Zod, or a layout library.

## Baseline (validated — do not re-select)

| Layer | Locked stack | In-repo evidence |
|-------|--------------|------------------|
| Runtime | JDK 21, Spring Boot 4.1.0 MVC + virtual threads | `pom.xml` parent |
| Engine | Custom `RoutingTable` / `BranchSelector` / `BodyMatcher` | `engine/matching`, `engine/routing` |
| JSON / path | Jackson 3 + Jayway JsonPath **3.0.0** | `BodyMatcher`, `pom.xml` |
| Body asserts | `JSON_ASSERT` + `BodyAssert` rows, **AND** fold | `MockConfig.BodyAssert`, `BodyMatcher.jsonAssert` |
| Admin UI | React 19, Ant Design **6.4.x**, Vite 8, Monaco (response body only) | `mock-board-ui/package.json` |
| Data fetch | Plain `fetch` in `api/*.ts` (**no** `@tanstack/react-query`) | `api/logs.ts`, `api/endpoints.ts` |
| Call logs | Method/path/attribution; **bodies/headers not stored** | `RequestLog` javadoc D-02–D-04 |
| Tests | JUnit / failsafe IT, Vitest + RTL, Playwright | existing suites |
| IMEX | `schemaVersion` 1 additive | v2.1 COMPAT |

## Recommended Stack

### Core Technologies (v2.2 — keep as-is; extend application code)

| Technology | Version | Purpose in v2.2 | Why Recommended |
|------------|---------|-----------------|-----------------|
| Spring Web MVC admin controllers | Boot 4.1 BOM | New try-match / dry-run admin endpoint (POST JSON sample → match result) | Same plane as `/api/logs`, `/api/endpoints`; returns attribution without hitting mock port. (HIGH) |
| `MatchRequest` + `RoutingTable.matchContext` | in-app | Evaluate sample against live registry **or** draft endpoint config | Already the production matcher entry; dry-run must share semantics with dispatch. (HIGH) |
| `AttributionBuilder` / `AttributionPayload` | in-app | Try-match result panel (“命中分支 + 归因”) | Same payload shape as call-log attribution UI — reuse wire types + CallLogs presentation patterns. (HIGH) |
| Jayway JsonPath 3.0.0 + Jackson 3 | pinned / BOM | OR groups still evaluate each assert via existing `evalOne` | No second assert engine. OR is a fold over AND-groups. (HIGH) |
| Ant Design Drawer / Tabs / Collapse / Segmented / Form.List / Alert | **6.4.x** | Matching Studio IA: Matching \| Responses \| Faults + embedded try-match panel; nested assert-group editors | Already used in `EndpointDrawer`, `MatchingRuleFields`, `MatchingRulesHelp`. (HIGH) |
| React 19 + Vite 8 + Vitest + Playwright | locked | Component tests for IA/try-match/OR UI; Playwright for paste→hit journey | Automated-testing rule; no new runners. (HIGH) |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| *(none new)* | — | — | Prefer first-party modules under `admin/` + `mock-board-ui/src/`. |
| Existing `api/logs.ts` `listLogs({ endpointId, size: 1 })` | N/A | Seed try-match **method + path** from latest log | Call logs lack body/query/headers — see stack constraint below. (HIGH) |
| Existing `@monaco-editor/react` | 4.x (already) | Optional JSON body paste editor | Only if TextArea UX is insufficient; **not required** for try-match. Prefer `Input.TextArea` first. (MEDIUM) |
| Existing ProblemDetail validation | Boot | Validate dry-run request + OR-group save rules | Extend `BranchConfigValidator`; no new validation framework. (HIGH) |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `BodyMatcherTest` + dispatch IT | OR-group matrix (group OR, within AND, empty groups soft-miss) | Authoritative semantics; update `matchingHelp.ts` from same matrix. |
| MockMvc / admin API tests | Dry-run contract: paste body → branchId + attribution | Mirror `RequestLogController` test style. |
| Vitest + RTL | Drawer Tabs IA, try-match panel actions, assert-group Form.List | Extend `EndpointDrawer.test.tsx` / `MatchingRuleFields.test.tsx`. |
| Playwright | End-to-end: configure OR asserts → paste sample → assert hit branch | Required for interactive journey; no live mock-plane send from panel. |
| No new Flyway **required** for OR groups | Additive JSON on `MockConfig` | Same as `asserts[]`. Only add Flyway if product chooses **persisted request samples** for log replay (optional; see patterns). |

## Installation

```bash
# ---- Backend: NO new Maven dependencies ----
# Reuse: spring-boot-starter-web, json-path:3.0.0, Jackson 3, validation
# Add first-party: TryMatchController/Service (+ DTOs), BodyMatcher OR fold, BodyRule assertGroups

# ---- Frontend: NO new npm packages ----
# Reuse: antd Drawer/Tabs/Collapse/Segmented/Form.List/Alert/Input
# Reuse: fetch helpers in mock-board-ui/src/api/ (do NOT add @tanstack/react-query for this milestone)
# Add first-party: try-match API client + Matching Studio panel components

# Verify baseline only:
cd mock-board-ui && npm ls antd @monaco-editor/react
./mvnw -q dependency:tree -Dincludes=com.jayway.jsonpath:json-path
```

## Integration Points (where stack meets code)

| Capability | Integration | Stack usage |
|------------|-------------|-------------|
| Drawer Matching Studio IA | Refactor `EndpointDrawer` layout | Ant Design Tabs/sections for Matching / Responses / Faults; keep Ant `Form` (no RHF). Widen Drawer only if IA needs it — still antd `Drawer`. |
| Try-match paste | Admin POST dry-run + panel | Build `MatchRequest` from method/path/query/headers/`BodySnapshot`; call matcher; return `AttributionPayload` + branch identity. **Do not** `fetch` the mock port from the browser panel. |
| Try-match “replay last log” | `GET /api/logs?endpointId=&size=1` | Seed **method + normalizedPath** (and show prior attribution as reference). User still pastes body/headers/query for full fidelity — logs intentionally omit them (`RequestLog` D-02–D-04). |
| Dry-run vs unsaved edits | Prefer draft config in POST body | Match against **submitted draft** `MockConfig`/branches (index in-memory for one call) so unsaved rules can be tried without save/rebuild. Optionally also “against saved registry” mode — same matcher APIs. |
| OR assert groups (MATCH-F03) | `MockConfig.BodyRule` additive field e.g. `assertGroups: List<List<BodyAssert>>` (or named group records) | Within group: existing AND `evalOne` loop. Across groups: OR. Flat `asserts[]` remains single AND group for IMEX schemaVersion 1 compat. |
| Attribution for OR | Extend `AttributionBuilder.summarizeBodyRule` | Surface which group/asserts contributed; keep string summary length discipline. |
| IMEX | Additive under schemaVersion 1 | Unknown field fail-loud already established; document `assertGroups` as additive. |

### Critical stack constraint: call-log replay

Persisted logs store **no** request body, query map, or headers. “回放最近一条调用日志” is therefore **not** a full HTTP replay from `/api/logs` alone.

| Approach | New deps? | Recommendation |
|----------|-----------|----------------|
| A. Log seeds method/path; paste supplies body/headers/query | None | **Default for v2.2** — honest UX (Alert: 日志不含请求体). |
| B. Optional session-only last paste in React state | None | Nice DX; no server change. |
| C. Persist truncated request snapshot for try-match | None (Flyway + entity fields) | Only if product insists on one-click full replay; privacy/size tradeoffs; **not** required to ship MATCH-F01. |

Do **not** implement panel “真发” to mock plane (explicit out of scope).

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| First-party dry-run admin API | Browser `fetch` to mock port / live send | Never in v2.2 — locked out; also breaks dual-port admin/mock isolation for “unsaved draft” tries. |
| Draft-in-POST matching | Save-then-match against `RouteRegistry` only | Acceptable as secondary mode; insufficient alone for Studio edit loop. |
| Nested `assertGroups` on `BodyRule` | Boolean expression DSL / JSON Logic / SpEL | Overkill for MATCH-F03 (“OR across groups”); harder IMEX + UI. Defer richer trees. |
| Ant Design Form.List of groups | React Hook Form + Zod | Drawer already Ant Form end-to-end; dual stacks cost more than benefit. |
| Plain `fetch` API modules | Add `@tanstack/react-query` | Try-match is a POST mutation; listLogs already used without RQ. Add RQ only if later caching/invalidation becomes a product-wide need — **not** for Matching Studio. |
| TextArea for paste body | Monaco JSON editor | Use Monaco only if multi-KB JSON editing UX demands it; already on the bundle for responses. |
| Extend RequestLog with full request capture | External request-bin / HAR uploader lib | Prefer first-party optional snapshot if needed; no npm HAR parser. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| New npm UI kits / split-pane libs (`react-resizable-panels`, etc.) | Ant Design Flex/Tabs/Collapse cover Studio IA | `antd` primitives already in drawer |
| `@tanstack/react-query` / axios **for this milestone** | Not in `package.json`; existing `fetch` clients work | Extend `api/*.ts` |
| Client JsonPath (`jsonpath-plus`) for dry-run | Engine is source of truth; drift risk | Server dry-run API |
| WireMock near-misses API / embedding WireMock | Project forbids embedding; near-misses are a different product model | Own `AttributionBuilder` + soft-miss semantics |
| AJV / JSON Schema for OR groups | MATCH-F03 is assert OR groups, not schema validation | `BodyMatcher` fold |
| Multipart parsers / OAS→assert codegen | Explicitly out of v2.2 | Future MATCH-F04 / F05 |
| GraalJS for match logic | Matching stays deterministic Java | `BodyMatcher` |
| Bumping IMEX `schemaVersion` solely for `assertGroups` | Additive field under v1 is enough if unknown-type fail-loud stays | Document additive contract |

## Stack Patterns by Variant

**If try-match must explain “why miss” (no branch):**
- Return structured miss + optional per-branch rule failures (first-party DTO), still using existing matchers.
- Because: WireMock-style near-misses are inspiration only; do not pull WireMock.

**If product later requires one-click full log replay:**
- Add truncated request snapshot columns (method already present; add query/headers/body with size caps) via Flyway — still **no** third-party libs.
- Because: storage change, not stack change.

**If OR UI needs clearer grouping than nested Form.List:**
- Use Ant Design `Card`/`Collapse` per group + “添加 OR 组” Button — still antd.
- Because: Card-as-interaction-container is acceptable; no new design system.

**If dry-run against multi-endpoint registry (not just current drawer endpoint):**
- Reuse full `RoutingTable` snapshot from `RouteRegistry`.
- Because: same production path; useful later, optional for Studio’s per-endpoint focus.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `json-path:3.0.0` | Jackson 3, Boot 4.1, JDK 21 | Unchanged from v2.1; OR groups call same `evalOne`. (HIGH) |
| `antd` 6.4.x | React 19 | Tabs/Collapse/Form.List stable for Studio IA. (HIGH) |
| `@monaco-editor/react` 4.x | React 19 | Optional paste editor only. (HIGH) |
| IMEX schemaVersion 1 | Additive `assertGroups` | Keep fail-loud for unknown body types; document new field. (HIGH) |
| Existing `/api/logs` | Try-match seed | Incomplete for body replay by design — UX must not assume full HAR. (HIGH) |

## Sources

- In-repo `EndpointDrawer.tsx`, `MatchingRuleFields.tsx`, `api/logs.ts`, `RequestLog.java`, `BodyMatcher.java`, `RoutingTable.java`, `AttributionBuilder.java`, `MockConfig.BodyAssert` — codebase (HIGH)
- In-repo `mock-board-ui/package.json` — no TanStack Query / axios (HIGH)
- `.planning/PROJECT.md` — v2.2 Matching Studio scope & non-goals (HIGH)
- Mockoon dynamic rules — rules combined as `[rule OR|AND rule]` across responses; inspiration for **OR across groups**, not a dependency (MEDIUM — web)
- WireMock request matching / near-misses — dry-run inspiration only; do not embed (MEDIUM — web)
- Prior `.planning/research/STACK.md` (v2.1) — zero-new-deps precedent for matching work (HIGH)

---
*Stack research for: mock-board v2.2 Matching Studio (Drawer IA + try-match + OR assert groups)*  
*Researched: 2026-07-30*  
*Confidence: HIGH — no new dependencies; reuse Ant Design + MatchRequest/RoutingTable/AttributionBuilder + JsonPath; flag call-log body gap*
