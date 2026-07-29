# Pitfalls Research

**Domain:** Matching UX + JSON body asserts on a live mock engine (v2.1 additive change to shipped v2.0)
**Researched:** 2026-07-29
**Confidence:** HIGH (grounded in approved design + current `BodyMatcher` / `MatchingRuleFields` / IMEX schemaVersion 1)

> **Milestone scope only:** v2.1 Matching UX + JSON Body Asserts. Not a rehash of v1/v2 greenfield pitfalls (port isolation, GraalJS sandbox, virtual-thread pinning, etc.).
>
> **Delivery waves (prevention owners):**
> **W1** Engine + API (`JSON_ASSERT`, validation, `BodyMatcherTest`) · **W2** Body assert UI + help/tooltips · **W3** Query/Header polish · **W4** Legacy `JSON_PATH` + IMEX smoke

## Critical Pitfalls

### Pitfall 1: Collapsing EXISTS / NOT_EMPTY / legacy JSON_PATH into one mental model

**What goes wrong:**
Implementers (or help copy) treat “path has a value” as one operator. Users then convert legacy `JSON_PATH` to `EXISTS`, or document them as equivalent. Configs that previously failed on `""` / `[]` / `{}` suddenly match (or the reverse), silently changing which branch wins on a shared server.

**Why it happens:**
Today’s `BodyMatcher.jsonPath` is already a **non-empty** check (null / missing / empty string / empty collection / empty map → miss; scalars → hit). Design adds both `EXISTS` (empty containers still exist) and `NOT_EMPTY` (closest to legacy). The names invite synonym thinking; optional convert defaults to `NOT_EMPTY`, not `EXISTS`.

**How to avoid:**
- Keep three distinct semantics in engine + help matrix; never alias operators.
- Convert button → single `NOT_EMPTY` row only; help must say convert is “closest”, not “identical to EXISTS”.
- Golden tests: `$.x` on `{"x":""}`, `{"x":[]}`, `{"x":{}}`, `{"x":null}`, missing — for `JSON_PATH`, `EXISTS`, `NOT_EMPTY`, `EMPTY`, `NOT_EXISTS`.

**Warning signs:**
Help tooltip reuses the same sentence for EXISTS and NOT_EMPTY; convert UI copy says “等价”; PR changes `jsonPath` while adding asserts; missing matrix rows for `[]`/`{}`/`""`.

**Phase to address:** **W1** (engine matrix) + **W2** (help/convert copy) + **W4** (convert UX).

---

### Pitfall 2: EMPTY / NOT_EMPTY undefined for null, missing, and scalars

**What goes wrong:**
`EMPTY` accidentally treats missing path or JSON `null` as empty (or as not empty). `NOT_EMPTY` rejects non-null scalars (`42`, `true`) that design says count as not-empty. Branches flicker between hit/miss depending on JsonPath “null vs absent” quirks.

**Why it happens:**
Jayway can return `null` for both missing and explicit null depending on config; empty string vs empty array vs empty object are three JVM types. Developers copy “isEmpty()” without a type switch, or reuse the legacy `jsonPath` method for new ops.

**How to avoid:**
- Spec table as code: EMPTY = path exists ∧ (empty `List` | empty `Map` | empty `String`); missing/null → not EMPTY; NOT_EMPTY = exists ∧ non-empty coll/map/string **or** Number/Boolean.
- Do **not** call through legacy `jsonPath()` for new ops — separate evaluators.
- Document EMPTY as `[]` / `{}` / `""` only in help; negative examples for `null` and missing.

**Warning signs:**
One helper method shared by JSON_PATH and EMPTY; tests omit `null` vs absent; JsonPath configured with `DEFAULT_PATH_LEAF_TO_NULL` without documenting effect on NOT_EXISTS.

**Phase to address:** **W1**.

---

### Pitfall 3: REGEX assert uses `matches()` (or help says “全匹配”)

**What goes wrong:**
Assert `REGEX` is implemented with `Pattern.matcher(...).matches()` (full string), while design requires **find** (partial). Patterns that “worked in the editor help examples” fail at runtime — or worse, whole-body `BodyMatchType.REGEX` (today: `matches()`) and assert REGEX diverge without documentation, so users apply the wrong mental model across tabs.

**Why it happens:**
Existing `BodyMatcher.matchesRegex` already uses **full** `matches()` for whole-body REGEX. Copy-paste into assert evaluation is the default. Frontend Query/Header REGEX may also differ. Help authors write “正则匹配” without saying find vs matches.

