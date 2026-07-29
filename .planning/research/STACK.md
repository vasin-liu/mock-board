# Stack Research

**Domain:** mock-board v2.1 — JSON body path asserts (`JSON_ASSERT`) + MatchingRuleFields UX polish  
**Researched:** 2026-07-29  
**Confidence:** HIGH  
**Milestone scope:** Subsequent milestone on shipped stack — **not** greenfield.

> **Verdict:** v2.1 needs **zero new Maven or npm dependencies**. Engine path+op asserts reuse **Jayway JsonPath 3.0.0** (already pinned) + **Jackson 3** `JsonNode` equality (already used by `JSON_EQUAL`/`JSON_SUBSET`). UX polish (tooltips, Collapse help, Form.List assert rows, quick-add) is entirely within **Ant Design 6** + existing React form patterns in `MatchingRuleFields`. Add application types/modules only.

## Baseline (validated — do not re-select)

| Layer | Locked stack | In-repo evidence |
|-------|--------------|------------------|
| Runtime | JDK 21, Spring Boot 4.1.0 | `pom.xml` parent |
| JSON | Jackson 3 (`tools.jackson.*`) | `BodyMatcher`, Boot 4 default |
| Path extract | Jayway JsonPath **3.0.0** + `Jackson3JsonProvider` / `Jackson3MappingProvider` | `pom.xml`, `JsonPathConfig` |
| Admin UI | React 19, Ant Design 6.4.x, Vite 8, TypeScript 6 | `mock-board-ui/package.json` |
| Tests | JUnit Jupiter (Boot test), Vitest + RTL, Playwright | existing suites |

## Recommended Stack

### Core Technologies (v2.1 — keep as-is)

| Technology | Version | Purpose in v2.1 | Why Recommended |
|------------|---------|-----------------|-----------------|
| Jayway JsonPath | **3.0.0** (pinned; latest GA as of 2026-07-29) | Evaluate each assert `path` against request body | Already powers `BodyMatcher.jsonPath` and template `bodyJsonPath`. 3.0.0 is Java 17+ with first-class **Jackson 3** providers — matches Boot 4. No upgrade path exists beyond 3.0.0 today. (HIGH) |
| Jackson 3 ObjectMapper / JsonNode | BOM-managed (Boot 4.1) | `EQ`: parse expected `value` as JSON text → `JsonNode.equals` vs path result; array `CONTAINS` element compare | Same equality model as existing `JSON_EQUAL`. Avoid introducing a second JSON tree library. (HIGH) |
| `java.util.regex.Pattern` | JDK | Assert op `REGEX`: **`matcher.find()`** (partial); keep whole-body `REGEX` on **`matches()`** | No regex library needed. Document the find-vs-matches split in UI help — engine already uses `Pattern` for body `REGEX`. (HIGH) |
| Spring Bean Validation + ProblemDetail | BOM-managed | Save-time validate `asserts[]` (path/op/value); RFC 7807 field pointers | Already used for admin DTOs; extend `BranchConfigValidator` rather than a new validation framework. (HIGH) |
| Ant Design Form / Select / Tooltip / Collapse / Button | **6.4.x** (`antd` ^6.4.5) | Assert Form.List rows; op Select; operator tooltips; collapsible「匹配规则说明」; Query/Header quick-add | Already in app (`MatchingRuleFields` Form.List; `Collapse`/`Tooltip` in CallLogs, cheat sheets). No RHF/Zod migration for this polish. (HIGH) |
| React 19 + Vite 8 + Vitest | locked | Component behavior tests for mode switch, summaries, help, convert | Matches automated-testing rule; no new test runner. (HIGH) |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| *(none new)* | — | — | **Do not add** Hamcrest JsonPath matchers, json-unit, AssertJ-Json, AJV, Monaco-for-JSONPath, or a shared OpenAPI codegen package for this milestone. |
| Existing JsonPath SPI config | in-app `JsonPathConfig` | Keep Jackson 3 providers; default options remain `EnumSet.noneOf(Option)` | Continue catching `PathNotFoundException` → no-match. Do **not** enable `SUPPRESS_EXCEPTIONS` globally without re-testing legacy `JSON_PATH` (changes null/missing semantics). (HIGH) |
| In-app `matchingHelp.ts` / `matchSummaries.ts` | N/A (first-party) | Operator copy + Chinese row summaries kept in sync with `JsonAssertOp` | Prefer plain TS modules over i18n frameworks or CMS for v2.1. Sync via Vitest checklist / shared enum string names. (HIGH) |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| JUnit + `BodyMatcherTest` op matrix | Authoritative semantics for EXISTS / EMPTY / EQ / REGEX-find / etc. | UI help reviewed against this matrix (design gate). |
| `BranchDispatchIT` (failsafe) | ≥2 live dispatch cases (`EXISTS`+`EQ`, `EMPTY`) | Reuse existing IT harness; no Testcontainers change required for assert logic. |
| Vitest + RTL | MatchingRuleFields: mode switch, value visibility, summaries, help, legacy convert | No Playwright **required** for pure editor polish; optional smoke if journey already covers body rules. |
| No Flyway rewrite | Legacy `JSON_PATH` rows stay | Persistence remains document JSON (`MockConfig`); additive `asserts` field — no schema migration dependency. |

