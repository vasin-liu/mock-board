# Phase 13: JSON_ASSERT Engine + Admin API - Context

**Gathered:** 2026-07-29
**Status:** Ready for planning
**Mode:** `--auto` (recommended defaults from design + existing admin error patterns)

<domain>
## Phase Boundary

Deliver **engine evaluation + admin save validation** for body type `JSON_ASSERT`: multi-row path+op asserts ANDed together, soft runtime no-match on bad/non-JSON input, and unbroken legacy `JSON_PATH` (no mandatory DB migration).

**In scope:** `BodyMatchType.JSON_ASSERT`, `JsonAssertOp` + `BodyAssert` domain shape, `BodyMatcher` op matrix, `BranchConfigValidator` + ProblemDetail field errors, attribution summary for call logs, unit op-matrix tests + ≥2 dispatch ITs (EXISTS+EQ, EMPTY).

**Out of scope (later phases):** MatchingRuleFields UI / help / legacy convert (Phase 14), Query/Header polish (Phase 15), IMEX docs + full suite closeout (Phase 16).

</domain>

<decisions>
## Implementation Decisions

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

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Product / design (source of truth for op matrix & wire shape)
- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — Assertion model, operators, EQ encoding, soft errors, legacy JSON_PATH, delivery wave 1 = engine+API
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — Task 1–4 (+ IT portion) map to Phase 13; Tasks 5–6 are Phase 14 — do not pull UI into this phase

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — ASSERT-01 … ASSERT-04
- `.planning/ROADMAP.md` — Phase 13 goal + success criteria
- `.planning/PROJECT.md` — v2.1 milestone framing; Key Decisions (legacy keep + convert)

### Prior phase decisions (matching foundation)
- `.planning/milestones/v1.0-phases/03-multidimensional-matching/03-CONTEXT.md` — D-20…D-26 body matching foundation

### Existing code (integration points)
- `src/main/java/com/mockboard/engine/matching/BodyMatcher.java` — extend switch; keep `jsonPath` unchanged
- `src/main/java/com/mockboard/engine/matching/BodyMatchType.java` — add `JSON_ASSERT`
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyRule` record
- `src/main/java/com/mockboard/admin/BranchConfigValidator.java` — save-time assert validation
- `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` + `ImportValidationException.java` — ProblemDetail `errors[]` pattern to mirror
- `src/main/java/com/mockboard/logging/AttributionBuilder.java` — `summarizeBodyRule`
- `src/test/java/com/mockboard/engine/matching/BodyMatcherTest.java` — authoritative op matrix home
- `src/test/java/com/mockboard/dispatch/BranchDispatchIT.java` — dispatch IT target

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `BodyMatcher` + `BodyMatcherTest` — extend with `JSON_ASSERT` case and full op matrix
- `BranchConfigValidator` — already loops branches on save; natural home for assert validation
- `ImportValidationException` + handler — proven `errors[{path,message}]` ProblemDetail shape
- `AttributionBuilder.summarizeBodyRule` — single switch to extend for log readability
- Jayway JsonPath already used by `jsonPath()`; Jackson 3 `ObjectMapper` already used for EQUAL/SUBSET

### Established Patterns
- Soft miss on parse/path failure (`jsonEqual` / `jsonPath` catch → `false`, no throw)
- Body rule is a small immutable record on `MockConfig` / branch; stored in JSON column — additive field is enough (no schema migration)
- Admin validation beyond Bean Validation lives in `BranchConfigValidator`, not only `@Valid`

### Integration Points
- `BranchSelector` → `BodyMatcher.matches(...)` — no API change expected beyond richer rules
- `RouteRegistry.compileBodyRegex` — only whole-body `REGEX` today; assert-level REGEX compile is optional optimization (discretion)
- OpenAPI mapper / IMEX copy `bodyRule()` through — additive `asserts` should pass without Phase 13 UI work

</code_context>

<specifics>
## Specific Ideas

- Design example EQ value encoding: `"value": "\"u1\""` (JSON string containing a quoted JSON string fragment).
- Attribution example target: `body json_assert $.items EMPTY && $.id EQ`.
- Phase 14 help must stay aligned with the `BodyMatcherTest` matrix locked here (EXISTS vs NOT_EMPTY vs legacy JSON_PATH difference is intentional).

</specifics>

<deferred>
## Deferred Ideas

- Body assert UI, Chinese summaries, legacy convert button, collapsible help / tooltips → Phase 14
- Query/Header compact rows + quick-add → Phase 15
- IMEX `schemaVersion` docs + older-runtime fail-clearly wording + full suite green gate → Phase 16
- OR across assert groups / boolean trees → MATCH-F03 (future)
- Try-match / dry-run panel → explicit non-goal
- Forced Flyway rewrite of `JSON_PATH` → rejected

</deferred>

---

*Phase: 13-JSON_ASSERT Engine + Admin API*
*Context gathered: 2026-07-29*
*Auto-mode: all gray areas resolved with recommended defaults*