**How to avoid:**
- Assert REGEX: `Pattern.compile(value).matcher(String.valueOf(result)).find()` only.
- Help + tooltip: explicit “部分匹配（find），非整串 matches”; contrast with whole-body body REGEX if it remains full-match.
- Unit test: pattern `\\d+` against `"id=42"` → assert REGEX hit; full-anchored-only patterns documented as needing `^...$` if full match desired.

**Warning signs:**
Assert path reuses `matchesRegex`; help says “完全匹配”; no test where substring matches but whole string would not.

**Phase to address:** **W1** + **W2** (help must not drift from engine).

---

### Pitfall 4: EQ value encoding — bare strings vs JSON fragments

**What goes wrong:**
UI stores `u1` instead of `"u1"`; engine JSON-parses expected value and fails (or silently no-matches). Numbers become strings (`"42"` vs `42`); objects typed without braces never equal path results. Users blame “matching broken” after save-time accepted the row.

**Why it happens:**
Wire contract: EQ `value` is a **JSON text fragment** compared via Jackson tree equality. Form inputs default to plain text. CONTAINS/REGEX use plain strings — easy to mix encoding rules in one `value` field.

**How to avoid:**
- Save validation: for EQ, attempt `objectMapper.readTree(value)`; invalid JSON → ProblemDetail on `asserts[i].value`.
- UI: placeholder examples (`"u1"`, `42`, `true`, `{"a":1}`); summary shows encoded form; optional “string” quick-fill that wraps quotes.
- Do not auto-quote on the engine side — that hides errors and breaks intentional number/bool/object EQ.

**Warning signs:**
Vitest fixtures use bare `u1` and still expect hit; no validator test for invalid EQ JSON; placeholder says “期望值” with no encoding hint.

**Phase to address:** **W1** (validation) + **W2** (form UX).

---

### Pitfall 5: Help / tooltip drift from engine (and from Query/Header)

**What goes wrong:**
In-editor「匹配规则说明」and operator tooltips describe semantics that tests do not enforce. Ship looks polished; production mismatches train users to distrust the product. Dual sources (`matchingHelp.ts` prose vs `BodyMatcher` / `BodyMatcherTest`) diverge after the first follow-up PR.

**Why it happens:**
Help is written once from the design doc, then engine edge cases are fixed in Java only. No checklist ties UI operator enums to `JsonAssertOp`. Query PRESENT/ABSENT vs body EXISTS/NOT_EXISTS invite parallel wrong copy.

**How to avoid:**
- Treat `BodyMatcherTest` op matrix as **source of truth**; help review is a W2 exit criterion against that matrix.
- Single module `matchingHelp.ts`; operator keys mirror Java enum names; add a lightweight Vitest (or comment checklist in plan) that every `JsonAssertOp` has help text.
- Prefer short positive + negative example per op over long prose.

**Warning signs:**
Help mentions operators not in enum; enum value without tooltip; engine fix PR with no help/test update.

**Phase to address:** **W2** (primary) — recheck whenever **W1** matrix changes.

---

### Pitfall 6: Forced migration or rewrite of historical JSON_PATH

**What goes wrong:**
A Flyway job or save-hook rewrites all `JSON_PATH` → `JSON_ASSERT`/`NOT_EMPTY`. Mixed-version deploys, exported packages, or rollback leave some nodes unable to load; attribution/logs change overnight; teams lose the ability to keep exact legacy behavior if convert was lossy relative to custom expectations.

**Why it happens:**
“Clean up the enum” feels tidy after adding asserts. IMEX round-trips look simpler with one body type. Design explicitly forbids mandatory rewrite.

**How to avoid:**
- No Flyway data rewrite for body rules in v2.1.
- Persistence: old rows keep `type=JSON_PATH`; engine path unchanged.
- Optional UI convert only; leave DB untouched until user saves.
- Serde tests: legacy JSON without `asserts` still loads (`asserts == null`).

**Warning signs:**
Migration scripts touching `body_rule` / config JSON; admin update auto-converts on GET; “cleanup” PR removing `JSON_PATH` from enum.

**Phase to address:** **W1** (keep enum + evaluator) + **W4** (convert is opt-in only).

---

### Pitfall 7: IMEX / older runtimes silently drop or mis-parse JSON_ASSERT

**What goes wrong:**
Export from a v2.1 node includes `type: JSON_ASSERT`. Older v2.0 runtime imports with schemaVersion still `1`, Jackson fails enum deserialization mid-import, or unknown fields are ignored and branches lose body rules — mocks “import OK” but never match. Conversely, new code rejects valid legacy packages.

