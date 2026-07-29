# Project Research Summary

**Project:** mock-board (第三方接口模拟与响应服务)
**Domain:** Matching UX + JSON body path asserts (milestone **v2.1** on shipped v2.0)
**Researched:** 2026-07-29
**Confidence:** HIGH

## Executive Summary

v2.1 closes the gap between shipped multi-dim matching and everyday “branch on a JSON body field” editing. Competitors (WireMock path+sub-matcher, Mockoon path+op rows) already treat path + operator as table stakes; mock-board still relies on whole-body modes plus a single legacy `JSON_PATH` non-empty check. The milestone adds first-class `JSON_ASSERT` (EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX, AND across rows), keeps whole-body modes and legacy `JSON_PATH` executable, and polishes `MatchingRuleFields` (quick-add, Chinese summaries, collapsible help + op tooltips)—without try-match panels or an EndpointDrawer redesign.

**Recommended approach:** zero new Maven/npm dependencies. Reuse Jayway JsonPath 3.0.0 + Jackson 3 tree equality in `BodyMatcher`, extend `BranchConfigValidator` / ProblemDetail for save-time assert validation, and ship UI entirely on Ant Design Form.List / Tooltip / Collapse. Build **engine op matrix first**, then validation/attribution, then Body UI + help, then Query/Header polish, then IMEX/dispatch harden—so help never drifts ahead of tests.

**Key risks:** conflating EXISTS / NOT_EMPTY / legacy `JSON_PATH`; assert REGEX accidentally using whole-body `matches()` instead of `find()`; EQ values not stored as JSON text fragments; forced Flyway rewrite of historical rows; IMEX packages with `JSON_ASSERT` silently degrading on older runtimes. Mitigate with a golden `BodyMatcherTest` matrix as source of truth, optional UI convert → `NOT_EMPTY` only, additive `schemaVersion` 1 with loud import failure, and Vitest round-trips for mode switch / legacy load.

## Key Findings

### Recommended Stack

See [STACK.md](./STACK.md). v2.1 is a **subsequent milestone on a locked stack**—not greenfield. No new artifacts; extend existing integration points.

**Core technologies:**
- **Jayway JsonPath 3.0.0** (pinned): evaluate each assert `path` — already powers `JSON_PATH` / template helpers; Jackson 3 providers already configured
- **Jackson 3 `JsonNode`**: `EQ` tree equality (same model as `JSON_EQUAL`); convert JsonPath Maps/Lists via `valueToTree` when needed
- **`java.util.regex.Pattern`**: assert `REGEX` = `matcher.find()`; whole-body `REGEX` stays `matches()` — document the split
- **Bean Validation + ProblemDetail**: extend `BranchConfigValidator` for `asserts[i]` pointers — no new validation framework
- **Ant Design 6 Form / Select / Tooltip / Collapse**: assert Form.List, help, quick-add — no RHF/Zod or tippy/markdown CMS for this milestone

### Expected Features

See [FEATURES.md](./FEATURES.md). Scope is MatchingRuleFields + `JSON_ASSERT` only; multi-dim matching, templates, scripts, faults, IMEX, OAS import are already shipped.

**Must have (table stakes):**
- Path + operator body asserts (`JSON_ASSERT`) with AND across rows
- Type-driven value field (hide when op needs none)
- Whole-body modes retained + legacy `JSON_PATH` still loads/matches
- Optional convert `JSON_PATH` → single `NOT_EMPTY` assert
- Query/Header compact rows, quick-add, Chinese summaries
- In-editor matching help (collapse + op tooltips) synced to engine tests
- Save-time validation of asserts; non-JSON body → soft no-match (no 500)

**Should have (competitive):**
- Explicit EXISTS / EMPTY / NOT_EMPTY triad (clearer than WireMock “is present”)
- `EQ` as JSON text fragment + Jackson tree equality
- Assert REGEX = find (partial), documented vs whole-body matches
- Chinese in-product summaries/help; attribution string for `JSON_ASSERT`
- Additive IMEX (`schemaVersion` 1) without forced rewrite

**Defer (post-v2.1):**
- Try-match / dry-run panel; full EndpointDrawer IA redesign
- Forced Flyway rewrite of `JSON_PATH`; JSON Schema body matching
- OR / invert across asserts; OAS → auto-emit `JSON_ASSERT`
- Multipart/XML path matching; in-app JSONPath playground
- AUTH / PROXY / STATE / NOTIF / Podman / IMEX MERGE (other tracks)

