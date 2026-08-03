# Phase 19: OR assert groups — Research

**Researched:** 2026-08-03  
**Domain:** JSON_ASSERT OR-of-AND groups — engine, admin validation, UI, attribution, IMEX  
**Confidence:** HIGH (grounded in shipped Phase 13/18 code + locked CONTEXT D-01..D-16)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Wire shape & precedence (OR-01)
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

#### Validator & ProblemDetail (OR-02)
- **D-04:** Reuse `BranchConfigValidator.MAX_ASSERTS = 32` as **total** assert-row cap across all groups. Cap **max groups = 8**. Reject empty `assertGroups` list, empty inner groups, blank path / null op / missing EQ|CONTAINS|REGEX value with the same per-assert rules as Phase 13.
- **D-05:** ProblemDetail `errors[].path` must point into the failing group and row, e.g. `responses[0].bodyRule.assertGroups[1][0].path` (or equivalent dotted/indexed form consistent with existing validator pointers). Flat `asserts[i].…` paths remain valid for single-group saves.

#### Engine evaluation (OR-01)
- **D-06:** Evaluate groups left-to-right with **short-circuit OR** (first fully-matching group wins). Within a group, keep existing AND soft-miss semantics (non-JSON / bad path / type mismatch → that group fails, try next). Empty group at runtime → that group fails (validator should have rejected empty groups on save).
- **D-07:** Op matrix unchanged from Phase 13 (EXISTS…REGEX). No new operators. Query/Header matchers stay AND-only.

#### Attribution (OR-04)
- **D-08:** Extend `AttributionBuilder.summarizeBodyRule` for grouped JSON_ASSERT: join path+op within a group with ` && `, join groups with ` || `, prefix still `body json_assert …`. Example: `body json_assert $.a EQ || $.b EXISTS && $.c NOT_EMPTY`. Flat asserts keep current `&&`-only form.
- **D-09:** Attribution must **not** change Query/Header summary language to imply OR. Try-match reuses the same builder — no parallel React string builder; no AttributionPayload schema break required.

#### MatchingRuleFields UI & help (OR-03)
- **D-10:** Body path-assert tier gains **assert group** chrome: add/remove groups and rows (Ant Design `Form.List` nested). Visible Chinese labels / help state **组内且、组间或**. Summaries show OR between groups (align `matchSummaries` with attribution vocabulary).
- **D-11:** Load mapping: if `assertGroups` present → form groups; else wrap flat `asserts` as a single group. Update `matchingHelp` so path-assert copy no longer claims “多条仅为且” without 组间或. Legacy JSON_PATH → NOT_EMPTY convert path unchanged.
- **D-12:** Query/Header MatchingRuleFields behavior unchanged (still AND lists). Zero new npm deps.

#### IMEX & compatibility (OR-05)
- **D-13:** Keep **schemaVersion 1**. Round-trip IT must cover packages with `assertGroups` (and flat `asserts` still). Update `docs/imex-compatibility.md`: (1) current runtime rejects empty/invalid groups fail-loud via validator; (2) operators must not import multi-group packages into pre-OR runtimes — older Jackson `ignoreUnknown` can **strip** `assertGroups` while keeping `type: JSON_ASSERT`, which is unsafe; document as operator contract (same risk class as additive fields), and ensure this runtime never silently accepts malformed group shapes.
- **D-14:** OpenAPI import still does **not** emit JSON_ASSERT / assertGroups drafts (MATCH-F05 deferred).

#### Testing & delivery order
- **D-15:** Recommended wave: (1) `BodyMatcher` + unit matrix for OR, (2) validator + ProblemDetail pointers, (3) AttributionBuilder, (4) MatchingRuleFields + help/summaries Vitest, (5) IMEX round-trip IT + docs. Prefer existing `--maxWorkers=1 --pool=threads` Vitest host pattern; MockMvc/IT for admin validation; extend BodyMatcherTest.
- **D-16:** Zero new Maven/npm dependencies.

