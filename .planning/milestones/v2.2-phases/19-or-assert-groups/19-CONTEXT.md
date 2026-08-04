# Phase 19: OR assert groups - Context

**Gathered:** 2026-08-03
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.2 research + REQUIREMENTS OR-01..05 + Phase 13/18 locks)

<domain>
## Phase Boundary

Deliver **OR across JSON_ASSERT assert groups** (AND within each group): engine evaluation, admin create/update validation with ProblemDetail group/index pointers, Body MatchingRuleFields group editor with Chinese 组内且 / 组间或 copy, call-log + try-match attribution that summarizes OR without implying Query/Header became OR, and IMEX schemaVersion 1 round-trip with fail-loud documentation + automated coverage.

**In scope:** OR-01, OR-02, OR-03, OR-04, OR-05 — `BodyMatcher` OR-of-AND; additive `MockConfig.BodyRule.assertGroups`; `BranchConfigValidator` caps + pointers; `AttributionBuilder` OR narrative; `MatchingRuleFields` / `matchingHelp` / `matchSummaries`; IMEX docs + round-trip IT. Try-match panel inherits attribution via existing `AttributionBuilder` (no try-match API shape change).

**Out of scope:** Full boolean AST / nested OR-AND beyond one-level groups (MATCH-F07); Query/Header lists becoming OR; multipart MATCH-F04; OAS→JSON_ASSERT MATCH-F05; panel live send MATCH-F06; schemaVersion bump; new Maven/npm dependencies; rewriting try-match scopes or EndpointDrawer tab IA.

</domain>

<decisions>
## Implementation Decisions

### Wire shape & precedence (OR-01)
- **D-01:** Add additive `List<List<BodyAssert>> assertGroups` on `MockConfig.BodyRule` (research Pattern 2). Keep existing `asserts` for v2.1 flat AND. `schemaVersion` stays **1**. Wire example:
  ```json
  {
    "type": "JSON_ASSERT",
    "assertGroups": [
      [{ "path": "$.a", "op": "EQ", "value": "\"1\"" }],
      [{ "path": "$.b", "op": "EXISTS" }, { "path": "$.c", "op": "NOT_EMPTY" }]
    ]
  }
  ```
- **D-02:** Engine / validator precedence: if `assertGroups != null && !assertGroups.isEmpty()` → OR across groups, AND within each group; **ignore** flat `asserts` when groups win. Else if flat `asserts` present → current single AND-fold (v2.1 compat). Else → soft miss at runtime / reject on save for `JSON_ASSERT`.
- **D-03:** UI save policy (compat-safe): **exactly one** logical group → emit flat `asserts` only (`assertGroups` null/absent) so packages stay identical to v2.1. **Two or more** groups → emit `assertGroups` only and set `asserts` to null/absent. **Never** flatten OR groups into `asserts` (would silently AND on older runtimes).

### Validator & ProblemDetail (OR-02)
- **D-04:** Reuse `BranchConfigValidator.MAX_ASSERTS = 32` as **total** assert-row cap across all groups. Cap **max groups = 8**. Reject empty `assertGroups` list, empty inner groups, blank path / null op / missing EQ|CONTAINS|REGEX value with the same per-assert rules as Phase 13.
- **D-05:** ProblemDetail `errors[].path` must point into the failing group and row, e.g. `responses[0].bodyRule.assertGroups[1][0].path` (or equivalent dotted/indexed form consistent with existing validator pointers). Flat `asserts[i].…` paths remain valid for single-group saves.

### Engine evaluation (OR-01)
- **D-06:** Evaluate groups left-to-right with **short-circuit OR** (first fully-matching group wins). Within a group, keep existing AND soft-miss semantics (non-JSON / bad path / type mismatch → that group fails, try next). Empty group at runtime → that group fails (validator should have rejected empty groups on save).
- **D-07:** Op matrix unchanged from Phase 13 (EXISTS…REGEX). No new operators. Query/Header matchers stay AND-only.

