# Phase 13: JSON_ASSERT Engine + Admin API - Research

**Researched:** 2026-07-29
**Domain:** Body matching engine (Jayway JsonPath + Jackson 3) + Admin save validation (ProblemDetail `errors[]`)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

### Wire shape & domain model
- **D-01:** Extend `MockConfig.BodyRule` with optional `List<BodyAssert> asserts` (4th record component). Wire shape:
  ```json
  { "type": "JSON_ASSERT", "asserts": [ { "path": "$.items", "op": "EMPTY" }, { "path": "$.user.id", "op": "EQ", "value": "\"u1\"" } ] }
  ```
- **D-02:** For `JSON_ASSERT`, `value` and `semanticMode` are unused (`null`). For legacy `JSON_PATH`, keep `value` = JSONPath string and `asserts == null`. Serde must round-trip both without rewriting historical rows.
- **D-03:** Add `BodyMatchType.JSON_ASSERT` and `JsonAssertOp` enum: `EXISTS | NOT_EXISTS | EMPTY | NOT_EMPTY | EQ | CONTAINS | REGEX`. Record `BodyAssert(String path, JsonAssertOp op, String value)`.

### Operator semantics (engine source of truth)
- **D-04:** Assert rows combine with **AND**. Empty `asserts` list is invalid on save; if encountered at runtime, treat as no-match (`false`).
- **D-05:** Operator meanings (lock for Phase 14 help copy):
  - `EXISTS` — path found and result ≠ JSON `null` (empty `""` / `[]` / `{}` still exist)
  - `NOT_EXISTS` — path missing **or** JSON `null`
  - `EMPTY` — path exists and is empty array, empty object, or empty string only (Number/Boolean → not EMPTY → miss)
  - `NOT_EMPTY` — non-empty string/collection/object; Number/Boolean non-null → match
  - `EQ` — parse expected `value` as JSON text, compare to path result via Jackson `JsonNode.equals` (tree equality; key order ignored, array order sensitive — same as `JSON_EQUAL`)
  - `CONTAINS` — if actual is String → substring; if Collection → element match (parse `value` as JSON when possible, else string); other types → soft no-match
  - `REGEX` — stringify actual, then `Pattern.matcher(...).find()` (partial), **not** full `matches()`
- **D-06:** Legacy `JSON_PATH` keeps existing non-empty semantics in `BodyMatcher.jsonPath` unchanged (null / empty string / empty coll/map → miss; scalars → hit).

### EQ typing (explicit)
- **D-07:** `EQ.value` is a **JSON text fragment** (e.g. `"u1"`, `42`, `true`, `{"a":1}`), not a bare unquoted string. `"42"` (JSON string) ≠ `42` (number). Invalid JSON in `EQ.value` → **save-time reject** (not silent runtime miss).
- **D-08:** `CONTAINS` / `REGEX` `value` is a **plain string** (not re-parsed as JSON object for string ops). Array `CONTAINS` may JSON-parse `value` when it looks like JSON, else string-compare to stringified elements.

### Runtime soft failure
- **D-09:** Non-JSON body, Jayway `PathNotFoundException`, invalid path at runtime, or op type mismatch (e.g. CONTAINS on object) → **branch miss**, never 500. Prefer save-time checks for blank path / missing required value / invalid EQ JSON / REGEX length; do not require full Jayway compile validation on every save if costly.

### Admin validation & ProblemDetail
- **D-10:** Validate on admin create/update inside `BranchConfigValidator` (same save path as branch invariants): `JSON_ASSERT` requires ≥1 assert; each assert needs non-blank `path` + non-null `op`; `value` required for `EQ` / `CONTAINS` / `REGEX`; `REGEX` pattern max length **512** (align Query/Header regex caps).
- **D-11:** Validation failures return RFC 7807 `ProblemDetail` with structured `errors[]` entries `{ "path", "message" }` (same shape as `ImportValidationException` / IMEX). Paths use dotted/indexed pointers into the saved payload, including assert index, e.g. `responses[0].bodyRule.asserts[2].path` or `responses[0].bodyRule.asserts[2].op` / `.value`. Include a stable `code` such as `ASSERT_VALIDATION` (or reuse a dedicated validation exception mirrored on the IMEX handler).
- **D-12:** Do **not** rely on a single free-text `IllegalArgumentException` message alone for assert field errors — UI/Phase 14 needs indexable pointers.

