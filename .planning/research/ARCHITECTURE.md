# Architecture Research

**Domain:** mock-board v2.2 — Matching Studio (EndpointDrawer IA + try-match + OR assert groups)
**Researched:** 2026-07-30
**Confidence:** HIGH (grounded in shipped v2.1 code paths + PROJECT.md v2.2 locks)

> Milestone-scoped research. Full-system dual-plane architecture remains as shipped; this document answers: how **try-match** and **OR assert groups** integrate with `RoutingTable` / `BodyMatcher` / admin API / `EndpointDrawer` / call logs — new vs modified components — and a phase build order starting at **Phase 17**.

## Standard Architecture

### System Overview (v2.2 delta)

```
┌───────────────────────── Admin SPA (Matching Studio) ─────────────────────────┐
│  EndpointDrawer (IA: Matching | Responses | Faults | Try-match)               │
│    MatchingRuleFields  →  assert rows  →  later: assert OR groups             │
│    TryMatchPanel       →  paste sample  |  seed from last call log            │
└───────────┬───────────────────────────────┬───────────────────────────────────┘
            │ PUT/POST /api/endpoints       │ POST /api/.../try-match (NEW)
            │ (persist + rebuild)           │ (no mock-plane hit, no log write)
            ▼                               ▼
┌──────────────── CONTROL PLANE ────────────────────────────────────────────────┐
│  BranchConfigValidator (+ OR group limits)                                    │
│  TryMatchService (NEW) → MatchRequest from paste/log seed                     │
│       ├─ live: RouteRegistry.current().matchContext(...)                      │
│       └─ draft: ephemeral IndexedEndpoint from drawer config (unsaved OK)     │
│  AttributionBuilder (reuse + OR-aware body summary)                           │
│  RequestLogService (+ optional replay snapshot GET)                           │
└───────────┬───────────────────────────────────────────────────────────────────┘
            │ RouteRegistry.rebuild → immutable RoutingTable
            ▼
┌──────────────── MOCK PLANE (unchanged entry) ─────────────────────────────────┐
│  MockDispatchFilter → MatchRequest → RoutingTable.matchContext                │
│  BranchSelector: Query ∧ Header ∧ BodyMatcher                                 │
│  BodyMatcher.JSON_ASSERT: AND within group; OR across groups (NEW)            │
│  AttributionBuilder → RequestLogWriter (still no live try-match events)       │
└───────────────────────────────────────────────────────────────────────────────┘
```

**Locked product constraints (PROJECT.md):**
- Delivery order: Drawer IA → try-match → OR engine/UI
- Try-match = paste / log replay only — **no** panel “真发” to mock plane
- OR groups only (MATCH-F03); no nested boolean trees; multipart stays Future

### Critical seam: call logs lack replay payload today

`RequestLog` / `CallLogEvent` store **method + normalizedPath + sizes + attribution**, explicitly **not** request body, query, or headers (Phase 7 D-02–D-04). Attribution alone cannot rebuild a `MatchRequest` for body/query/header rules.

**Recommendation (opinionated):** treat log “replay” as two layers:

1. **Minimum (Phase 18a):** seed method + path from `GET /api/logs`; UI warns that query/header/body must be pasted — still valuable for path/method scoring.
2. **Complete (Phase 18 preferred):** add additive **request snapshot** columns (or JSON blob) on `request_log` — truncated body text + query map + selected headers — sized like existing body truncation. Revise logging privacy assumption for team LAN; keep Authorization/Cookie redaction if expanded.

Without (2), “回放最近一条调用日志” cannot honestly exercise `JSON_ASSERT` / Query / Header.

### Component Responsibilities