### Attribution (OR-04)
- **D-08:** Extend `AttributionBuilder.summarizeBodyRule` for grouped JSON_ASSERT: join path+op within a group with ` && `, join groups with ` || `, prefix still `body json_assert …`. Example: `body json_assert $.a EQ || $.b EXISTS && $.c NOT_EMPTY`. Flat asserts keep current `&&`-only form.
- **D-09:** Attribution must **not** change Query/Header summary language to imply OR. Try-match reuses the same builder — no parallel React string builder; no AttributionPayload schema break required.

### MatchingRuleFields UI & help (OR-03)
- **D-10:** Body path-assert tier gains **assert group** chrome: add/remove groups and rows (Ant Design `Form.List` nested). Visible Chinese labels / help state **组内且、组间或**. Summaries show OR between groups (align `matchSummaries` with attribution vocabulary).
- **D-11:** Load mapping: if `assertGroups` present → form groups; else wrap flat `asserts` as a single group. Update `matchingHelp` so path-assert copy no longer claims “多条仅为且” without 组间或. Legacy JSON_PATH → NOT_EMPTY convert path unchanged.
- **D-12:** Query/Header MatchingRuleFields behavior unchanged (still AND lists). Zero new npm deps.

### IMEX & compatibility (OR-05)
- **D-13:** Keep **schemaVersion 1**. Round-trip IT must cover packages with `assertGroups` (and flat `asserts` still). Update `docs/imex-compatibility.md`: (1) current runtime rejects empty/invalid groups fail-loud via validator; (2) operators must not import multi-group packages into pre-OR runtimes — older Jackson `ignoreUnknown` can **strip** `assertGroups` while keeping `type: JSON_ASSERT`, which is unsafe; document as operator contract (same risk class as additive fields), and ensure this runtime never silently accepts malformed group shapes.
- **D-14:** OpenAPI import still does **not** emit JSON_ASSERT / assertGroups drafts (MATCH-F05 deferred).

### Testing & delivery order
- **D-15:** Recommended wave: (1) `BodyMatcher` + unit matrix for OR, (2) validator + ProblemDetail pointers, (3) AttributionBuilder, (4) MatchingRuleFields + help/summaries Vitest, (5) IMEX round-trip IT + docs. Prefer existing `--maxWorkers=1 --pool=threads` Vitest host pattern; MockMvc/IT for admin validation; extend BodyMatcherTest.
- **D-16:** Zero new Maven/npm dependencies.

### Claude's Discretion
- Exact Chinese microcopy for “添加 OR 组” / group card titles as long as 组内且、组间或 appears in help or visible chrome.
- Whether to introduce a thin `AssertGroup` Java type alias vs raw `List<List<BodyAssert>>` for readability — prefer minimal domain churn unless pointers/docs need a named type.
- Whether try-match Vitest needs an extra OR fixture beyond AttributionBuilder unit coverage (add if cheap; not a blocker if builder tests cover the string).
- Exact group-cap error message wording.

### Auto-selection log
```
[--auto] Selected all gray areas: Wire shape & precedence, Validator caps & ProblemDetail, Engine OR evaluation, Attribution narrative, MatchingRuleFields UI/help, IMEX fail-loud story.
[auto] Wire shape — Q: assertGroups model & save policy? → Selected: "Additive List<List<BodyAssert>> assertGroups; groups win over asserts; single group → flat asserts; multi → assertGroups only; never flatten OR into asserts" (recommended — research Pattern 2 + silent-AND pitfall)
[auto] Validator — Q: Caps and pointers? → Selected: "8 groups / 32 total asserts; reject empty groups; ProblemDetail into assertGroups[g][i].field" (recommended)
[auto] Engine — Q: Eval strategy? → Selected: "Short-circuit OR left-to-right; AND within; soft-miss per group; ops unchanged; Q/H stay AND" (recommended)
[auto] Attribution — Q: Summary form? → Selected: "&& within group, || between groups; Q/H unchanged; reuse AttributionBuilder for try-match" (recommended — OR-04)
[auto] UI — Q: Editor & help? → Selected: "Nested Form.List groups; 组内且、组间或; load wrap flat→one group; update matchingHelp/summaries" (recommended — OR-03)
[auto] IMEX — Q: Fail-loud vs silent strip? → Selected: "schemaVersion 1 + round-trip IT; docs operator contract against pre-OR import; this runtime fail-loud on invalid groups; no OAS drafts" (recommended — OR-05)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.2 Matching Studio; OR across assert groups (MATCH-F03); delivery order IA → try-match → OR
- `.planning/REQUIREMENTS.md` — OR-01..OR-05; MATCH-F07 boolean AST deferred; Query/Header OR explicitly out
- `.planning/ROADMAP.md` — Phase 19 goal + five success criteria
- `.planning/STATE.md` — Phase 19 current; deferred MATCH-F04/F05/F06

### Research (W3)
- `.planning/research/SUMMARY.md` — W3 / Phase 19 deliverables; OR collides with “lists are AND” mitigation
- `.planning/research/ARCHITECTURE.md` — Pattern 2 OR-of-AND wire model; validator caps; attribution; wave sequencing
- `.planning/research/PITFALLS.md` — Pitfall OR mental-model collision; empty groups; IMEX unknown-field strip; attribution short-circuit
- `.planning/research/STACK.md` — zero new deps; BodyMatcher + assertGroups fold

### Prior phase context
- `.planning/milestones/v2.1-phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — flat asserts AND, op matrix, MAX_ASSERTS, ProblemDetail assert pointers, attribution `&&` form
- `.planning/phases/18-try-match-dry-run/18-CONTEXT.md` — AttributionPayload reuse; Phase 19 extends attribution strings only
- `.planning/phases/17-matching-studio-drawer-ia/17-CONTEXT.md` — MatchingRuleFields under 匹配 tab; compose not rewrite IA