### Attribution
- **D-13:** Update `AttributionBuilder.summarizeBodyRule` for `JSON_ASSERT` to a stable summary like `body json_assert $.items EMPTY && $.id EQ` (path + op pairs joined by `&&`). Miss-level assert index attribution is best-effort / Claude's discretion — not a Phase 13 blocker.

### Persistence & compatibility
- **D-14:** No Flyway rewrite of historical `JSON_PATH` rows. Optional UI convert → `NOT_EMPTY` is Phase 14. IMEX additive/`schemaVersion` docs are Phase 16 — this phase only ensures the domain type serializes so IMEX round-trip is possible later.

### Claude's Discretion
- Exact exception type name (`AssertValidationException` vs extending `ImportValidationException` with new code) — prefer minimal handler churn matching `errors[]` pattern.
- Jayway `Option` defaults for assert reads (null vs throw) as long as EXISTS/NOT_EXISTS semantics above hold.
- Whether `BodyRule.value` is ignored vs must be null when type is `JSON_ASSERT` on save (prefer: ignore if present, do not require clients to omit).

### Deferred Ideas (OUT OF SCOPE)
- Body assert UI, Chinese summaries, legacy convert button, collapsible help / tooltips → Phase 14
- Query/Header compact rows + quick-add → Phase 15
- IMEX `schemaVersion` docs + older-runtime fail-clearly wording + full suite green gate → Phase 16
- OR across assert groups / boolean trees → MATCH-F03 (future)
- Try-match / dry-run panel → explicit non-goal
- Forced Flyway rewrite of `JSON_PATH` → rejected
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| ASSERT-01 | Engine evaluates `JSON_ASSERT` as AND across EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX (REGEX=find; EQ=JSON parse + `JsonNode.equals`) | Extend `BodyMatcher` switch; op matrix in `BodyMatcherTest`; reuse Jayway + Jackson already wired via `JsonPathConfig` |
| ASSERT-02 | Admin create/update accepts `JSON_ASSERT`, validates path/op/value, returns ProblemDetail with pointer to `asserts[i]` | Extend `BranchConfigValidator`; throw `ImportValidationException` with `ASSERT_VALIDATION` + `errors[]` (existing `GlobalExceptionHandler` path) |
| ASSERT-03 | Non-JSON body or bad JSONPath → soft no-match, no 500 | Mirror `jsonEqual`/`jsonPath` catch→false; broaden catch beyond `PathNotFoundException` for assert reads |
| ASSERT-04 | Legacy `JSON_PATH` semantics unchanged; no mandatory DB migration | Do not edit `jsonPath()` body; additive `asserts` field only; serde round-trip test for historical 3-field shape |
</phase_requirements>

## Summary

Phase 13 is a **backend-only** extension of the existing body-matching spine: add `BodyMatchType.JSON_ASSERT` + `BodyAssert` rows, evaluate them with AND in `BodyMatcher`, validate on admin save with indexed ProblemDetail errors, and keep legacy `JSON_PATH` byte-compatible in the JSON config column. No new Maven dependencies are required — Jayway JsonPath 3.0.0, Jackson 3 (`tools.jackson.*`), and the IMEX `ImportValidationException` → `errors[]` handler already exist. [VERIFIED: codebase]

The implementation plan in `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` Tasks 1–4 (+ dispatch IT) maps 1:1 to this phase; Tasks 5–7 (UI) must stay in Phase 14. The critical planning risk is **record constructor fallout** (`BodyRule` gains a 4th component — ~15 `new MockConfig.BodyRule(...)` call sites) and ensuring assert validation does **not** use bare `IllegalArgumentException` (D-12), because today's `BranchConfigValidator` only throws free-text `IllegalArgumentException`. [VERIFIED: codebase]

