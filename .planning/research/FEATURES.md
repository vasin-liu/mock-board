# Feature Research

**Domain:** Matching-rules UX + structured JSON body asserts (mock-board milestone **v2.1**)
**Researched:** 2026-07-29
**Confidence:** HIGH

> **Scope:** Subsequent milestone only. Multi-dim matching (path/query/header/body), whole-body `JSON_EQUAL` / `JSON_SUBSET` / `JSON_PATH`, branches, templates, scripts, faults, IMEX, and OAS import are **already shipped** (v1.0–v2.0). This document maps what users must be able to do for **JSON_ASSERT + MatchingRuleFields polish**, what differentiates us, and what to defer. Aligns with design non-goals: no try-match, no full EndpointDrawer redesign.

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume once they open a branch matching editor for JSON APIs. Missing these after competitors (WireMock Cloud path+sub-matcher, Mockoon Rules path+op) makes mock-board feel unfinished for the common “branch on body field” case. [Confidence: HIGH]

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Path + operator body asserts (`JSON_ASSERT`) | WireMock: JSONPath + sub-matcher (equalTo / contains / matches / “is present”); Mockoon: body target + path + equals / regex / null / empty array / array includes. Single “path non-empty” field is not enough | MEDIUM | Engine + API + UI. Ops: `EXISTS` / `NOT_EXISTS` / `EMPTY` / `NOT_EMPTY` / `EQ` / `CONTAINS` / `REGEX`. Depends on existing Jayway + `BodyMatcher` |
| Multi-row asserts combined with **AND** | Query/Header lists already AND; WireMock stacks `bodyPatterns`; Mockoon supports AND within a response | LOW | Same mental model as Query/Header; document in help |
| Type-driven value field (hide when op needs none) | PRESENT/ABSENT and EXISTS/EMPTY-style ops must not demand a fake value | LOW | Mirror Query/Header `needsValueField`; clear value when op changes |
| Whole-body modes retained | Users still need full-document equal / subset / contains / regex | LOW | Keep `JSON_EQUAL`, `JSON_SUBSET`, `CONTAINS`, `REGEX`; UI mode switch: whole body vs path asserts |
| Legacy `JSON_PATH` still loads & matches | Existing configs / IMEX must not break | LOW | Semantics unchanged (non-null, non-empty path result). No forced Flyway rewrite |
| Optional convert `JSON_PATH` → `NOT_EMPTY` assert | Escape hatch out of legacy without silent migration | LOW | Closest semantic cousin; help must state EXISTS ≠ NOT_EMPTY ≠ legacy |
| Query/Header compact rows + hide value for PRESENT/ABSENT | Dense mis-fills are the #1 editor friction today | LOW | Already partially structured; polish only inside `MatchingRuleFields` |
| Quick-add shortcuts (exact / present / regex) | Competitors make common rules one click | LOW | Prefill name empty + type (+ value placeholder for exact/regex) |
| Per-row human-readable summary (Chinese) | At-a-glance intent without decoding enums | LOW | e.g. `query.id 精确 = "42"`, `$.items 为空` |
| In-editor matching help (collapse + op tooltips) | Engine semantics (empty vs exists, REGEX=find) are non-obvious; WireMock/Mockoon docs live outside the form | MEDIUM | Collapsible 「匹配规则说明」 per tab; tooltips with ± examples; copy in `matchingHelp.ts` synced to `BodyMatcherTest` |
| Save-time validation of asserts | Bad path/op/value must fail admin save with field pointers, not silent runtime miss | MEDIUM | Extend `BranchConfigValidator`; RFC 7807 ProblemDetail with `asserts[i]` |
| Non-JSON body → no match (no 500) | Consistent with existing JSON_* behavior | LOW | Runtime soft-fail; document in Body help |

### Differentiators (Competitive Advantage)