### Claude's Discretion
- Exact Chinese microcopy for “添加 OR 组” / group card titles as long as 组内且、组间或 appears in help or visible chrome.
- Whether to introduce a thin `AssertGroup` Java type alias vs raw `List<List<BodyAssert>>` for readability — prefer minimal domain churn unless pointers/docs need a named type.
- Whether try-match Vitest needs an extra OR fixture beyond AttributionBuilder unit coverage (add if cheap; not a blocker if builder tests cover the string).
- Exact group-cap error message wording.

### Deferred Ideas (OUT OF SCOPE)
- Full boolean AST / nested OR-AND beyond group list → MATCH-F07 Future
- Query/Header list OR → explicitly out of v2.2 / REQUIREMENTS
- Multipart / non-JSON → MATCH-F04
- OAS → JSON_ASSERT drafts → MATCH-F05
- Panel live send → MATCH-F06
- schemaVersion bump for stricter cross-version enforcement → only if later milestone requires it
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| OR-01 | Engine evaluates `JSON_ASSERT` as OR across assert groups and AND within each group; flat `asserts[]` remains a single AND group | Extend `BodyMatcher.jsonAssert` with groups-win branch + short-circuit OR; keep `evalOne` frozen; precedence in D-02 |
| OR-02 | Admin create/update accepts assert groups, validates each group’s asserts, ProblemDetail pointers into failing group/index | Extend `BranchConfigValidator.validateJsonAssert`; paths `assertGroups[g][i].field`; caps 8 groups / 32 total asserts |
| OR-03 | User can edit assert groups in Body MatchingRuleFields with Chinese summaries and help stating 组内且、组间或 | Nested `Form.List`; `buildBodyRule` / `bodyRuleToForm` save policy D-03; update `matchingHelp` + `matchSummaries` |
| OR-04 | Call-log attribution summarizes OR groups without implying Query/Header became OR | Extend `AttributionBuilder.summarizeBodyRule` with `\|\|` between groups; Q/H summaries unchanged |
| OR-05 | IMEX round-trips assert groups on schemaVersion 1; fail-loud docs + automated round-trip IT | Extend `BodyRuleJsonAssertSerdeTest`, `ImportExportRoundTripIT`, `docs/imex-compatibility.md` |
</phase_requirements>

## Summary

Phase 19 adds **OR across JSON_ASSERT groups (AND within each group)** to the existing v2.1 flat-AND body matcher. The codebase today implements only `List<BodyAssert> asserts` on `MockConfig.BodyRule` with AND-fold in `BodyMatcher.jsonAssert`, flat validation in `BranchConfigValidator`, `&&`-only attribution, and a single-level `Form.List` in `MatchingRuleFields` [VERIFIED: codebase read]. Locked decisions prescribe additive `assertGroups`, groups-win precedence, single-group wire compat via flat `asserts` only, and multi-group wire via `assertGroups` only — never flatten OR into `asserts`.

Implementation is a **vertical slice across five existing integration points** with no new dependencies: domain record field → engine OR loop reusing `evalOne` → validator with nested ProblemDetail paths → `AttributionBuilder` string joiners → UI nested Form.List + mappers → IMEX serde + round-trip IT + operator docs. Phase 18 try-match already consumes `AttributionBuilder`; OR summaries flow through automatically once the builder updates [VERIFIED: `AttributionBuilder.build` → `summarizeBodyRule`].

