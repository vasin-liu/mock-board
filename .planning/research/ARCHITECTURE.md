# Architecture Research

**Domain:** mock-board v2.1 — JSON_ASSERT body matching + MatchingRuleFields UX polish (integration into existing dual-plane mock engine)
**Researched:** 2026-07-29
**Confidence:** HIGH (grounded in shipped v2.0 code paths + approved design/plan)

> Milestone-scoped research. Full-system v1/v2 architecture remains as shipped; this document answers only: how `JSON_ASSERT` and matching UX polish plug into the existing admin → persist → RoutingTable → BodyMatcher → attribution loop.

## Standard Architecture

### System Overview (v2.1 delta highlighted)

```
┌──────────────────────────────────────────────────────────────────────┐
│  Admin SPA — EndpointDrawer → MatchingRuleFields                     │
│    Query/Header rows (polish) │ Body mode │ NEW: assert Form.List    │
│    NEW: matchingHelp.ts + matchSummaries.ts                          │
└───────────────┬──────────────────────────────────────────────────────┘
                │ PUT/POST /api/endpoints  BodyRule { type, value?, asserts? }
                ▼
┌──────────────────────────────── CONTROL PLANE ───────────────────────┐
│  Admin API  →  BranchConfigValidator (+ JSON_ASSERT rules)           │
│             →  ProblemDetail (asserts[i] pointer)                    │
│             →  JPA config JSON (BodyRule additive; no Flyway rewrite)│
│             →  RouteRegistry.rebuild → immutable RoutingTable        │
└───────────────┬──────────────────────────────────────────────────────┘
                │ IndexedBranch.bodyRule (unchanged holder)
                ▼
┌──────────────────────────────── MOCK PLANE ──────────────────────────┐
│  BranchSelector: QueryMatcher ∧ HeaderMatcher ∧ BodyMatcher          │
│  BodyMatcher: existing JSON_* / CONTAINS / REGEX                     │
│               + NEW JSON_ASSERT → Jayway JsonPath, AND across rows   │
│               + legacy JSON_PATH unchanged                           │
│  AttributionBuilder: NEW summarizeBodyRule for assert list           │
└──────────────────────────────────────────────────────────────────────┘
```

Unchanged planes: dual-port admin/mock, snapshot publish via `AtomicReference`, response render (static/template/script), fault scheduler, IMEX `schemaVersion` 1 (additive fields only).

### Component Responsibilities

| Component | Responsibility | v2.1 change |
|-----------|----------------|-------------|
| `BodyMatchType` | Body rule discriminant | **Modify** — add `JSON_ASSERT` |
| `JsonAssertOp` | Assert operator enum | **New** |
| `MockConfig.BodyAssert` | `{path, op, value?}` row | **New** |
| `MockConfig.BodyRule` | Wire/persist body condition | **Modify** — add `List<BodyAssert> asserts` (4th field); legacy 3-field JSON still deserializes |
| `BodyMatcher` | Evaluate body dimension | **Modify** — `case JSON_ASSERT`; keep `jsonPath` semantics |
| `BranchSelector` / `IndexedBranch` | Stage-2 branch pick; hold compiled rules | **Unchanged** (opaque `BodyRule`) |
| `RouteRegistry` | Build snapshot from config | **Minimal** — ctor sites pass `asserts`; no new compile unless assert REGEX precompile is deferred to runtime |
| `BranchConfigValidator` | Save-time branch invariants | **Modify** — validate assert list / op / value |
| `GlobalExceptionHandler` | RFC 7807 ProblemDetail | **Modify or reuse** — surface `asserts[i]` paths (mirror IMEX `errors[]` pattern) |
| `AttributionBuilder` | Call-log match summaries | **Modify** — `summarizeBodyRule` for assert AND chain |
| `MatchingRuleFields` | Query/Header/Body editor | **Modify** — assert rows, quick-add, summaries, help Collapse |
| `matchingHelp.ts` / `matchSummaries.ts` | In-editor copy + Chinese row summaries | **New** |
| `endpoints.ts` + `EndpointDrawer` | TS types + load/save mappers | **Modify** — `buildBodyRule` / `bodyRuleToForm` accept asserts |
| IMEX / OpenAPI | Package import-export; OAS drafts | **Passthrough** — no schemaVersion bump; OAS does not emit `JSON_ASSERT` |