| Component | Responsibility | v2.2 change |
|-----------|----------------|-------------|
| `EndpointDrawer` | Endpoint create/edit IA | **Modify** — Matching Studio layout (sections/tabs); host Try-match panel shell in Phase 17 |
| `MatchingRuleFields` | Query/Header/Body editors | **Modify** later (Phase 19) — OR group UI; Phase 17 only layout/hosting tweaks |
| `TryMatchPanel` | Paste / log-seed UI + result display | **New** (UI) |
| `tryMatch.ts` / admin API client | Call dry-run endpoint | **New** (UI) |
| `TryMatchController` + DTOs | Admin dry-run HTTP contract | **New** |
| `TryMatchService` | Build `MatchRequest`; run match; return attribution | **New** |
| `EndpointIndexer` (extract from `RouteRegistry`) | Config → `IndexedEndpoint` | **New or extract** — shared by rebuild + draft try-match |
| `RoutingTable` / `BranchSelector` | Two-stage match | **Unchanged** call sites; consume richer body rules |
| `BodyMatcher` | Body dimension | **Modify** (Phase 19) — OR-of-AND groups |
| `MockConfig.BodyRule` | Persist body condition | **Modify** — additive `assertGroups` (or equivalent) |
| `BranchConfigValidator` | Save-time invariants | **Modify** — group limits / non-empty groups |
| `AttributionBuilder` | Call-log + try-match summaries | **Modify** — OR-aware `summarizeBodyRule` |
| `RequestLog` / writer / API | Call history | **Modify** if full replay — snapshot fields + DTO |
| `MockDispatchFilter` | Live mock dispatch | **Unchanged** — try-match never enters here |
| IMEX / OpenAPI | Package + OAS | **Passthrough** Phase 17–18; Phase 19 additive fields, no `schemaVersion` bump if fail-loud unknown keys already handled; OAS still no JSON_ASSERT drafts |

## Recommended Project Structure

```
src/main/java/com/mockboard/
├── admin/
│   ├── TryMatchController.java          # NEW — POST try-match
│   ├── TryMatchService.java             # NEW
│   ├── dto/TryMatchRequest.java         # NEW — method/path/query/headers/body + optional draft
│   ├── dto/TryMatchResponse.java        # NEW — hit/miss + AttributionPayload + branch meta
│   ├── BranchConfigValidator.java       # MOD — OR groups
│   ├── RequestLogController.java        # MOD — optional GET by id / replay DTO
│   └── RequestLogService.java           # MOD — map snapshot fields
├── domain/
│   ├── MockConfig.java                  # MOD — BodyRule.assertGroups
│   └── RequestLog.java                  # MOD — optional request snapshot
├── engine/
│   ├── matching/BodyMatcher.java        # MOD — OR across groups
│   ├── matching/MatchRequest.java       # reuse as-is
│   ├── routing/RouteRegistry.java       # EXTRACT indexer helper
│   └── routing/RoutingTable.java        # reuse matchContext
└── logging/AttributionBuilder.java      # MOD — OR summary

mock-board-ui/src/
├── components/
│   ├── EndpointDrawer.tsx               # MOD — Matching Studio IA
│   ├── TryMatchPanel.tsx                # NEW
│   └── MatchingRuleFields.tsx           # MOD Phase 19 — groups
├── api/
│   ├── endpoints.ts                     # MOD — assertGroups types
│   ├── tryMatch.ts                      # NEW
│   └── logs.ts                          # MOD — replay fields
└── matching/
    ├── matchingHelp.ts                  # MOD Phase 19 — OR semantics
    └── matchSummaries.ts                # MOD — group summaries
```

### Structure Rationale

- **Admin try-match, not mock-plane:** keeps dual-port isolation; no side effects on `request_log`; no fault/delay/script execution required for “which branch hits?”
- **Extract indexer:** draft try-match must compile the same path/query/header/body rules as `RouteRegistry.rebuild` without persisting — duplication here will drift.
- **Reuse `AttributionBuilder`:** one narrative for live logs and dry-run results; OR groups update one summarizer.

## Architectural Patterns

### Pattern 1: Admin dry-run over shared `matchContext`

**What:** `POST` admin API builds `MatchRequest` + optional draft `MockConfig`, runs `RoutingTable.matchContext` (live table) or ephemeral single-endpoint table, returns structured result + `AttributionPayload`. Does **not** render template/script, schedule faults, or enqueue logs.

**When to use:** Matching Studio try-match (MATCH-F01); any future “evaluate this request” tooling.

**Trade-offs:**
- Pros: identical stage-1/stage-2 semantics as production; safe on shared servers; works with unsaved drafts.
- Cons: response body preview is out of scope unless a later “preview render” mode is added; draft path needs indexer extraction.

**Example contract (sketch):**

