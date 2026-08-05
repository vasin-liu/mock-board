# Phase 21: Panel Near-Miss - Research

**Researched:** 2026-08-05
**Domain:** Evaluate-path near-miss diagnostics (MATCH-F08 / NEAR-01..04) on shipped Try Match
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
#### When & where near-miss runs (NEAR-01, NEAR-03, NEAR-04)
- **D-01:** Compute near-miss **only** inside `TryMatchService.evaluate` (admin evaluate path). **Never** on `MockDispatchFilter` / mock-plane hot path. **Never** enqueue into `RequestLog` / attribution JSON. **Never** inject into 404 response bodies.
- **D-02:** Always attach capped `nearMisses[]` on evaluate responses for both **miss and hit** (runner-ups on hit answer “why didn’t VIP win?”). No separate client `includeNearMisses` flag required for v2.3 MVP — evaluate always returns diagnostics within budget (ARCHITECTURE Pattern 2). Debounce remains client-side (explicit 运行试匹配 only; no per-keystroke).
- **D-03:** Winner selection stays **boolean** `RoutingTable.matchContext` → `BranchSelector.select` unchanged. Near-miss ranking is **UI/diagnostic only** — never overrides `BRANCH_ORDER` / live winners. Golden: mutate one failing assert → pass ⇒ that branch becomes boolean winner; near-miss helper must not alter that.

#### Ranking & budget (NEAR-01)
- **D-04:** Server-enforced candidate cap **K = 5**. Candidates = enabled, non-default, non-winning branches on the **same scoped** endpoint/table used for evaluate (draft ephemeral or endpoint scope — Phase 18 D-04/D-05).
- **D-05:** Diagnostic distance (panel sort only):
  ```
  distance = failedQueryRules + failedHeaderRules + failedBodyCost
           − ε * BranchScorer.specificityScore(branch)
  sort ascending distance, then BRANCH_ORDER
  ```
  Body cost: for `JSON_ASSERT` use failed-assert count in the **best** (fewest-failure) OR group; other body rule types count as 1 on fail. Document that distance is **not** an engine match score.

#### Diagnose APIs & Chinese summaries (NEAR-02)
- **D-06:** Add additive diagnose helpers beside boolean matchers — e.g. `BodyMatcher.diagnoseJsonAssert(...)` returning structured `FailedAssertDetail` (groupIndex, path, op, expected, actual). Query/Header expose `failedRules(...)` reusing the same compile artifacts as `matches()`. **Do not** duplicate eval logic that can drift.
- **D-07:** OR-group copy: report best-group failures; include Chinese semantics **组内且 / 组间或** (e.g. “组间或：最接近的一组仍失败 …”). Server builds structured DTO; React only renders — no parallel React string builder for assertions.
- **D-08:** Response shape (additive on existing try-match JSON): `nearMisses: [{ endpointId, branchId, branchName?, branchListIndex, distance, failedQuery[], failedHeader[], failedBody[] }]`. Keep existing `attribution` for the winner/miss narrative.

#### TryMatchPanel UI
- **D-09:** On evaluate result, render a near-miss section (Ant Design List/Collapse) when `nearMisses.length > 0`. Show branch label + failed dimension summaries in Chinese. Do **not** style near-miss as a “send” or primary CTA. Keep evaluate-only title/CTA from Phase 18. CallLogsPage must **not** render near-miss.
- **D-10:** Zero new npm/Maven dependencies. Vitest covers list render + copy presence; service/unit tests cover ranking budget and diagnose/boolean parity.

#### Testing
- **D-11:** Required: `BranchSelector` / winner golden unchanged; near-miss unit tests for K-cap + ranking; diagnose vs boolean parity for JSON_ASSERT (incl. OR groups); TryMatchService returns nearMisses without writing logs; Vitest panel list. Prefer JDK 21 + scoped failsafe (skip frontend package) patterns from Phase 20.

### Claude's Discretion
- Exact Chinese microcopy for section title / empty near-miss (when none within budget).
- Whether `failedBody` is always structured objects vs string summaries for non-assert body types.
- ε value for specificity tie-break (keep tiny and documented).
- Optional `warnings[]` if diagnose partially unavailable (e.g. truncated body).