## Recommended Project Structure

```
src/main/java/com/mockboard/
├── domain/MockConfig.java              # BodyRule + NEW BodyAssert
├── engine/matching/
│   ├── BodyMatchType.java              # + JSON_ASSERT
│   ├── JsonAssertOp.java               # NEW
│   ├── BodyMatcher.java                # + jsonAssert(...)
│   ├── BranchSelector.java             # unchanged call site
│   └── QueryMatcher.java / HeaderMatcher.java  # unchanged semantics
├── admin/
│   ├── BranchConfigValidator.java      # + assert validation
│   └── GlobalExceptionHandler.java     # ProblemDetail field paths
├── engine/routing/RouteRegistry.java   # BodyRule rebuild (minimal)
└── logging/AttributionBuilder.java     # assert summary string

mock-board-ui/src/
├── api/endpoints.ts                    # BodyMatchType + BodyAssert
├── matching/
│   ├── matchingHelp.ts                 # NEW — ops/docs/tooltips
│   └── matchSummaries.ts               # NEW — Chinese row summaries
└── components/
    ├── MatchingRuleFields.tsx          # assert Form.List + Q/H polish
    └── EndpointDrawer.tsx              # wire load/save asserts
```

### Structure Rationale

- **Engine types stay in `engine.matching`:** `JsonAssertOp` lives next to `BodyMatchType` / matchers so the op matrix and tests share one package.
- **Wire shape stays on `MockConfig`:** Admin API, JPA JSON column, IMEX, and `IndexedBranch` already speak `MockConfig.BodyRule` — extending the record avoids a parallel DTO layer.
- **UI help as a sibling module:** `matchingHelp.ts` keeps copy out of JSX and makes “help ↔ `BodyMatcherTest` matrix” reviewable; not a shared Java/TS codegen boundary in v2.1.

## Architectural Patterns

### Pattern 1: Additive body-rule discriminant (no migration)

**What:** New `BodyMatchType.JSON_ASSERT` with optional `asserts[]`; legacy `JSON_PATH` rows keep executing `BodyMatcher.jsonPath` (non-empty path result).
**When to use:** Evolving match expressiveness without Flyway rewrite of historical configs.
**Trade-offs:** Two path-oriented modes coexist until users convert; UI must present legacy clearly. Avoids risky data migration.

**Example (wire):**
```json
{
  "type": "JSON_ASSERT",
  "asserts": [
    { "path": "$.items", "op": "EMPTY" },
    { "path": "$.user.id", "op": "EQ", "value": "\"u1\"" }
  ]
}
```

### Pattern 2: AND across homogeneous rule lists

**What:** Query/Header already AND all rows; `JSON_ASSERT` AND-evaluates assert rows the same way. Empty assert list → save-time reject (not runtime “always true”).
**When to use:** Multi-condition body intent without inventing OR groups (out of scope).
**Trade-offs:** Simple mental model; cannot express OR without multiple branches (existing product pattern).

### Pattern 3: Engine tests as semantic source of truth

**What:** `BodyMatcherTest` operator matrix (null / missing / `[]` / `{}` / `""` / scalars) defines behavior; UI `matchingHelp.ts` documents it; Vitest checks help presence, not engine truth.
**When to use:** Any UI copy that risks drifting from matchers.
**Trade-offs:** Manual sync checklist; no codegen in v2.1.

### Pattern 4: Fail soft at runtime, fail loud at save

**What:** Non-JSON body, bad JsonPath, ambiguous CONTAINS → branch miss (no 500). Invalid asserts on admin save → ProblemDetail with `asserts[i]` pointer.
**When to use:** Shared mock plane must never crash callers; config errors belong on control plane.
**Trade-offs:** Misconfigured asserts look like “default branch hit” unless attribution/help guides the user.

## Data Flow

### Request Flow (unchanged skeleton; body eval extended)

```
Mock HTTP request
    ↓
Dispatch → MatchRequest + BodySnapshot
    ↓
RoutingTable → endpoint match → BranchSelector
    ↓
QueryMatcher ∧ HeaderMatcher ∧ BodyMatcher
    ↓                              ↓
                         JSON_ASSERT: ∀ assert
                           JsonPath.read(path) → op(result, value?)
    ↓
Winner branch → render → faults → response
    ↓
AttributionBuilder (matchedBodyRule summary includes assert chain)
```