### Architecture Approach

See [ARCHITECTURE.md](./ARCHITECTURE.md). Plug into the existing admin → persist → `RouteRegistry` snapshot → `BranchSelector` ∧ `BodyMatcher` → attribution loop. Additive `BodyMatchType.JSON_ASSERT` + `asserts[]` on `MockConfig.BodyRule`; no Flyway data rewrite; no dual-port / RoutingTable redesign.

**Major components:**
1. **`JsonAssertOp` + `BodyAssert` + `BodyMatcher.jsonAssert`** — evaluate path+op AND fold; legacy `jsonPath` untouched
2. **`BranchConfigValidator` + ProblemDetail** — fail loud on save (empty asserts, blank path, EQ JSON, regex length)
3. **`AttributionBuilder`** — human-readable assert chain in call logs
4. **`MatchingRuleFields` + `matchingHelp.ts` / `matchSummaries.ts`** — assert Form.List, mode switch, Q/H polish, help
5. **IMEX passthrough** — additive fields on schemaVersion 1; OAS does not emit asserts

### Critical Pitfalls

See [PITFALLS.md](./PITFALLS.md). Top risks for roadmap/execution:

1. **EXISTS ≠ NOT_EMPTY ≠ legacy JSON_PATH** — keep three semantics; convert → `NOT_EMPTY` only; golden matrix for `""`/`[]`/`{}`/null/missing
2. **Assert REGEX = find, not matches** — do not copy-paste whole-body `matchesRegex`; help must say 部分匹配
3. **EQ value is JSON text fragment** — validate `readTree` at save; UI placeholders (`"u1"`, `42`); never auto-quote in engine
4. **No forced Flyway rewrite; IMEX must fail loud** — keep `JSON_PATH` executable; older runtimes must not silently strip body rules
5. **UI mappers / mode switch wipe state; help drifts from engine** — Vitest round-trips; `BodyMatcherTest` gates help review; empty `asserts[]` rejected

## Implications for Roadmap

Research continues after **v2.0 Phase 12 / 12.1 / 12.2**. Suggest **Phases 13–16** aligned to architecture build order and PITFALLS waves W1–W4 (may map 1:1 or as waves inside fewer phases).

### Phase 13: JSON_ASSERT Domain + Engine + Validation
**Rationale:** Engine tests are the semantic source of truth; UI/help must not ship first (ARCHITECTURE anti-pattern 3; PITFALLS W1).
**Delivers:** `JsonAssertOp`, `BodyAssert`, `BodyMatchType.JSON_ASSERT`, `BodyRule.asserts` serde (legacy `asserts == null`), `BodyMatcher` AND eval + full op matrix, `BranchConfigValidator` + ProblemDetail `asserts[i]`, attribution summary, ctor/switch fallout green.
**Addresses:** FEATURES P1 engine + API validation; legacy keep (no rewrite).
**Avoids:** EXISTS/EMPTY/REGEX/EQ encoding pitfalls; forced migration; runtime 500 on bad path.
**Uses:** JsonPath 3.0 + Jackson 3 only (STACK — no new deps).

### Phase 14: Body Assert UI + In-Editor Help
**Rationale:** Depends on frozen op matrix so tooltips/examples match `BodyMatcherTest`.
**Delivers:** Body mode switch, assert Form.List (path/op/value visibility), `matchingHelp.ts` + Collapse/tooltips, legacy `JSON_PATH` presentation + convert→`NOT_EMPTY`, EndpointDrawer mappers, Vitest for load/convert/mode switch/help keys.
**Addresses:** FEATURES P1 Body form + help + convert.
**Avoids:** Help/engine drift; mapper wipe; EQ bare-string UX.
**Implements:** MatchingRuleFields Body surface + help modules (ARCHITECTURE).

### Phase 15: Query/Header MatchingRuleFields Polish
**Rationale:** Same editor; UI-only; do not change Query/Header matcher semantics (PITFALLS W3).
**Delivers:** Compact rows, quick-add (exact/present/regex), hide value for PRESENT/ABSENT, Chinese row summaries, AND restated in help.
**Addresses:** FEATURES P1 Q/H polish.
**Avoids:** PRESENT/ABSENT value-field regression; summary lying about type.