## Installation

```bash
# ---- Backend: NO new dependencies ----
# Confirm existing pin only:
#   com.jayway.jsonpath:json-path:3.0.0
# Jackson 3 / validation / JUnit already via spring-boot-starter-*

# ---- Frontend: NO new npm packages ----
# Use existing antd Form.List, Select, Tooltip, Collapse, Button, Typography, Alert
# Add first-party modules under mock-board-ui/src/matching/ (no install)

# Verify only:
cd mock-board-ui && npm ls antd
./mvnw -q dependency:tree -Dincludes=com.jayway.jsonpath:json-path
```

```xml
<!-- Already present — do not duplicate or bump unless a security advisory appears -->
<dependency>
  <groupId>com.jayway.jsonpath</groupId>
  <artifactId>json-path</artifactId>
  <version>3.0.0</version>
</dependency>
```

## Integration Points (where stack meets code)

| Capability | Integration | Stack usage |
|------------|-------------|-------------|
| `JSON_ASSERT` evaluate | `BodyMatcher` + new `JsonAssertOp` | `JsonPath.read` per assert; AND fold; `PathNotFoundException` / non-JSON → false |
| `EQ` | Jackson `ObjectMapper.readTree` + tree equality | Expected `value` is JSON text fragment (`"u1"`, `42`, `{"a":1}`) |
| `CONTAINS` | JDK string + collection membership | String substring **or** element equals (parse JSON if possible) |
| `REGEX` (assert) | `Pattern.compile(value).matcher(stringify).find()` | Distinct from whole-body `REGEX` which uses `matches()` |
| Legacy `JSON_PATH` | Existing `jsonPath(...)` branch unchanged | Closest UI convert target: single `NOT_EMPTY` assert |
| Admin validate | `BranchConfigValidator` | Blank path, empty asserts, value required for EQ/CONTAINS/REGEX, regex length cap |
| Wire shape | `MockConfig.BodyRule` + `asserts[]` | Additive on IMEX `schemaVersion` 1; no new persistence library |
| UX | `MatchingRuleFields` + `EndpointDrawer` | Ant Design only; help module mirrors engine ops |

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| Extend Jayway JsonPath in `BodyMatcher` | Embed WireMock / JsonUnit assert DSL | Never for v2.1 — project explicitly rejects embedding WireMock; would constrain UI/DB model. |
| Jackson `JsonNode.equals` for `EQ` | Deep equals via Gson / json-smart trees | Only if leaving Boot 4 Jackson 3 — do not; providers already Jackson 3. |
| Ant Design Form.List + Tooltip/Collapse | React Hook Form + Zod; Tippy; custom popover | If team later rewrites EndpointDrawer forms globally — out of v2.1 scope; current drawer is Ant Form. |
| First-party `matchingHelp.ts` | Monaco JSONPath language service; full docs site | Overkill for collapsible in-editor help; no Monaco needed for path strings. |
| Keep JsonPath options empty | `Option.DEFAULT_PATH_LEAF_TO_NULL` / `SUPPRESS_EXCEPTIONS` | Only if carefully designing null-as-leaf semantics; would risk changing legacy `JSON_PATH` — avoid unless covered by dedicated regression tests. |
| Pin JsonPath 3.0.0 | Downgrade to 2.x | Breaks Jackson 3 providers; Boot 4 uses `tools.jackson.*`. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| New Maven artifacts for JSON asserts (json-unit, hamcrest-json, rest-assured JsonPath-only helpers in prod) | Duplicate path/eval surface; test-only libs leak into engine | Jayway + Jackson already on classpath |
| New npm packages for tooltips/help (`@floating-ui`, tippy, react-markdown CMS) | Ant Design Tooltip/Collapse already shipped and used | `antd` Tooltip + Collapse |
| React Hook Form / Zod **for this milestone** | Matching editor already Ant Design `Form`; dual form stacks increase cost | Extend `MatchingRuleFields` Form.List |
| Client-side JsonPath library (`jsonpath-plus`, etc.) | Engine is source of truth; client validation of path syntax is optional nicety | Server save validation + runtime no-match |
| Forced Flyway rewrite of `JSON_PATH` | Spec: keep + optional UI convert | Compatibility path + `NOT_EMPTY` convert |
| GraalJS / Handlebars for matching | Matching is deterministic engine code, not user script | `BodyMatcher` Java |
| Changing whole-body `REGEX` to `find()` | Would silently change existing configs | Assert-op `REGEX` = find; document in help |

