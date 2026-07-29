# Matching UX + JSON Body Asserts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** JSON body path asserts (exists/empty/eq/regex/…) plus Query/Header match polish and in-editor help, without breaking legacy `JSON_PATH`.

**Architecture:** `BodyMatchType.JSON_ASSERT` + `BodyRule.asserts[]` (`path` + `JsonAssertOp` + optional `value`). `BodyMatcher` AND-evaluates via Jayway. Upgrade `MatchingRuleFields` + `matchingHelp`. Keep whole-body modes and legacy `JSON_PATH`.

**Tech Stack:** JDK 21, Spring Boot 4.1, Jackson 3, Jayway JsonPath, JUnit 5, React 19, Ant Design 6, Vitest.

**Spec:** `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`

## Global Constraints

- Legacy `JSON_PATH` semantics unchanged (non-empty path result).
- Assert rows AND together.
- `REGEX` uses **find** (partial), not full `matches()`.
- `EQ` value = JSON text; `CONTAINS`/`REGEX` = plain string (array CONTAINS: parse JSON if possible).
- Help must match `BodyMatcherTest` op matrix.
- No drawer IA redesign, try-match, forced DB migration, AUTH/PROXY/STATE.
- Automated tests required for engine + UI.

## File map

| File | Role |
|------|------|
| `src/main/java/com/mockboard/engine/matching/JsonAssertOp.java` | CREATE |
| `src/main/java/com/mockboard/engine/matching/BodyMatchType.java` | ADD `JSON_ASSERT` |
| `src/main/java/com/mockboard/domain/MockConfig.java` | `BodyAssert` + `asserts` |
| `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` | Evaluate |
| `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` | Matrix |
| `src/main/java/com/mockboard/admin/BranchConfigValidator.java` | Save validation |
| `src/main/java/com/mockboard/logging/AttributionBuilder.java` | Summary |
| `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java` | IT |
| `mock-board-ui/src/api/endpoints.ts` | TS types |
| `mock-board-ui/src/matching/matchingHelp.ts` | Help |
| `mock-board-ui/src/matching/matchSummaries.ts` | Summaries |
| `mock-board-ui/src/components/MatchingRuleFields.tsx` | UI |
| `mock-board-ui/src/components/MatchingRuleFields.test.tsx` | Vitest |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | Wire-up |


---

### Task 1: Domain types

**Produces:** `JsonAssertOp`, `JSON_ASSERT`, `BodyAssert`, `BodyRule(..., asserts)`.