### Config save flow (v2.1)

```
MatchingRuleFields (asserts Form.List)
    ↓ buildBodyRule(mode, value, asserts?)
Admin API BodyRule JSON
    ↓ BranchConfigValidator (path/op/value rules)
Persist endpoint config JSON (JPA)
    ↓ RouteRegistry.rebuild
IndexedBranch.bodyRule → live on next request (no restart)
```

### Key Data Flows

1. **Path-assert configure → live hit:** UI `JSON_ASSERT` → validated save → snapshot rebuild → `BodyMatcher` AND-eval → branch status/body.
2. **Legacy load + optional convert:** Stored `JSON_PATH` loads into form as legacy mode; convert button rewrites form to one `NOT_EMPTY` assert → next save persists `JSON_ASSERT` (engine never auto-migrates).
3. **IMEX round-trip:** `schemaVersion` 1 package may carry `asserts`; older runtimes that lack the enum fail deserialize/import clearly — document, do not bump version.
4. **Attribution:** Logs show human-readable `body json_assert $.items EMPTY && $.id EQ` for debugging misses/hits.

## New vs Modified (explicit)

### New components / files

| Artifact | Role |
|----------|------|
| `JsonAssertOp` | EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX |
| `MockConfig.BodyAssert` | Assert row record |
| `matchingHelp.ts` | Collapsible docs + operator tooltips |
| `matchSummaries.ts` | Chinese per-row summaries (Q/H/Body) |
| `BodyRuleJsonAssertSerdeTest` | Jackson round-trip + legacy null asserts |
| Assert UI inside `BodyRuleFields` | Form.List path/op/value |
| Dispatch IT cases | ≥2 JSON_ASSERT hit/miss paths |

### Modified components / files

| Artifact | Change |
|----------|--------|
| `BodyMatchType` | Add `JSON_ASSERT` |
| `MockConfig.BodyRule` | Add `asserts`; update all `new BodyRule(...)` call sites |
| `BodyMatcher` | Implement `jsonAssert`; leave `jsonPath` untouched |
| `BodyMatcherTest` | Full op matrix |
| `BranchConfigValidator` | Assert list validation |
| `AttributionBuilder` | Assert-aware summary |
| `GlobalExceptionHandler` / validation exception | Pointer/index for `asserts[i]` (reuse IMEX-style `errors[]` if needed) |
| `endpoints.ts` | Types + optional `asserts` |
| `MatchingRuleFields.tsx` | Mode, asserts, Q/H polish, help Collapse |
| `EndpointDrawer.tsx` | Pass asserts through mappers |
| OpenAPI/IMEX tests | Ctor fallout only; no schemaVersion bump |

### Explicitly untouched

- Dual-port connectors, `RoutingTable` publish mechanics
- `QueryMatcher` / `HeaderMatcher` evaluation logic (UI-only polish)
- Forced Flyway rewrite of historical `JSON_PATH`
- EndpointDrawer information architecture / try-match panel
- OpenAPI importer emitting `JSON_ASSERT`

## Scaling Considerations

| Scale | Architecture Adjustments |
|-------|--------------------------|
| Team shared mock (typical) | Current design fine; assert lists small (≤ tens of rows) |
| Very large assert lists | Prefer branching over huge AND lists; optional save-time max length later |
| High RPS mock traffic | JsonPath per assert is the cost center — keep AND short-circuit; avoid pre-parsing whole body twice beyond existing snapshot |

### Scaling Priorities

1. **First bottleneck:** Per-request Jayway evaluation × assert count — short-circuit on first false; reuse `BodySnapshot.decodedText()`.
2. **Second bottleneck:** Help/UI complexity — keep help module data-driven; do not grow EndpointDrawer scope.

## Anti-Patterns

### Anti-Pattern 1: Flyway rewrite of `JSON_PATH` → `JSON_ASSERT`

**What people do:** Migrate all rows to `NOT_EMPTY` in DB.
**Why it's wrong:** Spec forbids forced rewrite; `EXISTS` ≠ legacy non-empty; silent semantic drift.
**Do this instead:** Keep `JSON_PATH` in engine; optional UI convert only.

### Anti-Pattern 2: UI-only asserts without engine discriminant