### Deferred Ideas (OUT OF SCOPE)
- MATCH-F08-LOG near-miss on call-log detail
- NEAR-F01 always-on near-miss in mock 404 bodies
- Confirmed live send (Phase 22)
- Client `includeNearMisses` opt-out flag (not needed if always-on evaluate is cheap with K=5)
- WireMock-style continuous distance APIs
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| NEAR-01 | On Try Match evaluate (miss or when multiple candidates matter), the panel lists near-miss branches within a server-enforced candidate budget | `NearMissDiagnostics` after boolean winner; K=5; distance formula D-05; always attach on hit+miss |
| NEAR-02 | Each near-miss entry shows failed assert/rule summaries in Chinese-readable form, including OR-group (组内且 / 组间或) semantics | Additive `diagnoseJsonAssert` / `failedRules`; best OR group; server Chinese copy; React renders only |
| NEAR-03 | Near-miss diagnostics appear only in the Try Match panel response — not persisted on call logs and not injected into mock-plane 404 bodies | Evaluate-only seam; no Flyway; no `RequestLogWriter`; no `MockDispatchFilter` changes |
| NEAR-04 | Near-miss ranking/diagnostics never change which branch wins live matching | `BranchSelector.select` / `RoutingTable.matchContext` untouched; golden mutate-assert→pass |
</phase_requirements>

## Project Constraints (from .cursor/rules/)

| Directive | Implication for Phase 21 |
|-----------|--------------------------|
| All new features / UI behavior need automated tests in the same change | Near-miss ranking, diagnose parity, service no-log, Vitest list/copy — all required (aligns D-11) |
| Backend: JUnit `*Test.java`; integration `*IT.java` via failsafe | Prefer unit/service tests for near-miss; MockMvc IT optional for DTO JSON shape |
| Frontend: Vitest + RTL for components; Playwright for user journeys | Vitest on `TryMatchPanel` mandatory; Playwright optional (panel-only, no new journey critical path) |
| Not required: pure visual style/layout | Skip pixel/color checks; human UI-SPEC if any |
| Still required: interactive behavior (submit, validation, API errors, list refresh) | Evaluate → near-miss list appears; empty list hidden |
| Do not mark complete without passing tests; bugs need regression tests | Phase gate = scoped surefire + Vitest green |

## Summary

Phase 21 adds **panel-only near-miss diagnostics** on the existing evaluate-only try-match path. After `RoutingTable.matchContext` / `BranchSelector` compute the boolean winner (unchanged), a new `NearMissDiagnostics` walk ranks up to **K=5** enabled non-default non-winning branches on the Stage-1-matched endpoint within the scoped table, attaching `TryMatchResponse.nearMisses[]` with failed query/header/body summaries. Chinese OR semantics (**组内且 / 组间或**) are built on the server beside Phase 19 attribution vocabulary; React only renders.

This is **application-code only** — zero new Maven/npm deps, no Flyway, no call-log or 404 pollution. Inspiration is MockServer-style per-field diffs ranked by fewest failures, **not** WireMock continuous distance on the hot path (which historically blocks early exit). Critical seam: `matchContext` returning `Optional.empty()` discards Stage-1 endpoint identity on branch miss — diagnostics must **re-run Stage-1 path/method filter** independently rather than changing winner APIs.