- [ ] **Step 1:** Create failing `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — round-trip `JSON_ASSERT` with two asserts; legacy `{"type":"JSON_PATH","value":"$.a","semanticMode":"EQUAL"}` deserializes with `asserts == null`. Use project Jackson mapper pattern.
- [ ] **Step 2:** `./mvnw -q -Dtest=BodyRuleJsonAssertSerdeTest test` — expect FAIL.
- [ ] **Step 3:** Add `JsonAssertOp` (`EXISTS|NOT_EXISTS|EMPTY|NOT_EMPTY|EQ|CONTAINS|REGEX`); add `JSON_ASSERT` to `BodyMatchType`; add `BodyAssert(path, op, value)`; extend `BodyRule` with `List<BodyAssert> asserts`. Grep `new MockConfig.BodyRule` and pass `null` as 4th arg at all call sites.
- [ ] **Step 4:** Serde test PASS.
- [ ] **Step 5:** Commit `feat: add JSON_ASSERT body rule domain types`.

### Task 2: BodyMatcher evaluation

- [ ] **Step 1:** Extend `BodyMatcherTest`: EXISTS on empty `{}`; NOT_EXISTS missing/null; EMPTY/NOT_EMPTY for `[]`/`{}`/`""`; EQ+CONTAINS+REGEX AND; array CONTAINS; non-JSON body false; empty asserts false; legacy JSON_PATH unchanged.
- [ ] **Step 2:** `./mvnw -q -Dtest=BodyMatcherTest test` — FAIL.
- [ ] **Step 3:** Implement `case JSON_ASSERT -> jsonAssert(...)`:
  - EXISTS: found && != null
  - NOT_EXISTS: missing || null
  - EMPTY: empty List/Map/String
  - NOT_EMPTY: non-empty coll/map/string; Number/Boolean → true
  - EQ: parse value as JSON; `JsonNode.equals`
  - CONTAINS: string substring or collection element match
  - REGEX: `Pattern.compile(value).matcher(String.valueOf(result)).find()`
  - Keep existing `jsonPath` behavior unchanged
- [ ] **Step 4:** PASS.
- [ ] **Step 5:** Commit `feat: evaluate JSON_ASSERT body matching operators`.

### Task 3: Save-time validation

- [ ] **Step 1:** `BranchConfigValidatorTest` — empty asserts / blank path / EQ without value throw; valid OK.
- [ ] **Step 2:** FAIL.
- [ ] **Step 3:** In `BranchConfigValidator.validate` loop, validate `JSON_ASSERT` (≥1 assert; path/op required; value required for EQ/CONTAINS/REGEX; regex max 512).
- [ ] **Step 4:** PASS.
- [ ] **Step 5:** Commit `feat: validate JSON_ASSERT body rules on admin save`.

### Task 4: Attribution summary

- [ ] **Step 1:** `AttributionBuilderTest` expects summary like `body json_assert $.items EMPTY && $.id EQ`.
- [ ] **Step 2:** FAIL → update `summarizeBodyRule` for `JSON_ASSERT`.
- [ ] **Step 3:** PASS → commit `feat: attribute JSON_ASSERT body rules in call logs`.


### Task 5: Frontend types + mappers

**Produces:** TS `JsonAssertOp`, `BodyAssert`, `BodyMatchType` includes `JSON_ASSERT`; `buildBodyRule(mode, value, asserts?)`; `bodyRuleToForm`; `matchSummaries.ts`.

- [ ] **Step 1:** Vitest in `MatchingRuleFields.test.tsx` — build/load `JSON_ASSERT`; legacy `JSON_PATH` form mapping.
- [ ] **Step 2:** `cd mock-board-ui && npx vitest run src/components/MatchingRuleFields.test.tsx` — FAIL.
- [ ] **Step 3:** Update `endpoints.ts`; extend mappers (3rd arg optional); add summaries e.g. `query.id 精确 = "42"`, `$.items 为空`.
- [ ] **Step 4:** Vitest PASS.
- [ ] **Step 5:** Commit `feat(ui): types and mappers for JSON_ASSERT body rules`.

### Task 6: Body assert UI + in-editor help

- [ ] **Step 1:** Vitest — select 路径断言, add row, see summary; Collapse `匹配规则说明` visible; convert legacy JSON_PATH → single `NOT_EMPTY` assert.
- [ ] **Step 2:** FAIL.
- [ ] **Step 3:** Create `matchingHelp.ts` (EXISTS vs NOT_EMPTY vs legacy JSON_PATH; REGEX=find; EMPTY=`[]`/`{}`/`""`). Body Select adds JSON_ASSERT; Form.List path/op/value (value hidden unless needed); legacy Alert + convert button; per-tab Collapse help; wire `EndpointDrawer` load/save.
- [ ] **Step 4:** `npx vitest run src/components/MatchingRuleFields.test.tsx src/components/EndpointDrawer.test.tsx` PASS.
- [ ] **Step 5:** Commit `feat(ui): JSON_ASSERT editor and matching help`.

### Task 7: Query/Header row polish

- [ ] **Step 1:** Vitest — quick-add exact/present; PRESENT hides value; summary shown.
- [ ] **Step 2:** FAIL → compact rows + quick-add buttons + summaries in `RuleListFields`.
- [ ] **Step 3:** PASS → commit `feat(ui): faster Query/Header match row editing`.

### Task 8: Dispatch IT + green suite

- [ ] **Step 1:** Add `BranchDispatchIT#jsonAssertExistsAndEqHitsBranch` — admin create with JSON_ASSERT, mock POST hit/miss.
- [ ] **Step 2:** Run `./mvnw -q -Dtest=BodyMatcherTest,BodyRuleJsonAssertSerdeTest,BranchConfigValidatorTest,AttributionBuilderTest test` and the IT via repo failsafe pattern.
- [ ] **Step 3:** Fix any `BodyRule` ctor fallout in OpenAPI/IMEX tests only (no schemaVersion bump).
- [ ] **Step 4:** Commit `test: BranchDispatchIT for JSON_ASSERT matching`.

---

## Spec coverage

| Spec item | Task |
|-----------|------|
| Operators + AND | 2 |
| Legacy JSON_PATH | 2, 6 |
| Convert → NOT_EMPTY | 6 |
| Validation | 3 |
| Attribution | 4 |
| Query/Header polish | 5, 7 |
| In-editor help | 6 |
| Whole-body modes retained | 6 |
| IT | 8 |

## Self-review

- Value encoding locked in Global Constraints (no TBD).
- Task 1 must update all `BodyRule` constructors.
- Optional 3rd arg on `buildBodyRule` keeps whole-body paths working.