**Primary recommendation:** Implement in four waves matching the superpowers plan — (1) domain + serde, (2) `BodyMatcher` op matrix + soft miss, (3) `BranchConfigValidator` via `ImportValidationException`/`ASSERT_VALIDATION`, (4) attribution + ≥2 `BranchDispatchIT` cases — without touching UI or Flyway.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `JSON_ASSERT` domain / wire shape | API / Backend | Database / Storage (JSON column) | `MockConfig.BodyRule` lives in persisted JSON document; additive field, no schema migration |
| Op matrix evaluation (AND fold) | API / Backend (mock plane) | — | `BodyMatcher` called from `BranchSelector` on mock dispatch |
| Soft no-match on bad body/path | API / Backend (mock plane) | — | Must never surface as 500 to callers of the mock plane |
| Admin save validation + ProblemDetail | API / Backend (admin plane) | — | `MockEndpointService` → `BranchConfigValidator`; RFC 7807 for UI (Phase 14) |
| Call-log attribution summary | API / Backend | — | `AttributionBuilder.summarizeBodyRule` on hit logging |
| Body assert UI / help | Browser / Client | — | **Out of scope** (Phase 14) |

## Standard Stack

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK | 21 (toolchain: GraalVM 21.0.11 / Zulu 21.0.9) | Compile/runtime | Project `java.version` + `toolchains.xml` [VERIFIED: toolchains.xml / pom.xml] |
| Spring Boot | 4.1.0 | Admin API, ProblemDetail, MVC | Existing app baseline [VERIFIED: pom.xml] |
| Jayway JsonPath | 3.0.0 | Path extract for asserts | Already on classpath; Jackson 3 providers via `JsonPathConfig` [VERIFIED: pom.xml / JsonPathConfig.java] |
| Jackson 3 (`tools.jackson.databind`) | BOM-managed (Boot 4) | EQ tree equality; EQ.value parse; serde | Same as `JSON_EQUAL` / `jsonEqual` [VERIFIED: BodyMatcher.java] |
| JUnit Jupiter | via `spring-boot-starter-test` | Unit op matrix + validator tests | Surefire `**/*Test.java` [VERIFIED: pom.xml] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| AssertJ | via starter-test | Fluent assertions in matrix tests | All new unit tests |
| Spring Boot Test / RestClient | via starter-test | Dispatch ITs | `BranchDispatchIT` pattern (RANDOM_PORT + mock.port) |
| Bean Validation (`@Size(max=512)`) | BOM | Query/Header value caps | Align assert REGEX length to 512 in validator (D-10); do not rely on BV alone for assert rows |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Reuse `ImportValidationException` + `ASSERT_VALIDATION` | New `AssertValidationException` + duplicate handler | More types/handlers; rejected for minimal churn (discretion) |
| Catch `PathNotFoundException` only | Enable `Option.SUPPRESS_EXCEPTIONS` globally | Would change global JsonPath defaults used by templates/`jsonPath`; prefer local try/catch [CITED: github.com/json-path/JsonPath README Option docs] |
| Custom deep-equals | `JsonNode.equals` | Locked by D-05/D-07; already proven in `jsonEqual` |
| New JsonPath library | Stay on Jayway 3.0.0 | No new deps; already Jackson-3-capable |

**Installation:** None — no new Maven coordinates.

**Version verification:** `com.jayway.jsonpath:json-path:3.0.0` present in `pom.xml` and local `~/.m2`; Spring Boot parent `4.1.0`; `java.version=21`. [VERIFIED: pom.xml / m2 cache]

## Package Legitimacy Audit

> No external packages are added in this phase.

| Package | Registry | Age | Downloads | Source Repo | Verdict | Disposition |
|---------|----------|-----|-----------|-------------|---------|-------------|
| — | — | — | — | — | N/A | No installs |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```mermaid
flowchart TD
  AdminUI["Admin client POST/PUT /api/endpoints"] --> MES["MockEndpointService"]
  MES --> BCV["BranchConfigValidator"]
  BCV -->|"valid JSON_ASSERT"| Persist["JPA MockConfig JSON column"]
  BCV -->|"invalid asserts"| IVE["ImportValidationException ASSERT_VALIDATION"]
  IVE --> GEH["GlobalExceptionHandler"]
  GEH --> PD["ProblemDetail code + errors[]"]

  Persist --> Rebuild["RouteRegistry.rebuild"]
  Rebuild --> Table["Immutable RoutingTable"]

  MockReq["Mock-plane HTTP request"] --> Filter["MockDispatchFilter"]
  Filter --> Select["BranchSelector"]
  Select --> BM["BodyMatcher.matches"]
  BM -->|"JSON_ASSERT"| JA["jsonAssert AND fold"]
  JA -->|"path read via Jayway"| Ops["EXISTS/EMPTY/EQ/..."]
  JA -->|"parse/path/op miss"| Miss["return false soft miss"]
  Ops -->|"all true"| Hit["branch hit"]
  Hit --> Attr["AttributionBuilder.summarizeBodyRule"]
```