```http
POST /api/endpoints/try-match
{
  "sample": {
    "method": "POST",
    "path": "/pay/notify",
    "query": { "channel": ["wx"] },
    "headers": { "content-type": "application/json" },
    "body": "{\"status\":\"FAIL\"}"
  },
  "scope": "draft",
  "draft": { "method": "POST", "path": "/pay/notify", "priority": 5, "config": { "responses": [ ... ] } }
}
```

```json
{
  "matched": true,
  "endpointId": "...",
  "branchId": "fail",
  "defaultBranch": false,
  "attribution": { "...": "AttributionPayload" },
  "warnings": ["log_seed_missing_body"]
}
```

**Scopes:**
- `live` — match against `RouteRegistry.current()` (all enabled endpoints); useful from logs page later.
- `draft` — match **only** the drawer’s unsaved endpoint (ignore other routes for branch selection clarity); still use real `BranchSelector` / `BodyMatcher`.
- `endpoint` — optional: live table but constrain candidates to one saved `endpointId` (edit mode after save).

Prefer **draft-first** inside EndpointDrawer so editors see branch hits before Save.

### Pattern 2: OR-of-AND assert groups (additive, not boolean AST)

**What:** Extend `JSON_ASSERT` evaluation from flat AND-fold to:

```
match ⇔ ∃ group ∈ groups: ∀ assert ∈ group: evalOne(assert)
```

Keep `evalOne` / op matrix frozen from Phase 13. No NOT-of-group, no nested OR/AND trees in v2.2.

**Wire model (recommended):**

```java
// BodyRule — additive field; schemaVersion stays 1
record BodyRule(
    BodyMatchType type,
    String value,
    JsonSemanticMode semanticMode,
    List<BodyAssert> asserts,           // legacy = single AND group
    List<List<BodyAssert>> assertGroups // NEW; when non-empty, wins over asserts
) {}
```

**Engine rule:**
1. If `assertGroups != null && !assertGroups.isEmpty()` → OR across groups (skip empty groups as soft-miss for that group).
2. Else if `asserts` present → current AND-fold (v2.1 compat).
3. Empty / null → soft miss (unchanged).

**Validator:**
- Cap total asserts across all groups (reuse `MAX_ASSERTS = 32` or raise slightly, e.g. 32 total / 8 groups).
- Each non-empty group validated with same per-assert rules as today.
- Reject `assertGroups` with zero non-empty groups when type is `JSON_ASSERT`.

**UI:** MatchingRuleFields gains “添加 OR 组”; within each group keep existing AND row editor. Summaries: `组1: a && b  或  组2: c`.

**Attribution:** `body json_assert (path op && ...) || (path op && ...)`.

**IMEX:** additive field; old runtimes that fail-loud on unknown body types already exist — unknown *fields* on BodyRule are typically ignored by Jackson unless FAIL_ON_UNKNOWN; confirm deserializer: if unknown properties ignored, **document** that older servers silently drop OR groups (same class of risk as any additive field). Prefer keep `schemaVersion` 1 + docs note (mirror COMPAT pattern); optional fail-loud only if project chooses stricter IMEX later.

### Pattern 3: Drawer IA without blocking on engine

**What:** Phase 17 restructures EndpointDrawer into scannable Matching / Responses / Faults sections and mounts an empty or stub Try-match panel (layout + copy only). Wire APIs in Phase 18; OR in Phase 19.

**When:** Locked delivery order — IA first so try-match has a stable home and MatchingRuleFields is not mid-move when OR UI lands.

**Trade-offs:** Stub panel temporarily non-functional — acceptable if labeled; avoids thrashing drawer layout twice.

### Pattern 4: Log seed → sample form (not live send)

**What:** User picks recent log row → UI fills TryMatch sample fields from available data → user clicks “试匹配” → admin dry-run. Never `fetch(mockPort + path)`.

**Why:** PROJECT out-of-scope “真发”; dual-plane CORS/cookies/faults would confuse “match only” debugging.

## Data Flow

### Try-match (paste)

```
User pastes method/path/query/headers/body in TryMatchPanel
    ↓
POST /api/endpoints/try-match { sample, scope:draft, draft: formConfig }
    ↓
TryMatchService → BodySnapshot from sample.body
    ↓
EndpointIndexer.toIndexed(draft) → ephemeral RoutingTable(List.of(ep), emptyFallback)
    ↓
matchContext → BranchSelector → BodyMatcher
    ↓
AttributionBuilder.build(context, matchRequest)
    ↓
TryMatchResponse → panel highlights winning branchId (no DB write)
```