Not required to “look complete,” but high leverage for mock-board’s Core Value (configure → live) and Chinese team UX. Stay inside MatchingRuleFields — do not invent a new product surface. [Confidence: HIGH]

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Explicit **EMPTY** / **NOT_EMPTY** / **EXISTS** triad | WireMock “is present” blurs empty `[]`/`{}`/`""`; Mockoon splits null vs empty array but not a clean exists-vs-non-empty matrix. Users hit this daily when branching on collections | MEDIUM | Document matrix in help; tests are source of truth |
| `EQ` as JSON text fragment + tree equality | Avoids Mockoon-style string-coercion traps on numbers/booleans | MEDIUM | `value` parsed then Jackson `JsonNode.equals` vs path result |
| `REGEX` assert = **find** (partial), documented | Matches “contains-like” expectation for field values; whole-body `REGEX` stays full `matches()` — call out the difference | LOW | Help + tooltip must say find, not `matches()` |
| Chinese summaries + help copy in-product | WireMock/Mockoon help is English docs / external evaluators; our editor carries semantics | LOW | Differentiators for local team UX, not engine power |
| Attribution string for `JSON_ASSERT` in call logs | Extends shipped match attribution; “why this branch” stays useful after richer body rules | LOW | Best-effort assert index/op in summary; not a blocker |
| Additive IMEX (`schemaVersion` 1) without forced rewrite | Team configs stay portable; old runtimes fail import clearly if they lack `JSON_ASSERT` | LOW | Document; OAS import does **not** emit asserts this milestone |

### Anti-Features (Commonly Requested, Often Problematic)

Explicitly out of **v2.1** — either design non-goals or competitor features that inflate scope without unlocking the matching-edit loop. [Confidence: HIGH]

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Try-match / dry-run panel (“paste request → see which branch hits”) | Debugging wrong branch is painful | New IA + request capture UI; design non-goal; slows polish of the editor itself | Call-log attribution + clearer rule summaries; revisit post-v2.1 |
| Full EndpointDrawer information-architecture redesign | Drawer feels crowded | Touches branches, faults, scripts, IMEX surfaces; high regression risk | Surgical `MatchingRuleFields` + help only |
| Forced Flyway rewrite of historical `JSON_PATH` | “Clean schema, one body type” | Breaks silent upgrades; migration edge cases (empty vs exists) | Keep execute + optional UI convert → `NOT_EMPTY` |
| JSON Schema body matching (Mockoon “valid JSON schema” + data bucket) | Schema-first teams ask for it | Needs schema store / buckets + Ajv-class engine; orthogonal to path asserts | Defer; whole-body equal/subset covers coarse shape |
| OR across body asserts / invert toggles (Mockoon OR\|AND + `!`) | “Match if A or B” | Explodes help & validation; Query/Header are AND today — inconsistency if Body alone gets OR | Multiple branches (one assert set each) or separate endpoints; AND only in v2.1 |
| Primary UX = raw JSONPath filters (`$[?(@.x == 1)]`) | Power users copy WireMock/Jayway filters | Hard to read, easy to get wrong, duplicates EQ/EXISTS UI | Structured rows; advanced filter path as future escape if needed |
| WireMock nested “jsonPath + arbitrary sub-matcher object” API shape | 1:1 WireMock stub import | Constrains our domain model; UI would mirror nested JSON | Flatten to `asserts[{path,op,value}]` |
| Online JSONPath playground / external evaluator in-app | Mockoon ships evaluator links | Nice-to-have chrome; not required for assert editing | In-editor help examples; defer playground |
| Multipart / XML / non-JSON path matching expansion | Parity with Mockoon body formats | Design non-goal; expands parser surface | Keep JSON_* no-match on non-JSON |
| AUTH / PROXY / STATE / NOTIF / Podman / IMEX multi-sibling MERGE | Carry-over wishlist | Outside matching UX milestone | Tracked elsewhere; do not couple |

## Feature Dependencies

```
[Shipped] BodyMatcher + BodyMatchType (JSON_EQUAL|SUBSET|PATH|CONTAINS|REGEX)
    └──requires──> Jayway JsonPath + Jackson 3 (already)
         └──enhances──> [v2.1] JSON_ASSERT + JsonAssertOp matrix

[Shipped] MockConfig.BodyRule / admin create-update / BranchConfigValidator
    └──requires──> [v2.1] asserts[] wire shape + save validation

[Shipped] MatchingRuleFields + EndpointDrawer form mappers
    └──requires──> [v2.1] Body assert Form.List + mode switch
         └──enhances──> Query/Header quick-add + Chinese summaries
         └──enhances──> matchingHelp.ts (collapse + tooltips)

[Shipped] Call-log AttributionBuilder
    └──enhances──> JSON_ASSERT summary text

[Shipped] IMEX schemaVersion 1
    └──enhances──> Additive JSON_ASSERT fields (no version bump)

[v2.1] Legacy JSON_PATH presentation
    └──requires──> Unchanged BodyMatcher.jsonPath semantics
         └──enhances──> Optional convert → NOT_EMPTY

Try-match panel ──conflicts──> v2.1 scope (defer)
Full drawer redesign ──conflicts──> MatchingRuleFields-only delivery
Forced JSON_PATH migration ──conflicts──> Compatibility goal
```

