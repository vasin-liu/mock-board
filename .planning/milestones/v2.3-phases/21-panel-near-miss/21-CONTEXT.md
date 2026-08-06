# Phase 21: Panel Near-Miss - Context

**Gathered:** 2026-08-05
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from v2.3 research + NEAR-01..04 + Phase 18/19/20 locks)

<domain>
## Phase Boundary

Deliver **panel-only near-miss diagnostics** on Try Match evaluate: after computing the boolean winner via existing `matchContext` / `BranchSelector`, rank non-winning enabled non-default branches with Chinese-readable failed query/header/body (incl. OR-group) summaries — **without** changing live winners, writing call logs, or injecting near-miss into mock-plane 404 bodies.

**In scope:** NEAR-01, NEAR-02, NEAR-03, NEAR-04 — `NearMissDiagnostics` + matcher diagnose helpers (`BodyMatcher` / Query / Header) beside boolean `matches()`; enrich `TryMatchResponse.nearMisses[]`; server-enforced candidate budget (K=5); TryMatchPanel list UI + Chinese copy (组内且 / 组间或); unit/service/Vitest; winner-selection golden tests unchanged.

**Out of scope:** Confirmed live send (LIVE-* → Phase 22); MATCH-F08-LOG / near-miss on call-log detail; near-miss in mock 404 bodies (NEAR-F01); WireMock-style distance inside `BranchSelector`; Flyway/schema for near-miss; new Maven/npm deps; snapshot capture changes (Phase 20 done).

</domain>

<decisions>
## Implementation Decisions

### When & where near-miss runs (NEAR-01, NEAR-03, NEAR-04)
- **D-01:** Compute near-miss **only** inside `TryMatchService.evaluate` (admin evaluate path). **Never** on `MockDispatchFilter` / mock-plane hot path. **Never** enqueue into `RequestLog` / attribution JSON. **Never** inject into 404 response bodies.
- **D-02:** Always attach capped `nearMisses[]` on evaluate responses for both **miss and hit** (runner-ups on hit answer “why didn’t VIP win?”). No separate client `includeNearMisses` flag required for v2.3 MVP — evaluate always returns diagnostics within budget (ARCHITECTURE Pattern 2). Debounce remains client-side (explicit 运行试匹配 only; no per-keystroke).
- **D-03:** Winner selection stays **boolean** `RoutingTable.matchContext` → `BranchSelector.select` unchanged. Near-miss ranking is **UI/diagnostic only** — never overrides `BRANCH_ORDER` / live winners. Golden: mutate one failing assert → pass ⇒ that branch becomes boolean winner; near-miss helper must not alter that.

### Ranking & budget (NEAR-01)
- **D-04:** Server-enforced candidate cap **K = 5**. Candidates = enabled, non-default, non-winning branches on the **same scoped** endpoint/table used for evaluate (draft ephemeral or endpoint scope — Phase 18 D-04/D-05).
- **D-05:** Diagnostic distance (panel sort only):
  ```
  distance = failedQueryRules + failedHeaderRules + failedBodyCost
           − ε * BranchScorer.specificityScore(branch)
  sort ascending distance, then BRANCH_ORDER
  ```
  Body cost: for `JSON_ASSERT` use failed-assert count in the **best** (fewest-failure) OR group; other body rule types count as 1 on fail. Document that distance is **not** an engine match score.

### Diagnose APIs & Chinese summaries (NEAR-02)
- **D-06:** Add additive diagnose helpers beside boolean matchers — e.g. `BodyMatcher.diagnoseJsonAssert(...)` returning structured `FailedAssertDetail` (groupIndex, path, op, expected, actual). Query/Header expose `failedRules(...)` reusing the same compile artifacts as `matches()`. **Do not** duplicate eval logic that can drift.
- **D-07:** OR-group copy: report best-group failures; include Chinese semantics **组内且 / 组间或** (e.g. “组间或：最接近的一组仍失败 …”). Server builds structured DTO; React only renders — no parallel React string builder for assertions.
- **D-08:** Response shape (additive on existing try-match JSON): `nearMisses: [{ endpointId, branchId, branchName?, branchListIndex, distance, failedQuery[], failedHeader[], failedBody[] }]`. Keep existing `attribution` for the winner/miss narrative.

### TryMatchPanel UI
- **D-09:** On evaluate result, render a near-miss section (Ant Design List/Collapse) when `nearMisses.length > 0`. Show branch label + failed dimension summaries in Chinese. Do **not** style near-miss as a “send” or primary CTA. Keep evaluate-only title/CTA from Phase 18. CallLogsPage must **not** render near-miss.
- **D-10:** Zero new npm/Maven dependencies. Vitest covers list render + copy presence; service/unit tests cover ranking budget and diagnose/boolean parity.

### Testing
- **D-11:** Required: `BranchSelector` / winner golden unchanged; near-miss unit tests for K-cap + ranking; diagnose vs boolean parity for JSON_ASSERT (incl. OR groups); TryMatchService returns nearMisses without writing logs; Vitest panel list. Prefer JDK 21 + scoped failsafe (skip frontend package) patterns from Phase 20.