**Primary recommendation:** Implement `NearMissDiagnostics.analyze(scopedEndpoints, request, winnerBranchId?)` called only from `TryMatchService.evaluate`; add package-private-shared `evalOne` reuse via additive diagnose helpers on `BodyMatcher` / `QueryMatcher` / `HeaderMatcher`; extend DTOs + `TryMatchPanel` List/Collapse; leave `BranchSelector` byte-identical for winner semantics.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Boolean winner selection | API / Backend (engine) | — | Already owned by `RoutingTable` + `BranchSelector`; must stay sole authority (NEAR-04) |
| Near-miss ranking + K budget | API / Backend | — | Server-enforced; admin CPU only; never mock plane |
| Failed rule / assert diagnose | API / Backend (matchers) | — | Engine is source of truth; avoid client JsonPath |
| Chinese OR / dimension copy | API / Backend (DTO builders) | Browser renders | D-07: no parallel React string builder |
| Try Match evaluate orchestration | API / Backend | — | `TryMatchService` only entry (D-01) |
| Near-miss list UI | Browser / Client | — | `TryMatchPanel` Ant Design List/Collapse |
| Call log / 404 bodies | — (explicit non-owner) | — | NEAR-03 / deferred MATCH-F08-LOG / NEAR-F01 |
| Persistence / Flyway | — | — | No schema for near-miss |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK 21 + Spring Boot 4.1 | project-locked | Admin evaluate API | Existing stack; no change [VERIFIED: `pom.xml` java.version / Phase 20] |
| First-party matchers (`BodyMatcher`, `QueryMatcher`, `HeaderMatcher`, `BranchScorer`) | in-app | Diagnose beside `matches()` | Zero-deps; shared `evalOne` prevents drift [VERIFIED: codebase] |
| `TryMatchService` / `TryMatchResponse` | in-app | Attach `nearMisses[]` | Additive DTO; evaluate-only contract preserved [VERIFIED: codebase] |
| Ant Design List / Collapse | 6.4.x (locked UI) | Near-miss section | Already in `package.json`; D-09 [VERIFIED: `mock-board-ui/package.json`] |
| JUnit Jupiter + MockMvc + Vitest | BOM / Vitest 4.x | Parity, K-cap, panel render | Automated-testing rule + D-11 [VERIFIED: pom + package.json] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Jayway JsonPath 3.0.0 | existing | Same paths as boolean `JSON_ASSERT` | Inside diagnose helpers only — already on classpath |
| Jackson 3 (`tools.jackson`) | Boot BOM | Serialize near-miss DTOs | Existing try-match JSON |
| React 19 + Vite 8 | locked | Panel types + Vitest | Extend `tryMatch.ts` / `TryMatchPanel.tsx` |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| First-party diagnose | Embed WireMock near-miss / MockServer `debugMismatch` | Forbidden by PROJECT; forks data model [CITED: `.planning/research/STACK.md`] |
| Continuous distance in `BranchSelector` | WireMock `MatchResult.distance` | Semantic fork + no early exit — **never** [CITED: github.com/wiremock/wiremock/issues/1817] |
| Client-side assert summarizer | Server DTO | Drifts from Attribution / OR vocabulary (Pitfall 12) |
| `includeNearMisses` flag | Always-on K=5 | Locked D-02; flag deferred |

**Installation:** none — zero new packages (D-10).

**Version verification:** Baseline already locked; no registry installs this phase. Confirmed host has `zulu-jdk21.0.9` (PATH default remains Java 8 — see Environment).

## Package Legitimacy Audit

> **No external packages installed this phase** (D-10 / STACK zero-new-deps).

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No new installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```text
[TryMatchPanel] --POST /api/endpoints/try-match--> [TryMatchController]
                                                        |
                                                        v
                                              [TryMatchService.evaluate]
                                                     /          \
                                                    /            \
                                     build MatchRequest     resolve ScopedTable
                                                    \            /
                                                     \          /
                                                      v        v
                                              RoutingTable.matchContext
                                              (Stage-1 path+method → Stage-2 BranchSelector)
                                                        |
                                          +-------------+-------------+
                                          | boolean winner / miss     |
                                          | BranchSelector UNCHANGED  |
                                          +-------------+-------------+
                                                        |
                                                        v
                                         NearMissDiagnostics.analyze
                                         (re-run Stage-1 filter → candidates)
                                         Query/Header/Body diagnose helpers
                                         distance sort → cap K=5
                                                        |
                                                        v
                                         TryMatchResponse{ attribution, nearMisses[] }
                                                        |
                                                        v
                                         TryMatchPanel List/Collapse (if length>0)

MockDispatchFilter / RequestLogWriter / 404 JSON ──X── never called for near-miss
```

### Recommended Project Structure

```text
src/main/java/com/mockboard/
├── admin/
│   ├── TryMatchService.java              # MOD — call NearMissDiagnostics; fill nearMisses
│   └── dto/
│       ├── TryMatchResponse.java         # MOD — nearMisses field
│       ├── NearMissCandidate.java        # NEW — panel DTO
│       └── FailedAssertDetail.java       # NEW — structured body failure (or nested records)
├── engine/matching/
│   ├── BodyMatcher.java                  # MOD — diagnoseJsonAssert (+ shared eval)
│   ├── QueryMatcher.java                 # MOD — failedRules(...)
│   ├── HeaderMatcher.java                # MOD — failedRules(...)
│   ├── BranchSelector.java               # UNCHANGED winner path
│   ├── BranchScorer.java                 # READ — specificityScore / BRANCH_ORDER
│   └── NearMissDiagnostics.java          # NEW — rank + assemble
mock-board-ui/src/
├── api/tryMatch.ts                       # MOD — NearMiss types
└── components/TryMatchPanel.tsx          # MOD — near-miss section
```