### Compatibility docs
- `docs/imex-compatibility.md` — schemaVersion 1 additive contract; must extend for assertGroups / operator fail-loud guidance

### Code (integration points)
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyRule` / `BodyAssert` records
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — `jsonAssert` AND-fold to extend
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — `MAX_ASSERTS = 32`
- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — `summarizeBodyRule`
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — body assert Form.List + mappers
- `mock-board-ui/src/matching/matchingHelp.ts` — path-assert “多条为且” copy to update
- `mock-board-ui/src/matching/matchSummaries.ts` — body assert summary joiners

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `BodyMatcher.jsonAssert` — today AND-folds `rule.asserts()`; extend with assertGroups OR branch without changing op `evalOne`
- `BranchConfigValidator` — already validates flat asserts + MAX_ASSERTS; extend for groups / pointers
- `AttributionBuilder.summarizeBodyRule` — stable `body json_assert … && …` string; extend for `||`
- `MatchingRuleFields` path_assert tier + `buildBodyRule` / `bodyRuleToForm` — nest Form.List for groups
- Try-match / call logs already consume AttributionPayload — OR summaries flow through automatically once builder updates

### Established Patterns
- Additive BodyRule fields; schemaVersion 1; ProblemDetail `errors[]` with indexed paths
- Soft runtime miss (never 500) for body match failures
- Chinese UI copy + Vitest RTL; MockMvc/failsafe for admin validation
- Help/tooltips keyed to BodyMatcherTest op matrix (Phase 14 lock — do not drift ops)

### Integration Points
- Save path: MatchingRuleFields → EndpointDrawer mapper → BranchConfigValidator → JPA JSON → RouteRegistry.rebuild → BodyMatcher
- Attribution path: BodyMatcher hit → AttributionBuilder → request_log + try-match response
- IMEX: ImportExportService already runs BranchConfigValidator — group validation piggybacks

</code_context>

<specifics>
## Specific Ideas

- Locked help vocabulary: **组内且、组间或**
- Attribution joiners: ` && ` within group, ` || ` between groups
- Single-group save stays flat `asserts[]` for v2.1 wire identity
- Multi-group must not dual-write flattened rows into `asserts` (silent AND hazard)
- Max **8** groups / **32** total assert rows

</specifics>

<deferred>
## Deferred Ideas

- Full boolean AST / nested OR-AND beyond group list → MATCH-F07 Future
- Query/Header list OR → explicitly out of v2.2 / REQUIREMENTS
- Multipart / non-JSON → MATCH-F04
- OAS → JSON_ASSERT drafts → MATCH-F05
- Panel live send → MATCH-F06
- schemaVersion bump for stricter cross-version enforcement → only if later milestone requires it

</deferred>

---

*Phase: 19-OR assert groups*
*Context gathered: 2026-08-03*