**What people do:** Encode asserts as special JSONPath strings or templates.
**Why it's wrong:** Opaque, unvalidatable, breaks IMEX clarity.
**Do this instead:** First-class `JSON_ASSERT` + `asserts[]` on `BodyRule`.

### Anti-Pattern 3: Building UI before engine op matrix

**What people do:** Ship form + help, then discover REGEX/EMPTY edge cases.
**Why it's wrong:** Help and tooltips must match `BodyMatcherTest`; rework thrash.
**Do this instead:** Domain → BodyMatcher + tests → validation → attribution → UI.

### Anti-Pattern 4: Runtime 500 on bad JsonPath

**What people do:** Throw from matcher into dispatch.
**Why it's wrong:** Breaks mock plane stability; callers expect miss or default branch.
**Do this instead:** Catch → no-match; validate paths at save where feasible.

## Integration Points

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| MatchingRuleFields ↔ admin API | `BodyRule` JSON | Additive `asserts`; whole-body modes keep `value` |
| Admin API ↔ validator | `BranchConfigValidator` | Reject empty asserts, blank path, missing value for EQ/CONTAINS/REGEX; regex ≤ 512 |
| Validator ↔ client | ProblemDetail | Prefer path `responses[n].bodyRule.asserts[i].…` or `errors[]` like IMEX |
| Persist ↔ RouteRegistry | Config JSON → `IndexedBranch` | No new snapshot type; rebuild already refreshes body rules |
| BranchSelector ↔ BodyMatcher | Direct static call | Single new switch arm; Query/Header unchanged |
| BodyMatcher ↔ Jayway JsonPath | Library | Already used by `JSON_PATH`; assert ops share `JsonPath.read` |
| BodyMatcher ↔ AttributionBuilder | Summary string only | Best-effort assert index on miss is optional, not a blocker |
| IMEX ↔ BodyRule | schemaVersion 1 additive | Document older runtime failure; no version bump |
| Help module ↔ engine | Human sync | Checklist against `BodyMatcherTest` matrix |

### External Services

| Service | Integration Pattern | Notes |
|---------|---------------------|-------|
| Jayway JsonPath | In-process in `BodyMatcher` | Path syntax errors → no-match |
| Jackson 3 | EQ tree equality; wire serde | `EQ` value = JSON text fragment |
| Ant Design Form.List | Assert / Q/H rows | Value field hidden when op needs none |

## Suggested Build Order

Dependency-aware waves (engine before UI):

1. **Domain + serde** — `JsonAssertOp`, `BodyAssert`, `BodyMatchType.JSON_ASSERT`, `BodyRule.asserts`, fix all constructors, Jackson round-trip + legacy `asserts == null`.
2. **Engine** — `BodyMatcher` `JSON_ASSERT` evaluation + full `BodyMatcherTest` op matrix; legacy `JSON_PATH` regression.
3. **Admin validation** — `BranchConfigValidator` + ProblemDetail / field pointers for `asserts[i]`.
4. **Attribution** — `AttributionBuilder.summarizeBodyRule` assert summary.
5. **Frontend types/mappers** — `endpoints.ts`, `buildBodyRule` / `bodyRuleToForm` (+ asserts), `matchSummaries.ts`.
6. **Body UI + help** — assert Form.List, mode switch, `matchingHelp.ts`, legacy `JSON_PATH` presentation + convert→`NOT_EMPTY`, EndpointDrawer wire-up + Vitest.
7. **Query/Header polish** — compact rows, quick-add, Chinese summaries, value hide for PRESENT/ABSENT.
8. **Integration harden** — `BranchDispatchIT` (≥2 JSON_ASSERT cases), IMEX/OpenAPI ctor fallout only, green suite.

## Sources

- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md`
- Code: `BodyMatcher`, `BodyMatchType`, `MockConfig.BodyRule`, `BranchSelector`, `RouteRegistry`, `BranchConfigValidator`, `AttributionBuilder`, `GlobalExceptionHandler`, `MatchingRuleFields.tsx`, `endpoints.ts`
- `.planning/PROJECT.md` — v2.1 milestone scope and decisions

---
*Architecture research for: mock-board v2.1 JSON_ASSERT + MatchingRuleFields integration*
*Researched: 2026-07-29*