### Pattern 1: Evaluate-path diagnostic projection (locked)

**What:** After boolean match, project non-winners into ranked diagnostics.  
**When to use:** Only `TryMatchService.evaluate`.  
**Example:**

```java
// Source: .planning/research/ARCHITECTURE.md Pattern 2 + in-repo TryMatchService
Optional<MatchContext> hit = scoped.table().matchContext(matchRequest);
String winnerId = hit.map(ctx -> ctx.branch().branchId()).orElse(null);
List<NearMissCandidate> nearMisses =
        NearMissDiagnostics.analyze(
                scoped.table().endpoints(),
                matchRequest,
                winnerId,
                objectMapper,
                K /* 5 */,
                EPS /* 0.001 */);
return new TryMatchResponse(..., attribution, warnings, nearMisses);
```

### Pattern 2: Shared eval — diagnose collects, matches short-circuits

**What:** Keep `matches()` fail-fast; diagnose walks full rule/assert sets using the **same** `evalOne` / `matchesRule` predicates.  
**When to use:** All matcher diagnose APIs (D-06).  
**Anti-drift:** Extract package-private or private helpers called by both paths; parity tests assert `!matches ⇒ diagnose non-empty` and `matches ⇒ diagnose empty` for JSON_ASSERT (incl. OR).

### Pattern 3: Stage-1 re-filter for candidates

**What:** `RoutingTable.matchContext` does `.flatMap(BranchSelector.select)` — when all non-defaults fail and no default exists, the Optional is empty and **Stage-1 endpoint is lost**. [VERIFIED: `RoutingTable.java` L46–64]  
**When to use:** Always inside `NearMissDiagnostics` — independently filter endpoints with the same `MatchScorer` + `PathMatcher` rules, take the Stage-1 winner endpoint (same `winnerOrder`), then diagnose its enabled non-default branches excluding `winnerId`.  
**Do not:** Change `matchContext` return type this phase unless needed; prefer diagnostics-local Stage-1.

### Anti-Patterns to Avoid