**Primary recommendation:** Follow wave order engine → validator → attribution → UI → IMEX; extend existing test matrices (`BodyMatcherTest`, `BranchConfigValidatorTest`, `AttributionBuilderTest`, `MatchingRuleFields.test.tsx`, `ImportExportRoundTripIT`) rather than new subsystems.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| OR-of-AND evaluation | API / Backend (`BodyMatcher`) | — | Match semantics must match live mock plane and try-match |
| Save-time group validation | API / Backend (`BranchConfigValidator`) | — | Fail-loud before JPA persist; IMEX import reuses same validator |
| ProblemDetail nested paths | API / Backend (admin exception handler) | — | Existing `ImportValidationException.ErrorEntry.path` pattern |
| Attribution OR narrative | API / Backend (`AttributionBuilder`) | — | Single source for call logs + try-match (`AttributionPayload`) |
| Assert group editor | Browser (`MatchingRuleFields`) | — | Form state + save mapping; server is source of truth for match |
| Help / Chinese summaries | Browser (`matchingHelp`, `matchSummaries`) | — | UX copy; must align with engine tests |
| IMEX round-trip | API / Backend (`ImportExportService` + serde) | Database (JSONB) | Packages stored as JSON; no Flyway migration for additive field |
| TypeScript wire types | Browser (`api/endpoints.ts`) | — | Mirrors Java `BodyRule` for drawer mappers |

## Project Constraints (from `.cursor/rules/`)

- All new **features** and **UI behavior** must include automated tests in the same change [VERIFIED: `.cursor/rules/automated-testing.mdc`].
- Backend: JUnit (`*Test.java`), integration (`*IT.java` via failsafe).
- Frontend: Vitest + RTL for components; Playwright for user journeys (not required for pure visual chrome).
- Interactive behavior (add/remove groups, save mapping, validation errors) **requires** automated tests.

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Jayway JsonPath | 3.0.0 (BOM/explicit in `pom.xml`) | Path read in `BodyMatcher.evalOne` | Already wired with Jackson 3 provider; OR reuses per-assert eval |
| Jackson 3 (`tools.jackson.*`) | Boot 4.1 BOM | `BodyRule` JSONB serde + EQ fragment parse | `BodyRuleJsonAssertSerdeTest` pattern for `assertGroups` |
| Spring Boot Validation | 4.1.x | Bean Validation on admin DTOs | Complements imperative `BranchConfigValidator` |
| Ant Design Form.List | 6.4.x (`antd` in `package.json`) | Nested group + row editors | Phase 14 established single-level assert list pattern |
| Vitest + RTL | Vitest 4.x / `@testing-library/react` 16.x | MatchingRuleFields behavior gates | `vitest.config.ts`: `maxWorkers: 1`, `pool: 'threads'` |
| JUnit Jupiter + AssertJ | Boot 4 `spring-boot-starter-test` | Engine/validator/attribution unit tests | Existing `BodyMatcherTest` op matrix is canonical |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Maven Failsafe | 3.x (parent plugin) | `ImportExportRoundTripIT` | OR-05 live dispatch after import |
| Playwright | 1.61.x (dev) | Optional E2E after phase | Not blocking OR unit/integration coverage |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `List<List<BodyAssert>> assertGroups` | Nested record `AssertGroup { List<BodyAssert> asserts }` | Slightly clearer JSON; more churn — discretion allows raw nested list |
| Flatten multi-group to `asserts` on save | — | **Rejected (D-03)** — silent AND on pre-OR runtimes |
| Client-side JsonPath preview | — | **Rejected** — semantic fork vs Java engine |

**Installation:** None — D-16 zero new Maven/npm dependencies.

**Version verification:** Stack unchanged from shipped v2.1/v2.2; no registry lookup required.

## Package Legitimacy Audit

> **Not applicable** — Phase 19 installs zero new external packages (D-16). All work extends in-repo modules and existing BOM-managed dependencies.

| Package | Verdict | Disposition |
|---------|---------|-------------|
| *(none)* | — | No installs |

## Architecture Patterns

### System Architecture Diagram