### Recommended Project Structure

```
src/main/java/com/mockboard/
├── domain/MockConfig.java              # BodyRule + BodyAssert record
├── engine/matching/
│   ├── BodyMatchType.java              # + JSON_ASSERT
│   ├── JsonAssertOp.java               # CREATE
│   └── BodyMatcher.java                # jsonAssert(...)
├── admin/
│   ├── BranchConfigValidator.java      # assert validation
│   ├── ImportValidationException.java  # + CODE_ASSERT_VALIDATION
│   └── GlobalExceptionHandler.java     # already maps errors[]
└── logging/AttributionBuilder.java     # summarizeBodyRule

src/test/java/com/mockboard/
├── domain/BodyRuleJsonAssertSerdeTest.java          # CREATE
├── engine/matching/BodyMatcherTest.java             # op matrix
├── admin/BranchConfigValidatorTest.java             # CREATE
├── logging/AttributionBuilderTest.java              # extend
└── dispatch/BranchDispatchIT.java                   # ≥2 ITs
```

### Pattern 1: Soft-miss body matchers
**What:** Catch parse/path failures and return `false` — never throw into dispatch.
**When to use:** All JSON_* body modes including `JSON_ASSERT`.
**Example:** Existing `jsonEqual` / `jsonPath` in `BodyMatcher` already return `false` on `JacksonException` / `PathNotFoundException`. [VERIFIED: BodyMatcher.java]

### Pattern 2: Structured admin field errors
**What:** Throw `ImportValidationException(detail, code, List<ErrorEntry>)`; handler sets `code` + `errors[{path,message}]`.
**When to use:** Assert validation (ASSERT-02/D-11/D-12) instead of `IllegalArgumentException`.
**Example:** `ImportValidationExceptionHandlerTest` + `GlobalExceptionHandler.handleImportValidation`. [VERIFIED: codebase]

### Pattern 3: Additive JSON document evolution
**What:** Extend records; rely on Jackson missing-property → `null`; `@JsonIgnoreProperties(ignoreUnknown = true)` on `MockConfig`.
**When to use:** `asserts` 4th field without Flyway (D-14). [VERIFIED: MockConfig.java]

### Anti-Patterns to Avoid
- **Bare `IllegalArgumentException` for assert fields:** Breaks Phase 14 indexed error UX (D-12).
- **Changing `jsonPath()` semantics:** Violates ASSERT-04 / D-06.
- **Global JsonPath `SUPPRESS_EXCEPTIONS`:** Risks template/`JSON_PATH` behavior drift; keep defaults in `JsonPathConfig` (`EnumSet.noneOf(Option.class)`). [VERIFIED: JsonPathConfig.java]
- **Whole-body REGEX `matches()` for assert REGEX:** Assert REGEX must use `find()` (D-05); whole-body `BodyMatchType.REGEX` stays `matches()` — do not unify.
- **UI / matchingHelp / convert:** Phase 14 only.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSON tree equality for EQ | Custom recursive compare | `JsonNode.equals` via `ObjectMapper.readTree` / `valueToTree` | Same semantics as `JSON_EQUAL`; key order ignored, array order sensitive [CITED: Jackson JsonNode.equals / Baeldung] |
| JSONPath extraction | Regex/string path parser | Jayway `JsonPath.read` | Already production-wired with Jackson3 providers |
| ProblemDetail `errors[]` | Ad-hoc Map in new exception type | `ImportValidationException` + existing handler | Zero new handler code if code=`ASSERT_VALIDATION` |
| Persist asserts | Flyway table / rewrite | Additive JSON field on `BodyRule` | D-14; historical rows keep working |

**Key insight:** Phase 13 is composition of existing seams (`BodyMatcher`, `BranchConfigValidator`, IMEX ProblemDetail), not a greenfield matcher framework.

## Discretion Recommendations (for planner)