### Try-match (log seed)

```
GET /api/logs?endpointId=&size=1  (or GET /api/logs/{id})
    ↓
Map method/path [+ snapshot if present] into sample form
    ↓
(same dry-run path as paste)
```

### Live dispatch (unchanged)

```
Mock plane request → MatchRequest → RoutingTable → Attribution → RequestLogWriter
```

### OR assert save path

```
MatchingRuleFields assertGroups → buildBodyRule → PUT endpoint
    ↓
BranchConfigValidator → JPA JSON → RouteRegistry.rebuild
    ↓
BodyMatcher.jsonAssert uses groups on next mock/try-match call
```

### Key Data Flows

1. **Draft dry-run:** form state → admin API → ephemeral index → attribution (no persist).
2. **Live dry-run:** sample → current RoutingTable (multi-endpoint scoring) → attribution.
3. **OR persist:** assertGroups → validator → snapshot → BodyMatcher + AttributionBuilder + call logs thereafter.
4. **Log seed:** request_log → sample fields → dry-run (completeness depends on snapshot enrichment).

## Scaling Considerations

| Scale | Architecture Adjustments |
|-------|--------------------------|
| Team LAN / dozens of endpoints | Current in-memory RoutingTable + admin dry-run is fine; try-match is O(endpoints) like live match |
| Large body pastes | Cap sample body size (align with BodyRule 1MB / RequestBodyReader limits); reject oversized with ProblemDetail |
| High log volume + snapshots | Truncate body (existing truncation flags); retention limit already on writer; snapshot increases row size — keep bound |

### Scaling Priorities

1. **First bottleneck:** Draft indexer correctness vs live rebuild (semantic drift) — extract shared code early in Phase 18.
2. **Second bottleneck:** Log snapshot storage growth — truncate + retention; do not store response bodies.

## Anti-Patterns

### Anti-Pattern 1: Try-match via mock-plane HTTP

**What people do:** Panel `fetch`es `http://localhost:mockPort/...` “to be realistic.”
**Why it's wrong:** Triggers faults/delays/scripts; pollutes call logs; CORS/dual-port pain; contradicts “no 真发.”
**Do this instead:** Admin `try-match` over `matchContext` only.

### Anti-Pattern 2: Client-side reimplementation of matchers

**What people do:** Port JsonPath/assert logic to TypeScript for instant feedback.
**Why it's wrong:** Op matrix / soft-miss / REGEX-find semantics will drift from `BodyMatcherTest`.
**Do this instead:** Always server dry-run; debounce UI calls.

### Anti-Pattern 3: Full boolean expression AST for MATCH-F03

**What people do:** Nest AND/OR/NOT trees in config JSON.
**Why it's wrong:** Validator/UI/IMEX/attribution explode; out of v2.2 scope.
**Do this instead:** OR across groups, AND within; freeze Phase 13 ops.

### Anti-Pattern 4: Claiming “log replay” without request snapshot

**What people do:** Seed only method/path and call it replay.
**Why it's wrong:** Body/query/header rules silently “match” with empty dimensions or confuse users.
**Do this instead:** Either add snapshot fields or explicit UI warnings + partial-seed labels (`warnings[]`).

### Anti-Pattern 5: OR engine before Drawer IA / try-match

**What people do:** Ship BodyMatcher OR first because “backend is ready.”
**Why it's wrong:** Violates locked delivery order; OR UI needs Matching Studio layout; try-match should validate AND before introducing OR attribution strings.
**Do this instead:** Phases 17 → 18 → 19 as below.

## Integration Points

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| TryMatchService ↔ RoutingTable | Direct Java call | Prefer package-visible indexer helper |
| TryMatchService ↔ AttributionBuilder | Static reuse | Same payload shape as logs |
| EndpointDrawer ↔ TryMatchPanel | Props: draft config, endpointId, open | Panel reads form values; does not own save |
| TryMatchPanel ↔ RequestLog API | List/filter by endpointId | Seed only; dry-run separate |
| BodyMatcher ↔ BranchConfigValidator | Shared limits / empty rules | Keep MAX_ASSERTS in sync |
| IMEX ↔ BodyRule.assertGroups | Additive JSON | Document older-server drop risk |

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| None new | — | Jayway JsonPath / Jackson already in BodyMatcher |