```
Admin SPA (MatchingRuleFields)
  │  form: bodyAssertGroups[][]  OR  bodyAsserts[] (single group)
  │  buildBodyRule() → BodyRule JSON
  ▼
PUT/POST /api/endpoints
  ▼
BranchConfigValidator
  │  assertGroups[g][i] paths on failure
  ▼
JPA JSONB (MockConfig.responses[].bodyRule)
  ▼
RouteRegistry.rebuild → RoutingTable
  ▼
┌──────────────── Mock plane / Try-match (shared) ────────────────┐
│ BranchSelector: Query ∧ Header ∧ BodyMatcher                    │
│ BodyMatcher.jsonAssert:                                         │
│   if assertGroups non-empty → OR groups (short-circuit)         │
│     each group → AND evalOne(assert)                            │
│   else → AND fold asserts[] (v2.1)                              │
│ AttributionBuilder.summarizeBodyRule → logs + try-match panel     │
└─────────────────────────────────────────────────────────────────┘
  ▼
IMEX export/import (schemaVersion 1, assertGroups additive)
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── domain/MockConfig.java              # BodyRule + assertGroups field
├── engine/matching/BodyMatcher.java    # OR branch in jsonAssert()
├── admin/BranchConfigValidator.java    # group caps + nested paths
├── logging/AttributionBuilder.java     # || between groups
mock-board-ui/src/
├── api/endpoints.ts                    # BodyRule.assertGroups type
├── components/MatchingRuleFields.tsx   # nested Form.List + mappers
├── matching/matchingHelp.ts            # 组内且、组间或
├── matching/matchSummaries.ts          # group-level summarize helper
docs/imex-compatibility.md              # assertGroups operator contract
src/test/java/...                       # extend existing test classes
```

### Pattern 1: OR-of-AND with groups-win precedence (locked D-01/D-02)

**What:** `match ⇔ ∃ group : ∀ assert ∈ group : evalOne(assert)` when `assertGroups` is non-empty; else existing AND on `asserts`.

**When to use:** All `JSON_ASSERT` evaluation paths (live dispatch, try-match, branch scoring).

**Example:**

```java
// Source: locked D-02/D-06 + existing BodyMatcher.jsonAssert AND-fold
private static boolean jsonAssert(MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper om) {
    List<List<MockConfig.BodyAssert>> groups = rule.assertGroups();
    if (groups != null && !groups.isEmpty()) {
        try {
            om.readTree(snapshot.decodedText()); // fail-fast non-JSON (D-09 parity)
            for (List<MockConfig.BodyAssert> group : groups) {
                if (group == null || group.isEmpty()) continue; // soft-miss group
                if (andGroup(group, snapshot.decodedText(), om)) return true; // short-circuit OR
            }
            return false;
        } catch (JacksonException | JsonPathException | IllegalArgumentException ex) {
            return false;
        }
    }
    // existing flat asserts AND-fold (unchanged)
    ...
}
```

### Pattern 2: UI save policy — wire identity for v2.1 (locked D-03)

**What:** Form always edits groups internally; mapper collapses to flat `asserts` when `groups.length === 1`, else emits `assertGroups` only with `asserts: undefined`.

**When to use:** `buildBodyRule` on save; inverse in `bodyRuleToForm` on load.

**Example:**

```typescript
// Source: locked D-03 + existing buildBodyRule in MatchingRuleFields.tsx
if (bodyTier === 'path_assert') {
  const groups = (bodyAssertGroups ?? []).map(normalizeGroupRows).filter(g => g.length > 0)
  if (groups.length === 0) return undefined // or let validator reject
  if (groups.length === 1) {
    return { type: 'JSON_ASSERT', asserts: groups[0] } // v2.1-identical wire
  }
  return { type: 'JSON_ASSERT', assertGroups: groups, asserts: undefined }
}
```

### Pattern 3: Validator nested ProblemDetail paths (locked D-05)

**What:** Mirror flat `asserts[i].field` pattern with `assertGroups[g][i].field`.

**When to use:** `BranchConfigValidator.validateJsonAssert` when groups win.

**Example:**

```java
// Source: BranchConfigValidator.validateJsonAssert + D-05
String base = "responses[" + branchIndex + "].bodyRule.assertGroups[" + g + "][" + j + "]";
errors.add(new ErrorEntry(base + ".path", "path must not be blank"));
```

### Pattern 4: Attribution joiners (locked D-08)

**What:** Within group: `path OP` joined by ` && `; between groups: joined by ` || `.

**Example:**