| Discretion item | Recommendation | Confidence |
|-----------------|----------------|------------|
| Exception type | Add `ImportValidationException.CODE_ASSERT_VALIDATION = "ASSERT_VALIDATION"`; throw from `BranchConfigValidator` | HIGH — handler already maps any code + errors[] |
| Jayway Options | Keep global defaults (no Options); catch `PathNotFoundException` per assert read; treat result `null` as NOT_EXISTS | HIGH — matches D-05 and existing `jsonPath` |
| `BodyRule.value` when type=JSON_ASSERT | Ignore if present on save; do not require null | HIGH — locked preference |
| Assert REGEX compile at route index | Optional; on-the-fly `Pattern.compile` in matcher is enough for v1 (whole-body REGEX already compiled in `RouteRegistry.compileBodyRegex`) | MEDIUM |
| Miss-level assert index in attribution | Skip in Phase 13 (not a blocker per D-13) | HIGH |

## Common Pitfalls

### Pitfall 1: Incomplete switch / constructor fallout
**What goes wrong:** Adding `JSON_ASSERT` to enum breaks exhaustive switches; `BodyRule` 4th component breaks ~15 constructors.
**Why it happens:** Java records/enums are closed.
**How to avoid:** Grep `new MockConfig.BodyRule` and `switch (.*BodyMatchType` / `rule.type()`; pass `null` asserts for legacy constructors; fix OpenAPI/IMEX copy paths only if they construct rather than pass-through.
**Warning signs:** Compile errors in `BodyMatcher`, tests, `AttributionBuilder`.

### Pitfall 2: Narrow catch → 500 on mock plane
**What goes wrong:** Only catching `PathNotFoundException` lets `InvalidPathException` / `InvalidJsonException` / `PatternSyntaxException` escape.
**Why it happens:** Current `jsonPath()` already only catches `PathNotFoundException`.
**How to avoid:** In `jsonAssert`, catch broader (`RuntimeException` scoped to JsonPath/Jackson/Pattern, or parent `JsonPathException` + `JacksonException` + `PatternSyntaxException`) and return `false` (ASSERT-03/D-09). Do **not** change legacy `jsonPath` catch set unless adding a regression-safe widen that preserves ASSERT-04.
**Warning signs:** IT with malformed JSON body returns 500 instead of fallback/default branch.

### Pitfall 3: EQ value typing confusion
**What goes wrong:** Treating EQ value as bare string (`u1`) instead of JSON text (`"u1"`); `"42"` vs `42` mismatch.
**Why it happens:** Wire encoding is easy to mis-document.
**How to avoid:** Save-time `objectMapper.readTree(assert.value())`; unit tests cover string vs number; reject invalid JSON at save (D-07).
**Warning signs:** Serde/IT fixtures use unquoted strings for EQ.

### Pitfall 4: EXISTS vs NOT_EMPTY vs legacy JSON_PATH drift
**What goes wrong:** Implementing EXISTS as “non-empty” collapses three intentional semantics.
**Why it happens:** Similar names; Phase 14 help depends on matrix.
**How to avoid:** Matrix tests: empty `""`/`[]`/`{}` → EXISTS true, EMPTY true, NOT_EMPTY false, legacy JSON_PATH false.
**Warning signs:** Single shared helper used for both EXISTS and JSON_PATH.

### Pitfall 5: Validator still throwing IllegalArgumentException
**What goes wrong:** ASSERT-02 appears “validated” but API returns detail string without `errors[]` / assert index.
**How to avoid:** Collect `ErrorEntry` list with paths like `responses[{i}].bodyRule.asserts[{j}].path`; throw once with all errors (or first batch — prefer accumulate all assert errors in one response).
**Warning signs:** Unit test only asserts exception message text.

### Pitfall 6: Array CONTAINS element compare type mismatch
**What goes wrong:** String `"1"` vs number `1` in array elements.
**Why it happens:** D-08 “parse as JSON if possible”.
**How to avoid:** Try `readTree(value)`; on failure compare `String.valueOf(element)`; document in matrix tests.
**Warning signs:** Flaky expectations around numeric array elements.

## Code Examples

### Domain wire shapes (locked)

```json
// JSON_ASSERT
{
  "type": "JSON_ASSERT",
  "asserts": [
    { "path": "$.items", "op": "EMPTY" },
    { "path": "$.user.id", "op": "EQ", "value": "\"u1\"" }
  ]
}

// Legacy JSON_PATH (asserts absent/null)
{ "type": "JSON_PATH", "value": "$.a", "semanticMode": "EQUAL" }
```

### BodyMatcher JSON_ASSERT skeleton