## Suggested Build Order (Phases from 17)

Locked product order: **Drawer IA → try-match → OR**. Map to roadmap phases:

| Phase | Name | Goal | New | Modified | Depends on |
|-------|------|------|-----|----------|------------|
| **17** | Matching Studio Drawer IA | Reorganize EndpointDrawer into scannable Matching / Responses / Faults; mount Try-match **shell** (disabled or “即将推出”); no engine/API contracts required | `TryMatchPanel` stub | `EndpointDrawer`, possibly section split components | — |
| **18** | Try-match / dry-run | Admin try-match API + service; paste sample; log seed; draft + live/endpoint scopes; panel wired; Vitest + MockMvc/IT | `TryMatchController/Service/DTOs`, client `tryMatch.ts`, real `TryMatchPanel` | Extract `EndpointIndexer` from `RouteRegistry`; optional `RequestLog` snapshot + API; `AttributionBuilder` only if response needs extra fields | Phase 17 layout |
| **19** | OR assert groups | Engine OR-of-AND; validator; attribution string; MatchingRuleFields groups UI; help/summaries; IMEX round-trip IT | — | `BodyMatcher`, `MockConfig.BodyRule`, `BranchConfigValidator`, `AttributionBuilder`, `MatchingRuleFields`, `matchingHelp` / `matchSummaries`, endpoints types | Phase 18 (try-match proves group hits in panel) |
| **20** *(optional closeout)* | Matching Studio verification | Playwright journey: edit asserts → try-match → save → mock hit; OR IMEX compat; docs | E2E specs | Docs / REQUIREMENTS traceability | 17–19 |

**Within-phase sequencing tips:**

- **17:** Split drawer sections first; keep `MatchingRuleFields` API stable; stub panel props only.
- **18:** (1) extract indexer + unit-test parity with rebuild, (2) try-match API against live table, (3) draft scope, (4) log seed + snapshot decision, (5) wire UI + highlight `branchId`.
- **19:** (1) BodyMatcher + BodyMatcherTest matrix for OR, (2) validator, (3) attribution, (4) UI groups, (5) try-match panel shows OR summary without API shape change.

**Do not** start Phase 19 engine work in parallel with 17 if it forces MatchingRuleFields form-model churn during IA moves — OR form model (`assertGroups`) should land after the drawer’s Matching section is stable.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Try-match over `matchContext` | HIGH | `RoutingTable.matchContext` + `MatchRequest` already exist |
| No mock-plane send | HIGH | PROJECT lock + dual-port design |
| Log replay gap | HIGH | `RequestLog` source confirms no body/query/headers |
| OR-of-AND additive model | HIGH | Fits current flat `asserts` AND-fold; mirrors WireMock/Mockoon “group” mental model without AST |
| Draft indexer extraction | MEDIUM-HIGH | `RouteRegistry.toIndexedEndpoint` is private today — extract is mechanical but must preserve skip rules (no responses / all disabled) |
| schemaVersion stay 1 | MEDIUM | Consistent with v2.1 additive approach; confirm Jackson unknown-property policy for older servers |

## Gaps / Decisions for Discuss-Phase

- Exact try-match path: `/api/endpoints/try-match` vs `/api/match/try` vs nested `/{id}/try-match`.
- Whether Phase 18 **must** ship request snapshot Flyway or accept partial seed + warnings.
- Max OR groups / per-group assert caps.
- Whether draft try-match should score against **only** the draft endpoint or also show “would lose to higher-priority sibling” (needs live table + draft overlay — richer; defer unless discuss asks).

## Sources

- Shipped code: `BodyMatcher`, `BranchSelector`, `RoutingTable`, `RouteRegistry`, `AttributionBuilder`, `BranchConfigValidator`, `RequestLog` / `CallLogEvent`, `MockDispatchFilter`, `EndpointDrawer`, `MatchingRuleFields`
- `.planning/PROJECT.md` — v2.2 Matching Studio goals, delivery order, out-of-scope
- `.planning/STATE.md` — phases continue from 17; locks for try-match / OR
- Prior `.planning/research/ARCHITECTURE.md` (v2.1 JSON_ASSERT) — superseded for milestone scope by this file

---
*Architecture research for: mock-board v2.2 Matching Studio*
*Researched: 2026-07-30*