```java
// Source: AttributionBuilder.summarizeBodyRule today + D-08
// Flat:  body json_assert $.a EXISTS && $.b EQ
// Group: body json_assert $.a EQ || $.b EXISTS && $.c NOT_EMPTY
```

### Anti-Patterns to Avoid

- **Flatten OR groups into `asserts[]` on save:** Pre-OR runtimes AND them silently [CITED: `.planning/research/PITFALLS.md` Pitfall 3/4].
- **Dual-write both `asserts` and `assertGroups` for multi-group:** Ambiguous precedence; groups must win exclusively.
- **OR toggle on flat list without group chrome:** Users confuse with Query/Header AND lists.
- **React-only OR summary strings:** Diverges from call logs; use `AttributionBuilder` only (D-09).
- **Evaluate all groups after first win “for diagnostics”:** Latency on large bodies (Pitfall 12); short-circuit on match boolean.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSON path assert evaluation | TS JsonPath in browser | Existing `BodyMatcher.evalOne` | Op matrix / soft-miss already golden-tested |
| Boolean expression AST | Recursive match tree | One-level `assertGroups` list | MATCH-F07 deferred; validator/UI explode |
| Custom ProblemDetail format | Ad-hoc error strings | `ImportValidationException.ErrorEntry` + indexed paths | Phase 13 admin API contract |
| OR attribution copy | Parallel React string builder | `AttributionBuilder.summarizeBodyRule` | Try-match + logs share `AttributionPayload` |
| IMEX schema migration | schemaVersion 2 bump | Additive field + operator docs | Locked D-13 |
| Group validation rules | Duplicate op/value checks | Extract/reuse `validateAssertValue` per row | Single source with flat asserts |

**Key insight:** OR is a **fold change** around frozen `evalOne` — not a new matching subsystem.

## Common Pitfalls

### Pitfall 1: OR collides with “lists are AND” mental model
**What goes wrong:** Help still says path asserts are all AND; users think Query/Header became OR.  
**Why it happens:** v2.1 locked multi-assert = AND; `matchingHelp.ts` line 169 still says「多条断言为「且」」only [VERIFIED: `getBodyTabHelp`].  
**How to avoid:** Visible **组内且、组间或** in help + group card chrome; leave Q/H help unchanged (D-07/D-12).  
**Warning signs:** Summaries use `&&` only between groups; no group boundaries in UI.

### Pitfall 2: Silent IMEX strip of `assertGroups`
**What goes wrong:** Pre-OR runtime ignores unknown nested key, keeps `type: JSON_ASSERT` without OR semantics.  
**Why it happens:** `MockConfig` uses `@JsonIgnoreProperties(ignoreUnknown = true)` [VERIFIED: `MockConfig.java`].  
**How to avoid:** Document operator contract in `imex-compatibility.md`; this runtime fail-loud on invalid groups; round-trip IT on current runtime (D-13).  
**Warning signs:** Only happy-path serde test; no doc update in same PR.

### Pitfall 3: Dual-write or flatten on save
**What goes wrong:** Multi-group config saved as flat `asserts` → AND semantics on any consumer.  
**How to avoid:** Enforce D-03 in `buildBodyRule` + Vitest regression.  
**Warning signs:** Mapper emits both fields; IMEX package has asserts + assertGroups.

### Pitfall 4: Validator / engine precedence drift
**What goes wrong:** Engine uses groups while validator only checks flat `asserts` (or vice versa).  
**How to avoid:** Single precedence function or shared helper: `groupsWin(bodyRule)` used in both tiers.  
**Warning signs:** `validateJsonAssert` returns early on empty `asserts` without checking `assertGroups`.

### Pitfall 5: Attribution implies cross-dimension OR
**What goes wrong:** Body summary uses `||` in a way users read as “query OR body.”  
**How to avoid:** Keep prefix `body json_assert`; Q/H lists still per-row AND summaries (D-09).  
**Warning signs:** Changes to `summarizeQueryRules` / `summarizeHeaderRules`.