```java
// Source: project BodyMatcher patterns + D-04..D-09
case JSON_ASSERT -> jsonAssert(rule, snapshot, objectMapper);

private static boolean jsonAssert(MockConfig.BodyRule rule, BodySnapshot snapshot, ObjectMapper om) {
    List<MockConfig.BodyAssert> asserts = rule.asserts();
    if (asserts == null || asserts.isEmpty()) {
        return false; // D-04 runtime
    }
    try {
        // optional: om.readTree(snapshot.decodedText()) to fail fast on non-JSON
        for (MockConfig.BodyAssert a : asserts) {
            if (!evalOne(a, snapshot.decodedText(), om)) {
                return false;
            }
        }
        return true;
    } catch (Exception ex) { // narrow to JsonPath/Jackson in implementation
        return false;
    }
}

// EXISTS: found && result != null
// NOT_EXISTS: PathNotFoundException || result == null
// EMPTY: List/Map/String empty only
// NOT_EMPTY: non-empty coll/map/string OR Number/Boolean
// EQ: om.valueToTree(result).equals(om.readTree(a.value()))
// CONTAINS: String.contains OR collection element match
// REGEX: Pattern.compile(a.value()).matcher(String.valueOf(result)).find()
```

### Admin validation → ProblemDetail

```java
// Source: ImportValidationException + GlobalExceptionHandler (verified)
List<ImportValidationException.ErrorEntry> errors = new ArrayList<>();
// ...
errors.add(new ImportValidationException.ErrorEntry(
    "responses[" + bi + "].bodyRule.asserts[" + ai + "].value",
    "EQ value must be valid JSON text"));
throw new ImportValidationException(
    "Assert validation failed",
    ImportValidationException.CODE_ASSERT_VALIDATION, // add constant
    errors);
```

### Attribution summary (D-13)

```java
// Target: "body json_assert $.items EMPTY && $.id EQ"
case JSON_ASSERT -> {
    if (bodyRule.asserts() == null || bodyRule.asserts().isEmpty()) {
        yield "body json_assert";
    }
    String parts = bodyRule.asserts().stream()
        .map(a -> a.path() + " " + a.op().name())
        .collect(Collectors.joining(" && "));
    yield "body json_assert " + parts;
}
```

### Op matrix cells that MUST appear in BodyMatcherTest

| Fixture body | Path | Op | Expected |
|--------------|------|-----|----------|
| `{"a":{}}` | `$.a` | EXISTS | true |
| `{"a":null}` / missing | `$.a` / `$.missing` | NOT_EXISTS | true |
| `{"a":[]}` / `{}` / `""` | path | EMPTY | true |
| `{"n":1}` / `{"b":true}` | path | EMPTY | false |
| same scalars | path | NOT_EMPTY | true |
| `{"id":"u1"}` | `$.id` | EQ value `"\"u1\""` | true |
| `{"id":42}` | `$.id` | EQ value `"\"42\""` | false |
| string/array | — | CONTAINS | substring / element |
| any | — | REGEX | `find` not `matches` |
| `not-json` | — | any | false |
| asserts=[] | — | — | false |
| legacy JSON_PATH | empty/`null`/missing | — | unchanged false |

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Single `JSON_PATH` non-empty check | `JSON_ASSERT` path+op rows | Phase 13 (this milestone) | Express exists/empty/eq/regex without empty-trap paths |
| Free-text `IllegalArgumentException` for branch invariants | Structured `errors[]` for asserts | Phase 13 for asserts (IMEX already had pattern) | Phase 14 can bind field errors |
| Nashorn / custom JSONPath | Jayway 3 + Jackson 3 providers | v1.0 Phase 3 | Keep; do not replace |

**Deprecated/outdated:**
- Treating Phase 13 as requiring UI convert of `JSON_PATH` — deferred to Phase 14.
- Forced Flyway rewrite — rejected (D-14).

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Jackson record deserialization maps missing `asserts` to `null` without custom mixin | Architecture / ASSERT-04 | Need `@JsonProperty` / custom deserializer; covered by serde Wave 0 test |
| A2 | Accumulating all assert field errors in one ProblemDetail is preferred over fail-fast first error | Pitfall 5 | UX only; either OK if pointers correct |
| A3 | `objectMapper.valueToTree(jaywayResult)` equals `readTree(eqValue)` for Jackson3JsonProvider Map/List results | Code Examples EQ | May need `readTree(writeValueAsString(result))` bridge — matrix tests will force correct conversion |