### Claude's Discretion
- Exact Chinese microcopy for section title / empty near-miss (when none within budget).
- Whether `failedBody` is always structured objects vs string summaries for non-assert body types.
- ε value for specificity tie-break (keep tiny and documented).
- Optional `warnings[]` if diagnose partially unavailable (e.g. truncated body).

### Auto-selection log
```
[--auto] Selected all gray areas: Evaluate trigger scope, Ranking & K budget, Diagnose/Chinese OR copy, Panel UI surface.
[auto] Trigger — Q: Always vs miss-only vs flag? → Selected: "Always on evaluate (hit+miss), panel-only, never dispatch/logs/404" (recommended — ARCHITECTURE Pattern 2 + NEAR-03/04)
[auto] Ranking — Q: Formula & budget? → Selected: "Failed-rule distance − ε specificity; K=5; BRANCH_ORDER tie-break; diagnostic only" (recommended)
[auto] Diagnose — Q: API & OR copy? → Selected: "Additive diagnose helpers beside matches(); best OR group; 组内且/组间或; structured DTO" (recommended — NEAR-02)
[auto] UI — Q: Panel presentation? → Selected: "TryMatchPanel list of nearMisses; no Call Logs; no live-send chrome" (recommended — NEAR-01/03)
```

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / roadmap
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth; panel near-miss
- `.planning/REQUIREMENTS.md` — NEAR-01..NEAR-04; MATCH-F08-LOG / NEAR-F01 deferred
- `.planning/ROADMAP.md` — Phase 21 goal + four success criteria
- `.planning/STATE.md` — Phase 20 complete; Phase 21 next

### Research (v2.3)
- `.planning/research/SUMMARY.md` — Phase 21 deliverables; panel-only; diagnose beside boolean
- `.planning/research/ARCHITECTURE.md` — Pattern 2 near-miss; ranking; response JSON sketch; K=5
- `.planning/research/FEATURES.md` — MATCH-F08 table stakes; anti-feature log near-miss
- `.planning/research/PITFALLS.md` — Pitfall WireMock distance fork; budget; panel-only scope
- `.planning/research/STACK.md` — zero new deps

### Prior phase context
- `.planning/phases/20-request-snapshot/20-CONTEXT.md` / `20-VERIFICATION.md` — snapshot fixtures available; evaluate still dry-run
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-CONTEXT.md` — evaluate-only; draft-first; AttributionPayload reuse
- `.planning/milestones/v2.2-phases/19-or-assert-groups/19-CONTEXT.md` — OR assertGroups; AttributionBuilder `||` / `&&`; 组内且/组间或

### Code
- `src/main/java/com/mockboard/admin/TryMatchService.java` — evaluate orchestration
- `src/main/java/com/mockboard/admin/dto/TryMatchResponse.java` — extend nearMisses
- `src/main/java/com/mockboard/engine/matching/BranchSelector.java` — **must not change winner semantics**
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — diagnose additive
- `src/main/java/com/mockboard/engine/routing/RoutingTable.java` — matchContext
- `mock-board-ui/src/components/TryMatchPanel.tsx` — near-miss list UI
- `mock-board-ui/src/api/tryMatch.ts` — client types
- `.cursor/rules/automated-testing.mdc`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `TryMatchService.evaluate` + `TryMatchResponse` / AttributionPayload — additive `nearMisses` field
- `BodyMatcher` / Query / Header boolean matchers — add diagnose without changing `matches()`
- `BranchScorer.specificityScore` / `BRANCH_ORDER` — for diagnostic tie-break only
- Phase 19 OR attribution vocabulary — reuse for Chinese near-miss copy
- `TryMatchPanel` result region — mount near-miss list below hit/miss attribution

### Established Patterns
- Evaluate-only: no dispatch, no log writes (Phase 18 D-02) — near-miss must preserve this
- Dual-plane: diagnostics are admin CPU cost only
- Structured server DTOs; React renders (no client-side assert eval)

### Integration Points
- After `matchContext` in `TryMatchService`, call `NearMissDiagnostics` on scoped endpoint branches
- Panel reads `response.nearMisses`; Call Logs unchanged
- Phase 22 live send may later show near-miss on evaluate result only — not this phase

</code_context>

<specifics>
## Specific Ideas

- Locked: panel-only; K=5; never change `BranchSelector` winners; Chinese 组内且/组间或.
- ARCHITECTURE: always return capped nearMisses on hit and miss.
- Anti-pattern: WireMock distance inside winner selection — never.

</specifics>

<deferred>
## Deferred Ideas

- MATCH-F08-LOG near-miss on call-log detail
- NEAR-F01 always-on near-miss in mock 404 bodies
- Confirmed live send (Phase 22)
- Client `includeNearMisses` opt-out flag (not needed if always-on evaluate is cheap with K=5)
- WireMock-style continuous distance APIs

</deferred>

---

*Phase: 21-Panel Near-Miss*
*Context gathered: 2026-08-05*