**Why it happens:**
Design keeps **additive** schemaVersion 1 (no bump). Without explicit unknown-type handling, failure modes are opaque. OpenAPI import path may construct `BodyRule` with a new arity and break call sites.

**How to avoid:**
- Document: packages with `JSON_ASSERT` require a runtime that understands it; import must **fail clearly** (ProblemDetail), not strip body rules.
- Do not bump schemaVersion solely for asserts; do not invent a second package format.
- W4 IMEX smoke: export endpoint with asserts → import on same build; note older-runtime failure expectation in docs/help.
- Grep all `new BodyRule(` / OpenAPI mappers after arity change; keep OpenAPI drafts **not** emitting `JSON_ASSERT` this milestone.

**Warning signs:**
Import success with null body rules; enum `valueOf` without friendly error; failing OpenAPI/IMEX tests “fixed” by dropping asserts field.

**Phase to address:** **W1** (wire shape) + **W4** (IMEX smoke + docs).

---

### Pitfall 8: UI mode switch / form mappers destroy legacy or assert state

**What goes wrong:**
Switching Body mode between whole-body and path-asserts clears `asserts` or overwrites `value`; loading `JSON_PATH` shows blank mode or falls through to JSON_EQUAL; save emits `JSON_ASSERT` with empty `asserts[]` (always miss) or dual fields that the engine ignores inconsistently.

**Why it happens:**
Today `BodyMode` / `BODY_MODE_OPTIONS` are flat selects tied to a single `value` string. Adding Form.List asserts is a second shape; EndpointDrawer load/save mappers are easy to half-update. Empty assert list may pass UI but fail or vacuously miss in engine.

**How to avoid:**
- Validate ≥1 assert on save for `JSON_ASSERT`.
- Load: preserve `JSON_PATH` as legacy presentation (summary + convert), do not coerce to another mode on read.
- Mode switch: confirm discard or keep previous payload in memory until save; Vitest covers load legacy, convert, switch to whole-body, switch back.
- `bodyRuleToForm` / `buildBodyRule` round-trip tests for both shapes.

**Warning signs:**
Save payload missing `asserts` or with `type`/`value` from previous mode; drawer test only covers happy path create; empty Form.List allowed.

**Phase to address:** **W2** + **W4**.

---

### Pitfall 9: Exhaustive switch / call-site fallout when adding JSON_ASSERT

**What goes wrong:**
Adding `JSON_ASSERT` to `BodyMatchType` breaks every `switch` / `new BodyRule(...)` (attribution, validators, OpenAPI, IMEX, tests). Incomplete switches compile if not exhaustive, then NPE or default “no match” at runtime on the mock plane — hard to spot until a branch with asserts is hit.

**Why it happens:**
Current `BodyRule` is a 3-field record; plan adds `asserts` as 4th arg. Many constructors and switches exist across admin + engine + logging from v1/v2.

**How to avoid:**
- Fail compilation on non-exhaustive switches (prefer switch expressions).
- Task order: domain serde test → matcher → validator → attribution → UI (as in plan); run broader `*Test` after ctor change, not only BodyMatcherTest.
- Attribution must summarize asserts (logs otherwise look like “body ?”).

**Warning signs:**
`default -> false` added to silence compiler; green unit tests but red IT; AttributionBuilder ignores new type.

**Phase to address:** **W1** (throughout) — verify in **W4**/full suite.

---

### Pitfall 10: Query/Header polish regresses PRESENT/ABSENT value handling

**What goes wrong:**
Quick-add and compact rows reintroduce visible value fields for PRESENT/ABSENT, or strip values incorrectly so EXACT rows save empty. Chinese summaries lie (`精确` when type is REGEX). Users create rules that never match; “faster editing” increases misconfiguration rate.

**Why it happens:**
Existing `needsValueField` logic is easy to bypass when redesigning Flex rows. Summaries computed from stale form state; quick-add sets type but not cleared value.

**How to avoid:**
- Keep `needsValueField`; Vitest: PRESENT hides value; quick-add exact/present/regex; summary strings stable.
- Restate AND semantics in Query/Header help (same as assert AND).
- Don’t change match engine semantics in W3 — UI-only.

**Warning signs:**
E2E/manual: present rule still requires value; summary mismatches Select label; helper text still English-only dense paragraphs with no per-row summary.

**Phase to address:** **W3**.

---

## Technical Debt Patterns