**If wrong:** Serde/EQ unit tests fail early in Wave 1–2; adjust conversion helper before shipping.

## Open Questions (RESOLVED)

1. **Should legacy `jsonPath()` catch be widened for ASSERT-03-style safety?**
   - What we know: Today only `PathNotFoundException`; invalid JSON body may throw other JsonPath errors.
   - What's unclear: Whether production has seen 500s from bad bodies on `JSON_PATH`.
   - **RESOLVED:** Do **not** change `jsonPath` in Phase 13 unless a regression test proves 500; implement broad soft-miss only in `jsonAssert` (plans 13-02). Optionally file follow-up tech debt.

2. **Fail-fast vs accumulate validation errors?**
   - **RESOLVED:** Accumulate all assert errors for one branch (or all branches) into one `errors[]` — better for Phase 14 forms (plan 13-03). [ASSUMED]

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK 21 (toolchain) | Compile/test | ✓ | GraalVM 21.0.11+9.1 / Zulu 21.0.9 | Use `mvn -t toolchains.xml` / build.ps1 |
| Maven wrapper | Builds | ✓ | 3.9.3 | — |
| Jayway json-path | Engine | ✓ | 3.0.0 (m2 cached) | — |
| Default `JAVA_HOME` in agent shell | Ad-hoc `java` | ✗ (points to JDK 8) | 8.0.472 | Always use toolchain/build scripts — do not rely on bare `java` |

**Missing dependencies with no fallback:** none for this phase (code-only + existing stack).

**Missing dependencies with fallback:** shell `JAVA_HOME=8` — use project toolchain.

Step 2.6 note: Phase is code/config-only relative to external services; Docker/Testcontainers only needed if running full failsafe suite locally (existing IT infra).

## Validation Architecture

> `workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (via `spring-boot-starter-test`, Boot 4.1 / JUnit 6 lineage) |
| Config file | `pom.xml` surefire/failsafe |
| Quick run command | `./mvnw -t toolchains.xml -q -Dtest=BodyMatcherTest,BodyRuleJsonAssertSerdeTest,BranchConfigValidatorTest,AttributionBuilderTest test` |
| Full suite command | `./mvnw -t toolchains.xml -q test` then `./mvnw -t toolchains.xml -q -Dit.test=BranchDispatchIT verify` (or project `build.ps1` equivalent) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| ASSERT-01 | Op matrix AND fold | unit | `./mvnw -t toolchains.xml -Dtest=BodyMatcherTest test` | ✅ extend `BodyMatcherTest.java` |
| ASSERT-01 | Live EXISTS+EQ / EMPTY dispatch | IT | `./mvnw -t toolchains.xml -Dit.test=BranchDispatchIT#jsonAssert* verify` | ❌ add methods to `BranchDispatchIT` |
| ASSERT-02 | Empty asserts / blank path / missing EQ value / REGEX>512 | unit | `./mvnw -t toolchains.xml -Dtest=BranchConfigValidatorTest test` | ❌ Wave 0 create |
| ASSERT-02 | ProblemDetail `code`+`errors[].path` includes `asserts[i]` | unit | Handler test or MockMvc admin save | ❌ extend handler test or add API test |
| ASSERT-03 | Non-JSON / bad path → false, no throw | unit | `BodyMatcherTest` | ❌ add cases |
| ASSERT-04 | Legacy JSON_PATH serde + semantics | unit | `BodyRuleJsonAssertSerdeTest` + existing `jsonPathMatch` | ❌ serde file; ✅ keep `jsonPathMatch` |

### Sampling Rate
- **Per task commit:** quick unit set above for touched classes
- **Per wave merge:** full surefire for matching/admin/logging packages
- **Phase gate:** unit matrix green + ≥2 dispatch IT methods green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — ASSERT-04 round-trip
- [ ] `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java` — ASSERT-02 (file does not exist today)
- [ ] Extend `BodyMatcherTest` with full op matrix — ASSERT-01/03
- [ ] Extend `AttributionBuilderTest` for `json_assert` summary — D-13
- [ ] Add ≥2 methods to `BranchDispatchIT` — roadmap success criteria
- [ ] Add `CODE_ASSERT_VALIDATION` + unit covering ProblemDetail mapping (reuse `ImportValidationExceptionHandlerTest` pattern)

*(No new test framework install required.)*

## Security Domain

