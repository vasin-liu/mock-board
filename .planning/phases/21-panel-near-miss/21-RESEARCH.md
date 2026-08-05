# Phase 21: Panel Near-Miss - Research

**Researched:** 2026-08-05
**Domain:** Evaluate-path near-miss diagnostics (Try Match panel) — diagnose helpers beside boolean matchers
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
| NEAR-01 | On Try Match evaluate (miss or when multiple candidates matter), the panel lists near-miss branches within a server-enforced candidate budget | `NearMissDiagnostics` after `matchContext`; K=5 via `mock.try-match.near-miss-limit`; rank by failed-rule distance − ε specificity; always attach capped `nearMisses[]` on hit+miss |
| NEAR-02 | Each near-miss entry shows failed assert/rule summaries in Chinese-readable form, including OR-group (组内且 / 组间或) semantics | Additive `BodyMatcher.diagnoseJsonAssert` + Query/Header `failedRules`; best OR group; server Chinese summary fields / structured DTO; React render-only |
| NEAR-03 | Near-miss diagnostics appear only in the Try Match panel response — not persisted on call logs and not injected into mock-plane 404 bodies | Wire only from `TryMatchService.evaluate`; no `RequestLogWriter` / `MockDispatchFilter` / Flyway touch; CallLogsPage must not render |
| NEAR-04 | Near-miss ranking/diagnostics never change which branch wins live matching | Leave `BranchSelector.select` / `BRANCH_ORDER` untouched; golden winner tests remain green; distance is panel sort only |
</phase_requirements>

## Project Constraints (from .cursor/rules/)

| Directive | Implication for Phase 21 |
|-----------|--------------------------|
| All new features / UI behavior need automated tests in the same change | Near-miss list UI + evaluate enrichment must ship with JUnit + Vitest (D-11) |
| Backend: `*Test.java`; IT via failsafe as needed | Prefer unit/service tests; no new IT required unless API contract needs MockMvc (existing `TryMatchApiTest` can assert JSON field) |
| Frontend: Vitest + RTL for components; Playwright for journeys | Vitest for TryMatchPanel list/copy; Playwright not required for this phase (no new user-journey CTA) |
| Pure visual style not required | Skip color/spacing asserts; assert presence of section + Chinese strings + branch labels |
| Interactive behavior still required | Evaluate result refresh showing `nearMisses` is interactive behavior — test it |
| Do not mark complete without passing tests | Phase gate = surefire + Vitest green for touched modules |

## Summary

Phase 21 extends the **already-shipped evaluate-only** try-match path with panel near-miss diagnostics. After `RoutingTable.matchContext` picks a boolean winner (or miss), a new `NearMissDiagnostics` component ranks up to **K=5** enabled non-default non-winning branches on the scoped table, attaches structured failure summaries to `TryMatchResponse.nearMisses`, and `TryMatchPanel` renders them. Live dispatch, call logs, and 404 bodies stay untouched. [VERIFIED: codebase TryMatchService / BranchSelector / CONTEXT D-01..D-11]

WireMock’s near-miss model is the **anti-pattern**: continuous distance during matching prevents early exit and can fork winner semantics ([CITED: wiremock.org/docs/verifying/], [CITED: github.com/wiremock/wiremock/issues/1817]). mock-board keeps boolean short-circuit on `BranchSelector` and computes explain-failure diagnostics **only** on the admin evaluate path with a hard candidate budget. [VERIFIED: websearch + ARCHITECTURE Pattern 2]