### Pitfall 6: Empty groups vacuous truth
**What goes wrong:** Empty inner group treated as matching → spurious OR win.  
**How to avoid:** Reject empty groups at save (D-04); runtime treat empty group as failed group (D-06).  
**Warning signs:** Validator allows `assertGroups: [[]]`; tests missing empty-inner-group case.

### Pitfall 7: Record constructor churn missed
**What goes wrong:** Adding `assertGroups` to `BodyRule` record breaks compile at ~40+ test call sites.  
**How to avoid:** Add field as last component with `null` default in compact constructor if used, or batch-fix tests in engine wave.  
**Warning signs:** CI compile failures in `*Test.java` after domain change only.

## Code Examples

### Domain wire shape (Java record)

```java
// Source: MockConfig.java today + locked D-01
public record BodyRule(
        BodyMatchType type,
        @Size(max = 1_048_576) String value,
        JsonSemanticMode semanticMode,
        List<BodyAssert> asserts,
        List<List<BodyAssert>> assertGroups) {}  // NEW — null/absent when flat asserts used
```

### Engine: AND within group (reuse evalOne)

```java
// Source: BodyMatcher.java evalOne + locked D-06
private static boolean andGroup(
        List<MockConfig.BodyAssert> group, String body, ObjectMapper om) {
    for (MockConfig.BodyAssert row : group) {
        if (!evalOne(row, body, om)) return false;
    }
    return true;
}
```

### Validator: total assert cap across groups

```java
// Source: BranchConfigValidator MAX_ASSERTS + locked D-04
int total = groups.stream().mapToInt(g -> g == null ? 0 : g.size()).sum();
if (total > MAX_ASSERTS) {
    errors.add(new ErrorEntry(groupsPath, "JSON_ASSERT allows at most " + MAX_ASSERTS + " asserts"));
}
if (groups.size() > 8) {
    errors.add(new ErrorEntry(groupsPath, "JSON_ASSERT allows at most 8 assert groups"));
}
```

### Attribution grouped summary

```java
// Source: AttributionBuilder.summarizeBodyRule + AttributionBuilderTest + D-08
private static String joinGroup(List<MockConfig.BodyAssert> group) {
    return group.stream()
            .map(a -> a.path() + " " + a.op().name())
            .collect(Collectors.joining(" && "));
}
// groups.stream().map(joinGroup).collect(Collectors.joining(" || "))
```

### UI: nested Form.List sketch

```tsx
// Source: existing bodyAsserts Form.List + Ant Design docs pattern + D-10
<Form.List name={[...prefix, 'bodyAssertGroups']}>
  {(groupFields, { add: addGroup, remove: removeGroup }) => (
    <>
      {groupFields.map((groupField) => (
        <Card key={groupField.key} title="断言组（组内且）" extra={...}>
          <Form.List name={[groupField.name]}>
            {(rowFields, { add, remove }) => ( /* existing row editor */ )}
          </Form.List>
        </Card>
      ))}
      <Button onClick={() => addGroup([{ path: '', op: 'EXISTS' }])}>添加 OR 组</Button>
    </>
  )}
</Form.List>
```

### IMEX doc addition (operator contract)