### Dependency Notes

- **`JSON_ASSERT` requires existing `BodyMatcher` / `BodyRule`:** New enum value + `asserts` list; do not replace whole-body modes.
- **UI Body form requires TS types + mappers (`endpoints.ts`, `buildBodyRule` / `bodyRuleToForm`):** Mode switch must round-trip legacy `JSON_PATH` and new asserts.
- **Help requires engine test matrix:** `BodyMatcherTest` is authoritative; UI copy reviewed against it to prevent EXISTS/EMPTY/REGEX drift.
- **Query/Header polish enhances shared `RuleListFields`:** Same AND semantics restated in help; no new match dimensions.
- **IMEX additive enhances portability:** Older runtimes without `JSON_ASSERT` should fail import clearly — document, do not silent-drop.
- **OAS import does not depend on asserts:** Drafts keep current body rules; emitting `JSON_ASSERT` from schemas is future work.
- **Try-match / drawer redesign conflict with milestone goal:** They compete for the same UX budget; design explicitly chose asserts + MatchingRuleFields polish.

## MVP Definition

### Ship in v2.1 (this milestone)

Minimum to close the “JSON body matching is hard to edit / hard to read” gap.

- [ ] `JSON_ASSERT` engine ops + AND evaluation — essential expressiveness
- [ ] Admin API accept/validate/return asserts — config-is-live loop
- [ ] Body path-assert form (path / op / value visibility) — primary UX
- [ ] Retain whole-body modes + legacy `JSON_PATH` execute — no breakage
- [ ] Optional convert `JSON_PATH` → single `NOT_EMPTY` — migration without force
- [ ] Query/Header quick-add + hide value + Chinese row summaries — faster common edits
- [ ] Collapsible matching help + operator tooltips — semantics in-editor
- [ ] Unit op matrix + ≥2 dispatch ITs + Vitest for form/help/convert — automated testing gate

### Nice-to-have inside v2.1 (not blockers)

- [ ] First-visit auto-expand of help — optional; collapsed-by-default is enough
- [ ] Assert index/op on miss attribution beyond summary string — best-effort

### Defer past v2.1

- [ ] Try-match / dry-run panel — design non-goal; higher IA cost
- [ ] Full EndpointDrawer redesign — out of scope
- [ ] Forced DB migration off `JSON_PATH` — compatibility risk
- [ ] JSON Schema body matching / data buckets — Mockoon parity, large surface
- [ ] OR / invert across asserts — use multiple branches instead
- [ ] OAS import → auto-emit `JSON_ASSERT` — additive later
- [ ] Multipart/XML path matching — non-JSON expansion
- [ ] In-app JSONPath playground — external docs suffice
- [ ] AUTH / PROXY / STATE / NOTIF / Podman / IMEX MERGE multi-sibling — other tracks

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| `JSON_ASSERT` engine + API validation | HIGH | MEDIUM | P1 |
| Body path-assert Form.List + mode switch | HIGH | MEDIUM | P1 |
| Legacy `JSON_PATH` keep + convert → `NOT_EMPTY` | HIGH | LOW | P1 |
| In-editor help + op tooltips | HIGH | LOW–MEDIUM | P1 |
| Query/Header quick-add + summaries + value hide | HIGH | LOW | P1 |
| Attribution summary for asserts | MEDIUM | LOW | P2 |
| IMEX smoke / clear fail on unknown type | MEDIUM | LOW | P2 |
| First-visit help expand | LOW | LOW | P3 |
| Try-match panel | HIGH | HIGH | P3 (defer) |
| JSON Schema body match | MEDIUM | HIGH | P3 (defer) |
| OR / invert asserts | MEDIUM | MEDIUM | P3 (defer) |
| Full drawer redesign | MEDIUM | HIGH | P3 (defer) |