**Primary recommendation:** Implement `NearMissDiagnostics.analyze(scopedEndpoints, matchRequest, winnerBranchId?, objectMapper)` called solely from `TryMatchService.evaluate`; add matcher diagnose helpers that share `evalOne` / `matchesRule`; extend DTO + panel; zero new dependencies.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Boolean winner selection | API / Backend (`BranchSelector`) | — | Live + dry-run correctness; must not change (NEAR-04) |
| Near-miss ranking + budget | API / Backend (`NearMissDiagnostics`) | — | Server-enforced K; distance is diagnostic only |
| Diagnose query/header/body failures | API / Backend (matchers) | — | Shared eval with `matches()`; avoids React drift |
| Chinese OR-group summaries | API / Backend (DTO assembly) | Browser (render) | Server builds structured/Chinese fields; React displays |
| Try Match evaluate orchestration | API / Backend (`TryMatchService`) | — | Sole call site for near-miss (D-01) |
| Near-miss list UI | Browser / Client (`TryMatchPanel`) | — | Ant Design List/Collapse; no Call Logs |
| Persist near-miss / 404 inject | — (forbidden) | — | Deferred MATCH-F08-LOG / NEAR-F01 |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK 21 (toolchain) | 21.0.x | Compile/test | Project `java.version=21`; Maven toolchains lock [VERIFIED: pom.xml + ~/.m2/toolchains.xml] |
| Spring Boot | 4.1.x (BOM) | Admin API | Existing try-match controller/service |
| JUnit Jupiter | via `spring-boot-starter-test` | Backend unit tests | Boot 4 baseline |
| React | ^19.2.6 | Panel | Existing SPA |
| Ant Design | ^6.4.5 | List/Collapse UI | Already in `package.json` — **do not bump/install** |
| Vitest | ^4.1.9 | Frontend component tests | Existing `TryMatchPanel.test.tsx` |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| AssertJ | BOM | Fluent Java asserts | Ranking / parity tests |
| Jackson 3 (`tools.jackson`) | BOM | DTO JSON | Additive `nearMisses` on record |
| JsonPath | 3.0.0 (existing) | Assert path eval | Shared by `evalOne` + diagnose |
| Testing Library | existing | RTL | Panel list presence |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Failed-rule distance | WireMock continuous distance | **Never** — forks winners + kills short-circuit (PITFALLS / #1817) |
| Server Chinese DTO | React-only reason strings | Forbidden by D-07 / Pitfall 12 |
| Always-on mock-plane near-miss | Panel evaluate only | Deferred NEAR-F01; hot-path cost |
| New ranking library | First-party `NearMissDiagnostics` | Zero deps (D-10 / STACK) |

**Installation:** None — zero new Maven/npm packages (D-10).

**Version verification:** Existing deps only; `antd@^6.4.5`, `vitest@^4.1.9`, `react@^19.2.6` confirmed in `mock-board-ui/package.json` [VERIFIED: package.json]. No registry installs planned.

## Package Legitimacy Audit

> No external packages are installed in this phase.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none  
**Packages flagged as suspicious [SUS]:** none for this phase (pre-existing `antd` was probed as too-new by the legitimacy seam — **not** an install candidate; leave version alone)

## Architecture Patterns

### System Architecture Diagram

```
[TryMatchPanel] --POST /api/endpoints/try-match--> [TryMatchController]
                                                      |
                                                      v
                                               [TryMatchService.evaluate]
                                                      |
                      +-------------------------------+-------------------------------+
                      |                                                               |
                      v                                                               v
            [RoutingTable.matchContext]                                    [NearMissDiagnostics]
                      |                                                               |
                      |  BranchSelector.select (BOOLEAN, UNCHANGED)                   |
                      |  Query/Header/BodyMatcher.matches short-circuit               |
                      v                                                               v
              winner | miss                                              for each enabled non-default
                      |                                                  non-winning branch (cap K=5):
                      |                                                    QueryMatcher.failedRules
                      |                                                    HeaderMatcher.failedRules
                      |                                                    BodyMatcher.diagnose*
                      |                                                    distance = fails − ε*spec
                      v                                                               v
              AttributionBuilder                                      sorted NearMissCandidate[]
                      |                                                               |
                      +---------------- TryMatchResponse -----------------------------+
                              matched, attribution, nearMisses[], warnings
                                      |
                                      v
                              TryMatchPanel result region
                              (List/Collapse — not Call Logs)
                                      |
                                      X  MockDispatchFilter / RequestLogWriter / 404 body
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── admin/
│   ├── TryMatchService.java              # MOD — call NearMissDiagnostics after matchContext
│   └── dto/
│       ├── TryMatchResponse.java         # MOD — nearMisses field
│       ├── NearMissCandidate.java        # NEW — panel DTO
│       └── FailedAssertDetail.java       # NEW — or nested record
├── engine/matching/
│   ├── NearMissDiagnostics.java          # NEW — rank + assemble
│   ├── BodyMatcher.java                  # MOD — diagnoseJsonAssert (+ body-type diagnose)
│   ├── QueryMatcher.java                 # MOD — failedRules(...)
│   ├── HeaderMatcher.java                # MOD — failedRules(...)
│   ├── BranchSelector.java               # UNCHANGED semantics
│   └── BranchScorer.java                 # READ — specificityScore for ε tie-break
mock-board-ui/src/
├── api/tryMatch.ts                       # MOD — NearMissCandidate types
└── components/TryMatchPanel.tsx          # MOD — near-miss List/Collapse
```

### Pattern 1: Evaluate-path near-miss (ARCHITECTURE Pattern 2)

**What:** After boolean `matchContext`, diagnose non-winning enabled non-default branches on the scoped table; return capped `nearMisses[]`.  
**When to use:** Only `TryMatchService.evaluate`.  
**Example:**

```java
// Source: .planning/research/ARCHITECTURE.md Pattern 2 + codebase seams
Optional<MatchContext> hit = scoped.table().matchContext(matchRequest);
String winnerId = hit.map(ctx -> ctx.branch().branchId()).orElse(null);
List<NearMissCandidate> nearMisses = NearMissDiagnostics.analyze(
        scoped.table().endpoints(),
        matchRequest,
        winnerId,
        objectMapper,
        nearMissLimit, // default 5
        draftConfigForNames); // optional branchName resolve
```

### Pattern 2: Diagnose beside boolean (shared eval)

**What:** Extract or reuse private `matchesRule` / `evalOne` so `failedRules` / `diagnoseJsonAssert` cannot drift from `matches()`.  
**When to use:** All three matchers.  
**Example:**

```java
// BodyMatcher — additive; matches() unchanged for dispatch
public record FailedAssertDetail(
        int groupIndex, String path, String op, String expected, String actual) {}

static List<FailedAssertDetail> diagnoseJsonAssert(
        MockConfig.BodyRule rule, BodySnapshot snap, ObjectMapper om) {
    // For assertGroups: pick group with fewest failures; return those FailedAssertDetail
    // For flat asserts: return all failing rows (groupIndex = 0)
    // MUST call same evalOne as jsonAssert()
}
```

### Pattern 3: Candidate scope resolution

**What:** Candidates come from the **scoped** `RoutingTable` endpoints already built for draft/endpoint/live (same as evaluate). [VERIFIED: TryMatchService.resolveTable]  
**Rules:**
1. Filter `IndexedBranch`: `enabled && !isDefault && !branchId.equals(winnerId)`.
2. On Stage-1 miss (`hit.isEmpty()`), still diagnose branches on scoped endpoints (draft/endpoint typically one endpoint) — all non-default enabled are non-winning; path miss still yields useful Q/H/B failure summaries for the sample.
3. On hit (including default-branch fallback), exclude the winning branch id; include other non-defaults as runner-ups.
4. Cap after sort: `stream.limit(K)`.

### Anti-Patterns to Avoid

- **WireMock distance inside `BranchSelector`:** semantic fork + no short-circuit — never (NEAR-04 / PITFALLS Pitfall 3).
- **Persist `nearMisses` on `request_log` / attribution JSON:** scope creep MATCH-F08-LOG.
- **React-built assert failure strings:** Chinese/OR drift (D-07).
- **Near-miss styled as live-send CTA:** confuses Phase 22 safety (Pitfall 11).
- **Recompute on keystroke:** debounce stays explicit「运行试匹配」(D-02).
- **New Maven/npm deps for ranking/UI:** forbidden (D-10).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Continuous match distance | Custom WireMock-like scorer in hot path | Failed-rule count + ε specificity | Preserves boolean winners; bounded CPU |
| Parallel assert evaluator | Copy-paste JsonPath checks in NearMissDiagnostics | Shared `evalOne` / `matchesRule` | Parity with live match |
| Chinese reason DSL in React | Client string templates for OR groups | Server DTO + Phase 19 vocabulary | Single source of truth |
| Near-miss persistence | Flyway column / log JSON | In-response `nearMisses` only | No schema; panel-only |

**Key insight:** Near-miss is a **projection** of existing matcher truth for the admin UI — not a second matching engine.

## Discretion Recommendations (planner defaults)

| Topic | Recommendation | Rationale |
|-------|----------------|-----------|
| ε | **`0.001`** | Integer failure counts dominate; max specificity ~ hundreds ⇒ subtract &lt; 1 so a +1 failure never loses to specificity [ASSUMED] |
| Section title | **「接近命中的分支」** | Distinct from winner tags; not「推荐」/「发送」[ASSUMED] |
| Empty list | Omit section when `nearMisses.length === 0` (D-09) — no empty-state noise | Locked UI rule |
| `failedBody` shape | Always **objects**: JSON_ASSERT → `FailedAssertDetail`; other body types → `{ "type": "JSON_EQUAL", "summary": "…" }` (groupIndex omitted or -1) | Uniform React map [ASSUMED] |
| OR preface | Server field `bodyGroupSemantics` or prefix first summary: `组间或：最接近的一组仍失败（组内且）` | D-07 |
| `warnings[]` | Optional append if body diagnose skipped (null snapshot / non-JSON for JSON_ASSERT): e.g. `近失诊断：请求体不可解析为 JSON` | Discretion; reuse existing warnings list |

## Common Pitfalls

### Pitfall 1: Distance scorer changes winners
**What goes wrong:** `BranchSelector` starts using distance.  
**Why:** Copying WireMock Near Misses API.  
**How to avoid:** Do not edit `BranchSelector.select` logic; keep golden tests unchanged (D-03/D-11).  
**Warning signs:** PR touches `BranchSelector.java` beyond imports/comments.

### Pitfall 2: Diagnose / boolean drift
**What goes wrong:** Panel says assert failed but `matches()` would pass (or vice versa).  
**Why:** Duplicated JsonPath/op switches.  
**How to avoid:** Shared `evalOne`; parity unit tests for flat + OR groups.  
**Warning signs:** Separate `diagnoseEq` without calling `evalOne`.

### Pitfall 3: Unbounded diagnose cost
**What goes wrong:** Try-match p95 spikes with many branches × heavy asserts.  
**Why:** Diagnose all branches without K.  
**How to avoid:** Rank then `limit(K)`; optionally short-circuit dimension collection once enough failures for ranking if needed later — v1 may fully diagnose candidates before cap if branch count is small (scoped draft/endpoint). Prefer: compute distance for all non-winning candidates on scoped endpoint, sort, take top K (scoped lists are naturally small). [VERIFIED: ARCHITECTURE bottleneck note]  
**Warning signs:** No `@Value("${mock.try-match.near-miss-limit:5}")`.

### Pitfall 4: Panel looks like send / pollutes Call Logs
**What goes wrong:** Users click near-miss as action; logs show near-miss.  
**How to avoid:** Secondary List under attribution; no Button primary; CallLogsPage untouched.  
**Warning signs:** `nearMisses` in `logs.ts` types.

### Pitfall 5: Record / Jackson additive field breaks clients
**What goes wrong:** Forgetting frontend type → UI ignores field.  
**How to avoid:** Extend `TryMatchResponse` Java record + `tryMatch.ts` together; compact ctor default `nearMisses` to `List.of()`.  
**Warning signs:** Backend returns field; Vitest fixtures omit it and tests don’t assert list.

### Pitfall 6: Treating Stage-1 path miss as “no diagnostics”
**What goes wrong:** Operators on draft path typo see empty near-miss always.  
**How to avoid:** Still run diagnostics on scoped endpoint branches (D-04); path miss and branch rule failures are independent. Document in plan.  
**Warning signs:** `if (hit.isEmpty()) return emptyNearMisses`.

## Code Examples

### TryMatchResponse enrichment

```java
// Source: codebase TryMatchResponse.java — additive field pattern
public record TryMatchResponse(
        boolean matched,
        String scopeUsed,
        UUID endpointId,
        String branchId,
        Integer branchListIndex,
        String branchName,
        Boolean defaultBranch,
        Integer statusCode,
        AttributionPayload attribution,
        List<String> warnings,
        List<NearMissCandidate> nearMisses) {

    public TryMatchResponse {
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
        nearMisses = nearMisses != null ? List.copyOf(nearMisses) : List.of();
    }
}
```

### Ranking comparator

```java
// Source: CONTEXT D-05 + BranchScorer
Comparator<ScoredNearMiss> byDistanceThenBranchOrder =
        Comparator.comparingDouble(ScoredNearMiss::distance)
                .thenComparing(ScoredNearMiss::branch, BranchScorer.BRANCH_ORDER);
// distance = failedQuery + failedHeader + failedBodyCost
//          - EPSILON * BranchScorer.specificityScore(branch);
```

### QueryMatcher.failedRules

```java
// Source: QueryMatcher.java — reuse matchesRule
public static List<String> failedRules(
        List<CompiledQueryRule> rules, Map<String, List<String>> queryParams) {
    if (rules == null || rules.isEmpty()) {
        return List.of();
    }
    Map<String, List<String>> params = queryParams != null ? queryParams : Map.of();
    List<String> failed = new ArrayList<>();
    for (CompiledQueryRule compiled : rules) {
        if (!matchesRule(compiled, params)) {
            // human-readable summary aligned with AttributionBuilder style
            failed.add(summarize(compiled.rule()));
        }
    }
    return List.copyOf(failed);
}
```

### Panel render sketch

```tsx
// Source: existing TryMatchPanel + antd List (no new deps)
{result.nearMisses && result.nearMisses.length > 0 && (
  <div data-testid="try-match-near-misses">
    <Typography.Text strong>接近命中的分支</Typography.Text>
    <List
      size="small"
      dataSource={result.nearMisses}
      renderItem={(item) => (
        <List.Item>
          <Space direction="vertical" size={0}>
            <span>{item.branchName ?? item.branchId}</span>
            {/* render failedQuery / failedHeader / failedBody summaries */}
          </Space>
        </List.Item>
      )}
    />
  </div>
)}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| WireMock distance-ranked near misses on match path | Panel-only failed-rule diagnostics after boolean match | v2.3 research | Keeps short-circuit; safe shared server |
| Opaque try-match miss | Structured `nearMisses[]` + Chinese OR copy | Phase 21 | Operators see almost-hit branches |
| Log-detail near-miss | Deferred MATCH-F08-LOG | Milestone scope | No Flyway / storage growth |

**Deprecated/outdated:**
- Embedding WireMock/MockServer near-miss APIs into Stage-2 selection — explicitly out of project scope.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | ε = `0.001` is sufficient tie-break | Discretion | Extremely high specificity could theoretically reorder equal-failure candidates oddly — still BRANCH_ORDER secondary sort mitigates |
| A2 | Section title「接近命中的分支」 | Discretion | UX wording only — easy rename |
| A3 | Uniform object shape for all `failedBody` entries | Discretion | Slightly more verbose JSON for CONTAINS/REGEX fails |
| A4 | On Stage-1 path miss, still diagnose scoped endpoint branches | Architecture Patterns | If product wanted empty-only on path miss, UI shows Q/H/B noise — confirm at plan check if needed |

**If this table is empty:** — not empty; A1–A4 are discretion defaults for planner.

## Open Questions

1. **Live scope multi-endpoint fan-out**
   - What we know: live scope uses full `routeRegistry.current()`; many endpoints could yield many candidate branches.
   - What's unclear: Should candidates be limited to Stage-1 path-matched endpoint(s) only when live?
   - Recommendation: **Yes for live** — only diagnose branches on the Stage-1 selected endpoint when `hit` present; when live Stage-1 miss, either empty nearMisses or diagnose top MatchScorer path-matched candidates (prefer **empty on live Stage-1 miss** to bound CPU). Draft/endpoint scopes always use their single scoped endpoint.

2. **Expose `distance` in UI?**
   - What we know: D-08 includes `distance` in JSON.
   - What's unclear: Show numeric distance to operators?
   - Recommendation: **Hide number in UI**; use for sort only; show failure summaries (avoids “score” confusion).

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 (Maven toolchain) | Compile/test | ✓ | zulu-jdk21.0.9 via `~/.m2/toolchains.xml` | — |
| Default `JAVA_HOME` | Shell `java` | ✗ (points to JDK 8) | 1.8.0_472 | Always invoke Maven (toolchains) / set JAVA_HOME to 21 for ad-hoc `java` |
| Maven | Backend tests | ✓ | 3.9.3 | — |
| Node.js | Vitest | ✓ | v24.5.0 | — |
| npm / Vitest | Panel tests | ✓ | vitest ^4.1.9 | — |
| New external services | — | N/A | — | Code-only phase |

**Missing dependencies with no fallback:**
- None for phase execution **if** tests run via `mvn` (toolchain) + `npm test`.

**Missing dependencies with fallback:**
- Shell `java` on PATH is JDK 8 — do not use for compiling this project; use Maven toolchain.

Step 2.6 note: Phase is application-code only; no Docker/Postgres required for unit/Vitest path.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 6 (via `spring-boot-starter-test`) + Vitest ^4.1.9 + RTL |
| Config file | `pom.xml` (surefire/failsafe); `mock-board-ui/vitest` via `package.json` `"test": "vitest run"` |
| Quick run command | `mvn -Dtest=NearMissDiagnosticsTest,BodyMatcherTest,QueryMatcherTest,HeaderMatcherTest,TryMatchServiceTest,BranchSelectorTest test` / `npm test -- TryMatchPanel.test.tsx` (cwd `mock-board-ui`) |
| Full suite command | `mvn -Dfrontend.skip=true test` + `npm test` in `mock-board-ui` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| NEAR-01 | K=5 cap + ranking order (failed rules − ε spec, then BRANCH_ORDER) | unit | `mvn -Dtest=NearMissDiagnosticsTest test` | ❌ Wave 0 |
| NEAR-01 | Evaluate hit+miss returns `nearMisses` ≤ K | unit | `mvn -Dtest=TryMatchServiceTest test` | ⚠️ extend existing |
| NEAR-02 | JSON_ASSERT diagnose best OR group; Chinese 组内且/组间或 in DTO/summary | unit | `mvn -Dtest=BodyMatcherTest,NearMissDiagnosticsTest test` | ⚠️ extend + new |
| NEAR-02 | Panel renders near-miss list + Chinese copy | component | `npm test -- TryMatchPanel.test.tsx` | ⚠️ extend existing |
| NEAR-03 | TryMatchService has no RequestLogWriter; response-only field | unit | `mvn -Dtest=TryMatchServiceTest test` | ⚠️ extend (constructor already log-free) |
| NEAR-03 | CallLogsPage / logs API unchanged (no nearMiss render) | manual/grep gate | ripgrep `nearMiss` under CallLogs — expect none | ❌ checklist |
| NEAR-04 | BranchSelector winner goldens unchanged | unit | `mvn -Dtest=BranchSelectorTest test` | ✅ exists |
| NEAR-04 | Mutate one failing assert → pass ⇒ boolean winner becomes that branch | unit | `mvn -Dtest=NearMissDiagnosticsTest,BranchSelectorTest test` | ❌ Wave 0 golden |
| NEAR-01/02 | API JSON includes `nearMisses` | unit/API | `mvn -Dtest=TryMatchApiTest test` | ⚠️ extend optional |

### Sampling Rate

- **Per task commit:** scoped surefire for touched `*Test` + Vitest file if UI touched
- **Per wave merge:** `mvn -Dfrontend.skip=true test` + `npm test` in `mock-board-ui`
- **Phase gate:** Full backend unit suite green + TryMatchPanel Vitest green before `/gsd-verify-work`

### Wave 0 Gaps

- [ ] `src/test/java/com/mockboard/engine/matching/NearMissDiagnosticsTest.java` — K-cap, ranking, live/draft scope rules, winner exclusion
- [ ] Extend `BodyMatcherTest` — `diagnoseJsonAssert` parity with `matches` (flat + assertGroups best-group)
- [ ] Extend `QueryMatcherTest` / `HeaderMatcherTest` — `failedRules` vs `matches` parity
- [ ] Extend `TryMatchServiceTest` — `nearMisses` on hit & miss; empty when no candidates; size ≤ 5
- [ ] Extend `TryMatchPanel.test.tsx` — list when `nearMisses.length > 0`; omit when empty; Chinese section title / 组间或 copy presence
- [ ] Extend `tryMatch.ts` types + fixtures in tests
- [ ] Framework install: none

*(Existing infrastructure covers runners; Wave 0 is new/extended test files, not framework bootstrap.)*

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin API assumed existing trust model (unchanged) |
| V3 Session Management | no | — |
| V4 Access Control | no* | Near-miss only on admin try-match; not exposed on mock port (*same as Phase 18 evaluate) |
| V5 Input Validation | yes | Existing `TryMatchRequest` validation + body max bytes; diagnose must not throw uncontrolled on bad JSON (catch → fail detail / warning) |
| V6 Cryptography | no | — |

### Known Threat Patterns for try-match diagnostics

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| CPU DoS via huge branch × assert diagnose | Denial of Service | K=5 cap; scoped tables; existing body max bytes |
| Leak secrets via failedBody.actual | Information Disclosure | Evaluate sample is operator-supplied; **do not persist** near-miss; never write to `request_log` |
| Inject near-miss into mock 404 (info leak / coupling) | Information Disclosure | Never call diagnostics from `MockDispatchFilter` (NEAR-03) |
| Semantic sabotage via alternate scorer | Tampering (config trust) | Winner path unchanged; diagnostic-only distance |

`security_enforcement: true` in `.planning/config.json` — controls above are mandatory for the plan.

## Sources

### Primary (HIGH confidence)
- `.planning/phases/21-panel-near-miss/21-CONTEXT.md` — locked D-01..D-11
- `.planning/research/ARCHITECTURE.md` — Pattern 2 ranking, JSON sketch, K=5
- `.planning/research/PITFALLS.md` — Pitfalls 3, 4, 8, 12 (distance fork, budget, panel-only, React copy)
- `.planning/research/SUMMARY.md` — Phase 21 deliverables
- Codebase: `TryMatchService`, `TryMatchResponse`, `BranchSelector`, `BranchScorer`, `BodyMatcher`, `QueryMatcher`, `HeaderMatcher`, `TryMatchPanel`, `tryMatch.ts`
- `~/.m2/toolchains.xml` — JDK 21 home for Maven

### Secondary (MEDIUM confidence)
- [wiremock.org/docs/verifying/](https://wiremock.org/docs/verifying/) — Near misses + distance concept (contrast only)
- [github.com/wiremock/wiremock/issues/1817](https://github.com/wiremock/wiremock/issues/1817) — early-exit vs near-miss evaluation cost

### Tertiary (LOW confidence)
- ε numeric default and exact Chinese microcopy — discretion (Assumptions A1–A2)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new deps; versions from repo manifests
- Architecture: HIGH — locked CONTEXT + Pattern 2 + verified seams
- Pitfalls: HIGH — project PITFALLS + WireMock issue corroboration

**Research date:** 2026-08-05  
**Valid until:** 2026-09-04 (30 days — stable internal feature; no fast-moving deps)

**Graph:** `.planning/graphs/graph.json` absent — no graphify context.

**Commit:** Skipped per orchestrator instruction (do not git commit).