Shortcuts that seem reasonable but create long-term problems when bolting asserts onto a live engine.

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Reuse `jsonPath()` for NOT_EMPTY | Less code | EXISTS/EMPTY cannot diverge cleanly; legacy bugs infect new ops | Never — share primitives, not the legacy method |
| Auto-quote EQ strings in engine | Fewer user errors | Hides invalid JSON; breaks intentional non-string EQ | UI helper only, never silent engine rewrite |
| Bump schemaVersion for JSON_ASSERT | Clear IMEX gate | Forces dual package support; breaks “additive v1” promise | Only if older runtimes cannot fail loudly otherwise — prefer clear import error on unknown enum |
| Delete `JSON_PATH` after convert UI ships | Smaller enum | Breaks unread DBs, exports, rollback | Never in v2.1 |
| Help copy only (no engine tests) | Fast “docs done” | Undetectable semantic drift | Never — matrix tests gate help |
| Skip assert-index attribution | Faster W1 | Un-debuggable multi-assert misses | Best-effort OK; summary string minimum required |
| Emit JSON_ASSERT from OpenAPI import | “smarter” drafts | Wrong guesses; out of milestone scope | Never in v2.1 |

## Integration Gotchas

Internal integrations (admin API, IMEX, OpenAPI, JsonPath/Jackson) — not third-party SaaS.

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| Admin save API | Generic 400 without `asserts[i]` pointer | RFC 7807 ProblemDetail with index/field |
| IMEX schemaVersion 1 | Silent ignore of unknown `BodyMatchType` | Fail import with explicit “runtime does not support JSON_ASSERT” |
| OpenAPI → endpoint draft | Invent path asserts from schema | Leave body rules as today; no JSON_ASSERT emission |
| Jayway JsonPath | Default config differs from tests | Pin config; test null vs missing explicitly |
| Jackson 3 tree EQ | Compare stringified JSON with different key order | Parse both sides to `JsonNode` / tree equality |
| Call-log attribution | Only log `type=JSON_ASSERT` | Include path+op summary (`$.items EMPTY && …`) |
| UI `endpoints.ts` types | Optional asserts omitted in mappers | Round-trip create/read in Vitest + IT |
| Older mock-board nodes | Share export freely across versions | Document version skew; fail clear on import |

## Performance Traps

Relevant at team-shared mock traffic, not hyperscale.

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Recompiling REGEX per assert per request | CPU spikes on hot branches | Cache `Pattern` like whole-body REGEX path where feasible; cap pattern length (e.g. 512) at save | Dozens of REGEX asserts × high QPS |
| Unbounded assert lists | Slow AND evaluation; huge configs | Validate max asserts per rule (reasonable cap) | Pathological UI paste / import |
| JsonPath on huge bodies every assert | Latency cliffs | Same as existing JSON_* ; avoid re-parse body per assert — parse once per request | Multi-MB JSON × many asserts |
| Help markdown fetched remotely | Editor jank | Keep `matchingHelp.ts` local static | N/A if inlined |

## Security Mistakes

Domain-specific to user-authored match patterns on a shared server.

| Mistake | Risk | Prevention |
|---------|------|------------|
| Unbounded / complex REGEX (assert or body) | ReDoS stalls mock plane virtual threads | Max length; prefer find on bounded stringify; timeout not required if length-capped for v2.1 |
| Trusting JsonPath from import without validation | Pathological paths / unexpected document reads | Save-time path non-blank + runtime no-match on error (no 500) |
| Error messages echoing full body | Log/PII leakage in admin ProblemDetail | Point to assert index/op; don’t dump request body in validation errors |
| Treating match scripts as future extension in same evaluator | Accidental code exec surface | Keep asserts declarative only (ops enum) — no expression language in v2.1 |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Labeling legacy as plain “JSONPath” without “(旧) 路径非空” | Users think it supports EQ/EXISTS | Read-only summary + convert CTA + help contrast |
| Hiding value field inconsistently for ops | Invalid saves or mystery misses | Type-driven visibility; clear required rules |
| Summaries in English while UI is Chinese | Glanceability fails | Stable Chinese summaries per design |
| Help expanded by default every visit | Noise; users ignore it | Collapsed by default; tooltips on ops |
| No positive/negative examples in tooltips | Wrong op chosen (EXISTS vs NOT_EMPTY) | One hit + one miss example each |
| Quick-add without AND reminder | Users expect OR across rows | Help line: 多条规则同时满足（AND） |
| Convert without preview of new row | Surprise semantic shift | Show resulting `NOT_EMPTY` summary before/after convert |

## "Looks Done But Isn't" Checklist