### Phase 16: Dispatch IT + IMEX Harden + Closeout
**Rationale:** Prove config-is-live on mock port; protect team IMEX across versions.
**Delivers:** ≥2 `BranchDispatchIT` cases (e.g. EXISTS+EQ, EMPTY); IMEX same-build round-trip with asserts; docs note for older-runtime clear failure; OpenAPI still does not emit `JSON_ASSERT`; full suite green.
**Addresses:** FEATURES P2 attribution/IMEX smoke; automated-testing gate.
**Avoids:** Silent IMEX drop; incomplete switch fallout on live dispatch.

### Phase Ordering Rationale

- **Engine → validation → attribution → UI → Q/H polish → IT/IMEX** matches ARCHITECTURE suggested build order and PITFALLS wave ownership (W1→W4).
- Grouping Body UI with help (Phase 14) before Q/H polish (Phase 15) keeps the highest-value body gap closed first while sharing `matchSummaries` / help patterns.
- Compatibility (no Flyway rewrite, additive schemaVersion 1) is a cross-cutting constraint from Phase 13 through 16—not a separate “migration phase.”
- Defer try-match / drawer redesign / OR / JSON Schema so phases stay inside MatchingRuleFields + `JSON_ASSERT`.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 13:** EQ path-result typing (Map/List vs JsonNode) — confirm `valueToTree` vs dual `readTree` in first implementation spike if matrix reveals quirks
- **Phase 13/16:** Exact ProblemDetail pointer shape for nested `responses[n].bodyRule.asserts[i]` vs IMEX-style `errors[]` — align with existing GlobalExceptionHandler patterns

Phases with standard patterns (skip research-phase):
- **Phase 14–15:** Ant Design Form.List / Tooltip / Collapse already used in-app; Vitest+RTL established
- **Phase 16:** Existing `BranchDispatchIT` / failsafe harness; no Testcontainers change for assert logic

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Locked in-repo; design/plan explicitly “no new deps”; JsonPath 3.0.0 latest GA |
| Features | HIGH | Competitor table + approved design non-goals; clear P1/P2/defer |
| Architecture | HIGH | Grounded in shipped BodyMatcher / MatchingRuleFields / IMEX paths |
| Pitfalls | HIGH | Operator matrix + REGEX/EQ/IMEX risks mapped to W1–W4 |

**Overall confidence:** HIGH

### Gaps to Address

- **ProblemDetail field-pointer convention** for nested asserts: decide during Phase 13 planning against current exception handler / IMEX error shape.
- **Optional REGEX Pattern cache** at high QPS: length cap at save is enough for v2.1; cache only if profiling shows cost (STACK/PITFALLS performance).
- **First-visit help auto-expand:** nice-to-have only; collapsed-by-default is the ship bar.
- **Assert-index on miss attribution:** best-effort P2; summary string is the minimum.

## Sources

### Primary (HIGH confidence)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — op matrix, legacy policy, REGEX=find, EQ encoding, IMEX additive
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — delivery order, no new deps
- `.planning/PROJECT.md` — v2.1 goals, out-of-scope, key decisions
- In-repo: `BodyMatcher`, `BodyMatchType`, `MockConfig.BodyRule`, `BranchConfigValidator`, `AttributionBuilder`, `MatchingRuleFields.tsx`, `pom.xml` (`json-path:3.0.0`), `mock-board-ui/package.json`
- Research slot docs: [STACK.md](./STACK.md), [FEATURES.md](./FEATURES.md), [ARCHITECTURE.md](./ARCHITECTURE.md), [PITFALLS.md](./PITFALLS.md) (2026-07-29)

### Secondary (MEDIUM confidence)
- [WireMock Request Matching](https://wiremock.org/docs/request-matching/) — equalToJson, matchesJsonPath + sub-matchers
- [WireMock Cloud — Matching JSON](https://docs.wiremock.io/request-matching/json) — expression + “is present”
- [Mockoon — Dynamic rules](https://mockoon.com/docs/latest/route-responses/dynamic-rules/) — path+op, OR|AND, empty array / schema
- Jayway JsonPath 3.0.0 / Jackson 3 provider docs — Maven Central / README

### Tertiary (LOW confidence)
- Mixed-version IMEX failure UX copy — document during Phase 16; exact user-facing string TBD

---
*Research completed: 2026-07-29*
*Ready for roadmap: yes*
*Replaces stale 2026-06-19 greenfield SUMMARY — focus is v2.1 Matching UX + JSON Body Asserts only*