> `security_enforcement` enabled; ASVS level 1 in config.

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Admin auth not in this phase |
| V3 Session Management | no | — |
| V4 Access Control | no | Plane isolation unchanged |
| V5 Input Validation | yes | `BranchConfigValidator` + EQ JSON parse + REGEX length ≤512 |
| V6 Cryptography | no | — |
| V7 Error Handling | yes | Soft miss on mock plane; ProblemDetail without stack traces (`server.error.include-stacktrace=never`) |

### Known Threat Patterns for body asserts / JsonPath

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| ReDoS via assert REGEX | Denial of Service | Max length 512; save-time length check; soft-miss on compile failure at runtime |
| Oversized assert lists / bodies | Denial of Service | Existing body size caps (`@Size` on BodyRule.value / branch body); consider reasonable asserts list size in validator if abused [ASSUMED — optional cap e.g. 32] |
| Error leakage (stack / internal path) | Information Disclosure | Soft miss; ProblemDetail detail messages only; no stack to client |
| Invalid JSON / path as attack on availability | Denial of Service | Catch → false; never 500 on mock plane |

## Project Constraints (from .cursor/rules/)

From `.cursor/rules/automated-testing.mdc` (alwaysApply):

- All new **features** and **UI behavior** must include automated tests in the same change.
- **Backend**: JUnit (`*Test.java`), integration (`*IT.java` via failsafe).
- **Frontend**: Vitest + RTL; Playwright for journeys — **N/A for Phase 13** (no UI).
- Pure visual style checks not required.
- Interactive/API behavior still requires tests (save validation, soft miss, dispatch).
- Do not mark work complete without passing tests; bug fixes need regression tests.

Planner must include unit + IT coverage for ASSERT-01..04 in the same plans that implement them.

## Implementation Task Map (planner shortcut)

Align with superpowers plan Tasks 1–4 + IT (not Tasks 5–7):

| Wave | Deliverable | Files | Req |
|------|-------------|-------|-----|
| 1 | Domain types + serde | `JsonAssertOp`, `BodyMatchType`, `MockConfig.BodyAssert`/`BodyRule`, ctor call sites, `BodyRuleJsonAssertSerdeTest` | ASSERT-04 |
| 2 | Matcher + matrix | `BodyMatcher`, `BodyMatcherTest` | ASSERT-01, ASSERT-03 |
| 3 | Admin validation | `BranchConfigValidator`, `ImportValidationException` code, `BranchConfigValidatorTest`, optional handler test | ASSERT-02 |
| 4 | Attribution + IT | `AttributionBuilder`, `AttributionBuilderTest`, `BranchDispatchIT` (≥2) | D-13 + success criteria |

## Sources

### Primary (HIGH confidence)
- Codebase: `BodyMatcher.java`, `JsonPathConfig.java`, `BranchConfigValidator.java`, `ImportValidationException.java`, `GlobalExceptionHandler.java`, `AttributionBuilder.java`, `BranchDispatchIT.java`, `MockConfig.java`, `pom.xml`, `toolchains.xml`
- Locked: `.planning/phases/13-json-assert-engine-admin-api/13-CONTEXT.md` D-01..D-14
- Design: `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md`
- Plan: `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` Tasks 1–4 + IT
- Requirements: `.planning/REQUIREMENTS.md` ASSERT-01..04
- Prior foundation: `.planning/milestones/v1.0-phases/03-multidimensional-matching/03-CONTEXT.md` D-20..D-26

### Secondary (MEDIUM confidence)
- Jayway Option semantics (`DEFAULT_PATH_LEAF_TO_NULL` leaf-only; `SUPPRESS_EXCEPTIONS` for full soft null) — [CITED: github.com/json-path/JsonPath / StackOverflow discussions]
- Jackson `JsonNode.equals` key-order-insensitive / array-order-sensitive — [CITED: Jackson JsonNode Javadoc / Baeldung compare guide]

### Tertiary (LOW confidence)
- Optional asserts-list size cap for DoS — [ASSUMED]
- Prefer accumulate-all validation errors — [ASSUMED]

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new deps; versions pinned in repo
- Architecture: HIGH — integration points read in source; locked decisions clear
- Pitfalls: HIGH — derived from current catch/validator patterns and record fallout

**Research date:** 2026-07-29
**Valid until:** 2026-08-28 (stable backend domain; revisit if Jackson/JsonPath major bump)