- **WireMock distance inside `BranchSelector`:** forks live winners; kills short-circuit [CITED: wiremock#1817]
- **Persist nearMisses on `request_log` / CallLogsPage:** deferred MATCH-F08-LOG
- **React-built assert Chinese strings:** Pitfall 12 / D-07
- **Per-keystroke recompute:** debounce = explicit 运行试匹配 only
- **Styling near-miss as send/primary CTA:** Phase 22 territory; keep evaluate chrome

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Continuous match distance engine | Custom WireMock-like scorer | Failed-rule count − ε specificity | Diagnostic-only; winners stay boolean |
| Client JsonPath for failures | npm JsonPath | `BodyMatcher.diagnoseJsonAssert` | Engine truth; Jackson 3 aligned |
| Ranking library | npm/Maven ranker | First-party sort + K=5 | Domain-specific dims |
| Parallel Chinese templates in UI | React formatters for asserts | Server DTO fields / summary strings | Attribution parity |
| Second dispatcher for diagnose | Copy of BranchSelector | Diagnose helpers + diagnostics class | Drift risk |

**Key insight:** MockServer separates fail-fast matching from full mismatch diagnostics (`matchersFailFast` vs `debugMismatch`). Mirror that split: boolean short-circuit for winners, budgeted diagnose for the panel. [CITED: mock-server.com/mock_server/troubleshooting_matching.html]

## Common Pitfalls

### Pitfall 1: Ranking forks winner semantics
**What goes wrong:** Distance influences which branch “should” win; panel #1 ≠ dry-run winner after fixing one assert.  
**Why:** Copying WireMock distance into Stage-2.  
**How to avoid:** Never call diagnostics from `BranchSelector`; golden test mutate fail→pass.  
**Warning signs:** `DistanceScorer` imported by selector; BRANCH_ORDER tests changed.

### Pitfall 2: Unbounded diagnose cost
**What goes wrong:** Every branch × every OR group × every assert on each evaluate freezes the drawer.  
**Why:** Desire for “complete” diffs.  
**How to avoid:** K=5; Stage-1 single endpoint; best OR group only for body cost; existing body max-bytes.  
**Warning signs:** Try-match >1s with 10+ branches.

### Pitfall 3: Boolean/diagnose drift
**What goes wrong:** `matches()` true but diagnose lists failures (or inverse).  
**Why:** Duplicated eval.  
**How to avoid:** Shared `evalOne` / `matchesRule`; parity unit tests.  
**Warning signs:** Separate copy-paste of EQ/REGEX logic.

### Pitfall 4: Lost Stage-1 endpoint on miss
**What goes wrong:** `nearMisses` always empty on NO_MATCH even when path matched an endpoint with failing branches.  
**Why:** `matchContext` empties when `BranchSelector` finds no branch.  
**How to avoid:** Diagnostics re-run Stage-1; unit-test this miss shape.  
**Warning signs:** Service returns empty nearMisses whenever `matched=false`.

### Pitfall 5: Log / 404 / Call Logs leakage
**What goes wrong:** Near-miss written to attribution JSONB or shown on CallLogsPage.  
**Why:** “We already computed it.”  
**How to avoid:** Hard gate — try-match response only; no Flyway; no CallLogsPage edits.  
**Warning signs:** PRs touching `RequestLogWriter` or CallLogsPage for near-miss.

### Pitfall 6: UX confuses near-miss with send
**What goes wrong:** Primary CTA becomes「发送」; near-miss looks actionable for live.  
**How to avoid:** Secondary List/Collapse; Phase 18 evaluate title/CTA unchanged (D-09).

## Code Examples

### Diagnose JSON_ASSERT (best OR group)

```java
// Source: ARCHITECTURE Pattern 2 + BodyMatcher.jsonAssert structure [VERIFIED: BodyMatcher.java]
// Pseudocode for planner — implement by reusing evalOne, not reimplementing ops.
static List<FailedAssertDetail> diagnoseJsonAssert(
        MockConfig.BodyRule rule, BodySnapshot snap, ObjectMapper om) {
    List<List<MockConfig.BodyAssert>> groups = rule.assertGroups();
    if (groups != null && !groups.isEmpty()) {
        List<FailedAssertDetail> best = null;
        int bestIdx = -1;
        for (int i = 0; i < groups.size(); i++) {
            List<FailedAssertDetail> fails = collectGroupFailures(i, groups.get(i), snap, om);
            if (best == null || fails.size() < best.size()) {
                best = fails;
                bestIdx = i;
            }
            if (fails.isEmpty()) return List.of(); // would match
        }
        // Attach OR narrative metadata (groupIndex=bestIdx) for Chinese 组间或 copy
        return best;
    }
    return collectFlatFailures(rule.asserts(), snap, om);
}
```

### Distance + K cap

```java
// Source: CONTEXT D-04/D-05 [ASSUMED ε=0.001 — discretion]
double distance =
        failedQuery
        + failedHeader
        + failedBodyCost
        - 0.001d * BranchScorer.specificityScore(branch);
// sort by distance ASC, then BranchScorer.BRANCH_ORDER; limit 5
```

### Discretion recommendations (for planner)

| Topic | Recommendation | Rationale |
|-------|----------------|-----------|
| Section title | 「接近匹配的分支」 | Distinct from winner attribution; not CTA language |
| Empty state | Hide section when `nearMisses.length === 0` | D-09 already; no empty noise |
| `failedBody` shape | Structured objects always: `{ groupIndex?, path?, op?, expected?, actual?, type?, summary?, orSemantics? }` — non-assert types fill `type` + `summary` | One React renderer; OR fields optional |
| ε | `0.001` | Specificity scores are tens–hundreds; ε keeps integer failure counts dominant |
| `warnings[]` | Optional append if JSON_ASSERT diagnose skipped (null/non-JSON body): e.g. 「正文非 JSON，无法展开断言详情」 | Uses existing warnings channel; do not invent new top-level field |

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Hit/miss attribution only (Phase 18) | + capped nearMisses on evaluate | Phase 21 | Explains runner-ups / almost-hits |
| WireMock hot-path distance | Panel diagnostic projection | Explicit anti-pattern | Keeps short-circuit winners |
| MockServer journal + 404 diffs | Panel-only try-match DTO | PROJECT scope | No log pollution |

**Deprecated/outdated:**
- Embedding WireMock `/__admin/near-misses/*` as product API — inspiration only
- Client `includeNearMisses` for MVP — deferred; always-on K=5

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | ε = `0.001` is appropriate for specificity tie-break | Discretion / Code Examples | Ties may feel arbitrary; tune in review — does not affect winners |
| A2 | On Stage-1 miss (no path match), `nearMisses` may be empty | Architecture Pattern 3 | Users on wrong path see no near-miss — acceptable for MVP; cross-endpoint distance deferred |
| A3 | `failedBody` unified structured objects for all body types | Discretion | Slightly richer JSON than string arrays in ARCHITECTURE sketch — still additive |

**If this table is empty:** — not empty; confirm A1–A3 at plan/discuss if needed (CONTEXT already grants discretion).

## Open Questions

1. **Cross-endpoint near-miss when Stage-1 misses?**
   - What we know: D-04 scopes to same table; draft/endpoint usually one endpoint.
   - What's unclear: live scope wrong-path UX.
   - Recommendation: empty list on Stage-1 miss; do not invent path-distance this phase.

2. **Config property `mock.try-match.near-miss-limit`?**
   - What we know: ARCHITECTURE suggests default 5; D-04 locks K=5.
   - What's unclear: whether to hardcode vs `@Value`.
   - Recommendation: `@Value("${mock.try-match.near-miss-limit:5}")` with default 5 — zero new deps; easy ops tweak without client flag.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 | surefire/compile | ✓ installed (`E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9`); ✗ default PATH = 8 | 21.0.9 | Set `JAVA_HOME` / toolchains before `mvn` |
| Maven 3.9+ | tests | ✓ | 3.9.3 | — |
| Node 20.19+ / 22.12+ | Vitest | ✓ | v24.5.0 | — |
| Docker/Testcontainers | optional IT | not required for core near-miss unit path | — | Prefer surefire unit/service; MockMvc on H2 admin if needed |
| New npm/Maven pkgs | — | N/A | — | Forbidden (D-10) |

**Missing dependencies with no fallback:**
- none for product code; agent hosts must use JDK 21 for verify (document in plans like Phase 20).

**Missing dependencies with fallback:**
- Default PATH Java 8 → use explicit `JAVA_HOME=…\zulu-jdk21.0.9`.

Step 2.6: external tools are toolchain only (no new services).

## Validation Architecture

> `workflow.nyquist_validation`: **true** in `.planning/config.json` — section required.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 via `spring-boot-starter-test` (BOM); Vitest ^4.1.9 + RTL |
| Config file | `pom.xml` (surefire `*Test`, failsafe `*IT`); `mock-board-ui/vitest.config.ts` |
| Quick run command | `mvn -q "-Dtest=NearMissDiagnosticsTest,BodyMatcherDiagnoseTest,TryMatchServiceTest,BranchSelectorTest" test` (JDK 21) |
| Full suite command | `mvn -q "-Dtest=NearMissDiagnosticsTest,BodyMatcher*,QueryMatcher*,HeaderMatcher*,BranchSelectorTest,TryMatch*" test` + `npm test --prefix mock-board-ui -- TryMatchPanel` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| NEAR-01 | K=5 cap + distance sort (failed counts − ε specificity, then BRANCH_ORDER) | unit | `mvn -q "-Dtest=NearMissDiagnosticsTest" test` | ❌ Wave 0 |
| NEAR-01 | Evaluate hit+miss both return `nearMisses` (possibly empty) | service | `mvn -q "-Dtest=TryMatchServiceTest" test` | ✅ extend existing |
| NEAR-02 | Best OR-group failures + 组内且/组间或 in DTO/copy fields | unit | `mvn -q "-Dtest=BodyMatcherDiagnoseTest" test` | ❌ Wave 0 |
| NEAR-02 | Panel renders Chinese summaries / list when length>0 | Vitest | `npm test --prefix mock-board-ui -- TryMatchPanel` | ✅ extend `TryMatchPanel.test.tsx` |
| NEAR-03 | Evaluate does not write logs / touch dispatch | service | `TryMatchServiceTest` (no RequestLogWriter beans — already) + assert nearMisses present | ✅ extend |
| NEAR-03 | CallLogsPage does not render near-miss | Vitest / grep gate | Prefer no CallLogsPage edits; optional assert absence | ✅ no change expected |
| NEAR-04 | `BranchSelector` goldens unchanged | unit | `mvn -q "-Dtest=BranchSelectorTest" test` | ✅ must stay green unmodified semantics |
| NEAR-04 | Mutate one failing assert → pass ⇒ boolean winner = former near-miss | unit | `NearMissDiagnosticsTest` golden | ❌ Wave 0 |

### Sampling Rate

- **Per task commit:** scoped surefire for touched classes (`NearMiss*` / `BodyMatcher*` / `TryMatchServiceTest`) under JDK 21
- **Per wave merge:** quick suite above + `npm test --prefix mock-board-ui -- TryMatchPanel`
- **Phase gate:** Full mapped suite green before `/gsd-verify-work`; prefer `-Dfrontend.skip=true` on Maven verify if failsafe used (Phase 20 pattern)

### Wave 0 Gaps

- [ ] `src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java` — K-cap, ranking, Stage-1 miss/hit, golden mutate-assert (NEAR-01/04)
- [ ] `src/test/java/com/mockboard/engine/matching/BodyMatcherDiagnoseTest.java` (or nested in `BodyMatcherTest`) — diagnose/boolean parity + OR best-group (NEAR-02)
- [ ] Extend `TryMatchServiceTest` — `nearMisses` on hit/miss; still no log writer
- [ ] Extend `TryMatchPanel.test.tsx` — list visible with fixture nearMisses; hidden when `[]`; copy includes 组间或/组内且 when provided
- [ ] Optional: `TryMatchApiTest` JSON shape for `nearMisses` — nice-to-have Wave 1+
- [ ] Framework install: none — reuse existing JUnit/Vitest

## Security Domain

> `security_enforcement`: **true** (ASVS level 1).

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|------------------|
| V2 Authentication | no | Team-trust admin plane unchanged |
| V3 Session Management | no | — |
| V4 Access Control | no* | Same admin API authz as try-match (*no new public surface) |
| V5 Input Validation | yes | Existing sample body max-bytes; K-cap bounds CPU; ProblemDetail on invalid scope/sample |
| V6 Cryptography | no | — |

### Known Threat Patterns for try-match diagnose

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Admin CPU DoS via huge branch lists / assert storms | Denial of Service | K=5; Stage-1 single endpoint; body byte cap; explicit Run only |
| Accidental secret amplification into logs | Information Disclosure | Do **not** persist nearMisses; panel response only (same trust as sample paste) |
| SSRF / mock-plane abuse via near-miss | — | N/A this phase (no live send; Phase 22) |
| Semantic confusion (fix wrong branch in prod) | Tampering (indirect) | Diagnostics never alter winners; document distance ≠ engine score |

## Sources

### Primary (HIGH confidence)
- `.planning/phases/21-panel-near-miss/21-CONTEXT.md` — D-01..D-11 locks
- `.planning/REQUIREMENTS.md` — NEAR-01..04; deferred MATCH-F08-LOG / NEAR-F01
- `.planning/ROADMAP.md` — Phase 21 success criteria
- `.planning/research/{SUMMARY,ARCHITECTURE,FEATURES,PITFALLS,STACK}.md` — Pattern 2, pitfalls 3/4/8/12
- In-repo: `TryMatchService.java`, `TryMatchResponse.java`, `BranchSelector.java`, `BodyMatcher.java`, `QueryMatcher.java`, `HeaderMatcher.java`, `BranchScorer.java`, `RoutingTable.java`, `TryMatchPanel.tsx`, `tryMatch.ts`, `AttributionBuilder.java`
- `.cursor/rules/automated-testing.mdc`
- `.planning/config.json` — nyquist_validation + security_enforcement

### Secondary (MEDIUM confidence)
- MockServer troubleshooting / `debugMismatch` field diffs — [CITED: mock-server.com/mock_server/troubleshooting_matching.html]
- WireMock early-exit / distance cost — [CITED: github.com/wiremock/wiremock/issues/1817]

### Tertiary (LOW confidence)
- Exact ε numeric value — discretion [ASSUMED]
- Whether ops wants configurable K beyond default 5 — optional `@Value`

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero-new-deps + in-repo seams verified
- Architecture: HIGH — Pattern 2 + Stage-1 gap verified in `RoutingTable`
- Pitfalls: HIGH — milestone PITFALLS + WireMock contrast cited

**Research date:** 2026-08-05  
**Valid until:** 2026-09-04 (30 days — stable domain; no new deps)