- [ ] **Op matrix:** EXISTS / NOT_EXISTS / EMPTY / NOT_EMPTY / EQ / CONTAINS / REGEX covered for null, missing, `""`, `[]`, `{}`, scalars — verify `BodyMatcherTest`
- [ ] **Legacy JSON_PATH:** Evaluator byte-for-byte same behavior — verify pre-existing JSON_PATH tests still pass unchanged
- [ ] **REGEX find:** Substring hit without full-string match — verify assert tests + help wording
- [ ] **EQ encoding:** Invalid JSON fragment rejected at save; valid `"str"` / number / object — verify validator + UI placeholder
- [ ] **Empty asserts:** `JSON_ASSERT` with 0 rows rejected — verify admin validation
- [ ] **Serde:** Legacy body JSON without `asserts` deserializes — verify `BodyRuleJsonAssertSerdeTest`
- [ ] **Convert:** UI convert → one `NOT_EMPTY`; DB unchanged until save — verify Vitest + no Flyway rewrite
- [ ] **Help sync:** Every `JsonAssertOp` has tooltip; EXISTS ≠ NOT_EMPTY ≠ JSON_PATH — verify `matchingHelp.ts` review vs matrix
- [ ] **Query/Header:** PRESENT hides value; quick-add; Chinese summary — verify Vitest
- [ ] **IMEX:** Export/import with asserts on same build; unknown type fails loudly on older mental model — verify W4 smoke + docs note
- [ ] **Attribution:** Logs show path+op — verify `AttributionBuilderTest`
- [ ] **IT:** ≥2 dispatch cases (e.g. EXISTS+EQ, EMPTY) on mock port — verify `BranchDispatchIT`
- [ ] **Non-JSON body:** Assert branch misses, no 500 — verify matcher test
- [ ] **OpenAPI:** Still does not emit `JSON_ASSERT` — verify mapper unchanged for body asserts
- [ ] **Ctor fallout:** All `BodyRule` call sites compile and tests green — verify full relevant suite after arity change

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Wrong EXISTS/NOT_EMPTY semantics shipped | HIGH | Fix engine + matrix; broadcast to team; offer UI convert guidance; do **not** auto-migrate DB |
| REGEX find vs matches bug | MEDIUM | One-line evaluator fix + regression test + help correction |
| EQ encoding confusion | LOW–MEDIUM | Improve validation messages + placeholders; fix bad configs via UI edit |
| Help drift | LOW | Align `matchingHelp.ts` to matrix; add Vitest key coverage |
| IMEX broken on mixed versions | MEDIUM | Clearer import errors; document runtime requirement; re-export after upgrade |
| Forced migration already run | HIGH | Restore from IMEX backup / DB snapshot; reintroduce `JSON_PATH` support; apologize to shared env |
| Form mapper wiping rules | MEDIUM | Fix mappers; users re-save from export history if available |
| Switch fallout / NPE on mock plane | MEDIUM | Patch exhaustive switches; hotfix; add IT for assert dispatch |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| EXISTS vs NOT_EMPTY vs JSON_PATH conflation | W1 + W2 + W4 | Matrix tests + convert copy review |
| EMPTY/NOT_EMPTY null/missing/scalar bugs | W1 | `BodyMatcherTest` edge rows |
| REGEX find vs matches | W1 + W2 | Assert find test + help string |
| EQ JSON fragment encoding | W1 + W2 | Validator + UI placeholder/Vitest |
| Help/engine drift | W2 (recheck after W1) | Help keys ⊇ enum; manual matrix diff |
| Forced JSON_PATH migration | W1 + W4 | No Flyway data rewrite; serde legacy load |
| IMEX / older runtime | W1 + W4 | Clear import failure; same-build round-trip |
| UI mode switch / mapper loss | W2 + W4 | Vitest load/convert/switch; empty asserts rejected |
| Enum/switch/ctor fallout | W1 → full suite W4 | Exhaustive switches; green IT |
| Query/Header polish regression | W3 | Vitest quick-add + PRESENT + summaries |

## Sources

- `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` — operator matrix, legacy policy, IMEX additive schemaVersion 1, REGEX=find, EQ encoding
- `docs/superpowers/plans/2026-07-29-matching-ux-json-asserts.md` — delivery tasks / file map
- `.planning/PROJECT.md` — v2.1 goals, out-of-scope (no forced migration, no try-match)
- Current `BodyMatcher.jsonPath` / whole-body `matches()` REGEX — baseline legacy semantics and copy-paste hazard
- Current `MatchingRuleFields.tsx` — single-value body modes; PRESENT/ABSENT `needsValueField` pattern
- Jayway JsonPath null-vs-missing and Jackson tree equality — common integration footguns when adding path asserts to existing JSON_* matchers

---
*Pitfalls research for: mock-board v2.1 Matching UX + JSON Body Asserts*
*Researched: 2026-07-29*