## Stack Patterns by Variant

**If EQ comparison of JsonPath result types is awkward (Map/List from provider vs JsonNode):**
- Convert path result with `objectMapper.valueToTree(result)` then `equals`, or read expected + actual both as trees.
- Because: Jackson 3 providers may return Maps/Lists; tree equality is the project’s established semantic for JSON_EQUAL.

**If save-time JSONPath syntax check is desired:**
- Compile/parse path with Jayway (`JsonPath.compile`) in `BranchConfigValidator`; invalid → ProblemDetail.
- Because: no extra library; runtime still treats bad paths as no-match.

**If UI wants live path highlight against sample body (out of scope):**
- Defer; would still use server dry-run or client JsonPath — not v2.1.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| `json-path:3.0.0` | Jackson 3 (`tools.jackson.databind` ≥ 3.0.3 per JsonPath docs); JDK 17+ | Repo already configures `Jackson3JsonProvider` / `Jackson3MappingProvider`. (HIGH) |
| `json-path:3.0.0` | Spring Boot 4.1.0 | Not BOM-managed — keep explicit pin. (HIGH) |
| `antd` 6.4.x | React 19 | Tooltip / Collapse / Form.List stable for assert rows. (HIGH) |
| Vitest 4.x | Vite 8 | Existing UI test pipeline. (HIGH) |
| No Flyway bump | Document JSON `asserts` field | Additive field in `MockConfig` JSON; H2/PG jsonb unchanged. (HIGH) |

## Sources

- In-repo `pom.xml` — `json-path:3.0.0`, Boot 4.1.0 parent (HIGH)
- In-repo `JsonPathConfig.java`, `BodyMatcher.java`, `MatchingRuleFields.tsx`, `mock-board-ui/package.json` (HIGH)
- Design: `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` (HIGH)
- Plan: `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — tech stack line lists no new deps (HIGH)
- Maven Central / GitHub json-path/JsonPath — **3.0.0** latest release (2026-02-22); Jackson 3 provider note (HIGH)
- Jayway JsonPath README — `Jackson3JsonProvider` requires `tools.jackson.core:jackson-databind:3.0.3+` (HIGH)

---
*Stack research for: mock-board v2.1 Matching UX + JSON Body Asserts*  
*Researched: 2026-07-29*  
*Confidence: HIGH — no new dependencies; reuse JsonPath 3.0 + Jackson 3 + Ant Design 6*