```markdown
<!-- Source: docs/imex-compatibility.md pattern + locked D-13 -->
| assertGroups | Additive on BodyRule when type=JSON_ASSERT. Current runtime validates non-empty groups fail-loud. |
| Pre-OR runtime | Must NOT import packages relying on assertGroups — unknown nested keys may be ignored, stripping OR semantics while type stays JSON_ASSERT. |
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Flat `asserts[]` AND only | `assertGroups` OR + per-group AND | Phase 19 (v2.2) | Backward compat via flat asserts / single-group save |
| Help: 多条断言为且 | 组内且、组间或 | Phase 19 | Must update before/with UI ship |
| Attribution `&&` only | `&&` within group, `\|\|` between | Phase 19 | Try-match inherits via builder |

**Deprecated/outdated:**
- Treating flat `asserts[]` as OR — never valid; groups-only OR (D-03).

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Adding `assertGroups` as final record component preserves Jackson backward compat for existing JSON without the field | Standard Stack | Deserialization null; mitigated by `BodyRuleJsonAssertSerdeTest` extension |
| A2 | Form field path `bodyAssertGroups` nested under branch prefix matches existing `responses[i].*` pattern | Code Examples | Mapper wiring bug; covered by Vitest |
| A3 | `IndexedBranch` / routing compile path does not cache assert list shape separately from `BodyRule` | Architecture | Unlikely — body rule passed through; verify no compile-time assert flattening [VERIFIED: grep shows BodyMatcher reads rule at match time] |

**If A3 wrong:** Would require indexer changes — grep `BodyRule` in `engine/routing` during implementation.

## Open Questions

1. **Named `AssertGroup` type vs raw nested list**
   - What we know: Discretion prefers minimal churn; JSON wire is `assertGroups: [[{...}]]`.
   - Recommendation: Use `List<List<BodyAssert>>` unless ProblemDetail helpers benefit from a wrapper.

2. **Try-match Vitest OR fixture**
   - What we know: Panel displays `AttributionPayload.matchedBodyRule`; builder unit test may suffice.
   - Recommendation: Add one try-match IT or Vitest only if panel formatting differs from raw string.

3. **Attribution on miss — show all failed groups?**
   - What we know: D-08 specifies join form for configured rules, not per-request miss diagnostics (MATCH-F08 deferred).
   - Recommendation: Summarize configured groups (same as today for AND); no near-miss ranking.

## Environment Availability

**Step 2.6: SKIPPED** — Phase 19 is code/config-only on the existing JDK 21 + Node 20.19+ toolchain; no new external services.

| Dependency | Required By | Available | Version | Fallback |
|------------|-------------|-----------|---------|----------|
| JDK 21 | Maven backend tests | ✓ (project baseline) | 21 LTS | — |
| Node 20.19+ | Vitest UI tests | ✓ (Vite 8 requirement) | per dev env | — |
| H2 / PostgreSQL | IT optional | ✓ (Testcontainers in failsafe) | BOM-managed | H2 unit tests |

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Backend unit | JUnit Jupiter via `spring-boot-starter-test` |
| Backend IT | Maven Failsafe (`*IT.java`) |
| Frontend unit | Vitest 4.x + RTL, `mock-board-ui/vitest.config.ts` |
| Config file | `mock-board-ui/vitest.config.ts` (`maxWorkers: 1`, `pool: 'threads'`) |
| Quick run (engine) | `mvn -q test -Dtest=BodyMatcherTest` |
| Quick run (UI) | `cd mock-board-ui && npm test -- --run src/components/MatchingRuleFields.test.tsx` |
| Full backend | `mvn verify` |
| Full frontend | `cd mock-board-ui && npm test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| OR-01 | OR short-circuit; AND within group; flat asserts compat | unit | `mvn -q test -Dtest=BodyMatcherTest` | ✅ extend |
| OR-01 | Live dispatch with grouped assert | integration | `mvn -q verify -Dit.test=BranchDispatchIT` | ✅ extend |
| OR-02 | Group caps, empty group reject, nested paths | unit | `mvn -q test -Dtest=BranchConfigValidatorTest` | ✅ extend |
| OR-02 | ProblemDetail path shape | unit | `mvn -q test -Dtest=ImportValidationExceptionHandlerTest` | ✅ extend |
| OR-03 | buildBodyRule / bodyRuleToForm save policy | unit | `cd mock-board-ui && npm test -- --run src/components/MatchingRuleFields.test.tsx` | ✅ extend |
| OR-03 | Help contains 组内且、组间或 | unit | `cd mock-board-ui && npm test -- --run src/matching/matchingHelp.test.ts` | ❌ Wave 0 — add or extend existing help test |
| OR-04 | `\|\|` between groups in body summary | unit | `mvn -q test -Dtest=AttributionBuilderTest` | ✅ extend |
| OR-05 | Serde round-trip assertGroups | unit | `mvn -q test -Dtest=BodyRuleJsonAssertSerdeTest` | ✅ extend |
| OR-05 | IMEX export → import → live hit | integration | `mvn -q verify -Dit.test=ImportExportRoundTripIT` | ✅ extend |