**Priority key:**
- P1: Must ship in v2.1
- P2: Should ship if cheap once P1 is green
- P3: Explicitly deferred / anti-feature for this milestone

## Competitor Feature Analysis

| Feature | WireMock / WireMock Cloud | Mockoon | Our Approach (v2.1) |
|---------|---------------------------|---------|---------------------|
| Whole-body JSON equal | `equalToJson` (+ ignore extra/order options) | Full-body equals via empty path + equals | Keep `JSON_EQUAL` / `JSON_SUBSET` (no new ignore-extra knobs) |
| Path presence | `matchesJsonPath` alone ≈ “returns something”; UI “is present” | `null` op (null or absent) | Explicit `EXISTS` / `NOT_EXISTS` (null ≈ not exists) |
| Empty collections | Implicit via path result emptiness / filters | `empty array` op | `EMPTY` / `NOT_EMPTY` covering `[]` / `{}` / `""` |
| Path equals / contains / regex | JSONPath + nested sub-matcher | Path + equals / regex / array includes | Flattened assert rows: `EQ` / `CONTAINS` / `REGEX` |
| Multi-condition body | Multiple `bodyPatterns` (AND) | Multiple rules; OR\|AND toggle | AND only (align Query/Header); OR via more branches |
| Invert rule | `doesNotMatch*` / absent patterns | Invert toggle on rule | Defer invert; use `NOT_EXISTS` / opposite branch |
| Editor help | Docs site; Cloud UI labels | Docs + online path evaluator | **In-editor** collapse + tooltips bound to engine tests |
| Legacy path-only | N/A (API-first) | N/A | Keep `JSON_PATH`; optional convert to `NOT_EMPTY` |
| Try / evaluate path | Limited in OSS UI | Online JSONPath evaluator | Defer try-match & playground |
| JSON Schema match | `matchesJsonSchema` | Schema via data bucket | Defer |
| Query/Header UX | Matcher dropdowns in Cloud | Target + path + op rows | Compact rows, quick-add, Chinese summaries |

## What Users Must Be Able To Do (v2.1 checklist)

1. Choose **路径断言** and add one or more rows: path + operator [+ value].
2. Express exists / missing-or-null / empty / non-empty / equals / contains / regex **without** hand-writing empty-trap JSONPath.
3. See that multiple asserts **all** must pass (AND).
4. Still configure whole-body equal/subset/contains/regex when that is the right tool.
5. Open old endpoints with `JSON_PATH`, see a clear legacy summary, optionally convert to `NOT_EMPTY`.
6. Add a common Query/Header exact or present rule in one quick action; read each row’s Chinese summary.
7. Expand matching help and hover operators to learn engine semantics (especially EXISTS vs NOT_EMPTY vs legacy, and REGEX=find).

## What We Should Defer

Anything that is **not** MatchingRuleFields + `JSON_ASSERT`: try-match, drawer IA redesign, forced migrations, schema matching, OR/invert, multipart/XML, OAS→assert codegen, and unrelated v2.0 carry-overs (AUTH/PROXY/STATE/NOTIF/Podman/IMEX MERGE).

## Sources

- mock-board design: `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`
- mock-board plan: `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md`
- mock-board `PROJECT.md` (v2.1 goal, out-of-scope, decisions)
- Shipped baseline: `BodyMatcher`, `BodyMatchType`, `MatchingRuleFields.tsx`
- [WireMock Request Matching](https://wiremock.org/docs/request-matching/) — `equalToJson`, `matchesJsonPath` + nested sub-matchers
- [WireMock Cloud — Matching JSON](https://docs.wiremock.io/request-matching/json) — expression-only vs expression + sub-match / “is present”
- [Mockoon — Dynamic rules](https://mockoon.com/docs/latest/route-responses/dynamic-rules/) — path + op rows, OR\|AND, invert, empty array / array includes / JSON Schema

---
*Feature research for: mock-board v2.1 Matching UX + JSON Body Asserts*
*Researched: 2026-07-29*
*Replaces prior v1-wide FEATURES.md landscape for this research slot; v1 table-stakes remain historically valid in git history / PROJECT Validated list.*