### Sampling Rate

- **Per task commit:** Targeted `-Dtest=` / Vitest file from map above.
- **Per wave merge:** `mvn test` + `cd mock-board-ui && npm test`.
- **Phase gate:** `mvn verify` + full Vitest green before `/gsd-verify-work`.

### Wave 0 Gaps

- [ ] `BodyMatcherTest` — OR matrix: two groups, partial cross-group, short-circuit, groups-win over asserts
- [ ] `BranchConfigValidatorTest` — `assertGroups[1][0].path`, empty group, >8 groups, >32 total rows
- [ ] `AttributionBuilderTest` — grouped `||` string golden
- [ ] `BodyRuleJsonAssertSerdeTest` — multi-group JSON sample
- [ ] `ImportExportRoundTripIT#jsonAssertGroupsRoundTrip` (new test method)
- [ ] `MatchingRuleFields.test.tsx` — multi-group mapper + nested add/remove
- [ ] `matchingHelp` test — assert 组内且、组间或 present (new or colocated Vitest)
- [ ] `matchSummaries.ts` — optional `summarizeBodyAssertGroup(s)` helper + unit test
- [ ] `mock-board-ui/src/api/endpoints.ts` — `assertGroups?: BodyAssert[][]` type

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin API already team-LAN scoped |
| V3 Session Management | no | — |
| V4 Access Control | no | No new endpoints |
| V5 Input Validation | **yes** | `BranchConfigValidator` caps (8 groups, 32 asserts, REGEX 512); reject malformed groups fail-loud |
| V6 Cryptography | no | — |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| ReDoS via REGEX assert in pasted try-match body | Denial of Service | Existing `MAX_REGEX_LENGTH = 512`; apply on dry-run path (unchanged from Phase 13) |
| Oversized assert group payloads | Tampering / DoS | Total assert cap 32; body size limits on `BodySnapshot` unchanged |
| Silent downgrade via stripped `assertGroups` on old runtime | Tampering | Operator documentation + import validation on current runtime (D-13) |

## Sources

### Primary (HIGH confidence)
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyRule` record shape, `ignoreUnknown`
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — `jsonAssert`, `evalOne`
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — `MAX_ASSERTS`, flat validation
- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — `summarizeBodyRule`
- `mock-board-ui/src/components/MatchingRuleFields.tsx` — `buildBodyRule`, `Form.List`
- `mock-board-ui/src/matching/matchingHelp.ts` — path-assert AND-only copy (to change)
- `.planning/phases/19-or-assert-groups/19-CONTEXT.md` — locked D-01..D-16
- `.planning/research/ARCHITECTURE.md` — Pattern 2 OR-of-AND
- `.planning/research/PITFALLS.md` — OR / IMEX / attribution pitfalls
- `docs/imex-compatibility.md` — schemaVersion 1 additive contract

### Secondary (MEDIUM confidence)
- `.planning/milestones/v2.1-phases/13-json-assert-engine-admin-api/13-CONTEXT.md` — op matrix, ProblemDetail pointers
- `.planning/phases/18-try-match-dry-run/18-CONTEXT.md` — AttributionPayload reuse

### Tertiary (LOW confidence)
- WireMock / Mockoon OR patterns — mental-model contrast only [CITED: `.planning/research/PITFALLS.md`]

## Metadata

**Confidence breakdown:**
- Standard stack: **HIGH** — zero new deps; extensions only
- Architecture: **HIGH** — clear seam list verified in repo
- Pitfalls: **HIGH** — W3 research + live help text confirms AND-only gap

**Research date:** 2026-08-03  
**Valid until:** 2026-09-03 (stable domain; op matrix frozen)
