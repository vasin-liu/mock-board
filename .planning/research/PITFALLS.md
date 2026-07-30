# Pitfalls Research

**Domain:** Matching Studio — EndpointDrawer IA + try-match/dry-run + JSON_ASSERT OR groups (v2.2 on shipped v2.1)
**Researched:** 2026-07-30
**Confidence:** HIGH (grounded in shipped `BodyMatcher` / `BranchSelector` / `AttributionBuilder` / EndpointDrawer + IMEX schemaVersion 1 contract; competitor OR patterns cross-checked)

> **Milestone scope only:** v2.2 Matching Studio. Not a rehash of v2.1 op-matrix pitfalls (EXISTS≠NOT_EMPTY, assert REGEX=find, EQ JSON fragments) except where OR/try-match reopens them.
>
> **Delivery waves (prevention owners — align roadmap phases to these):**
> **W1** EndpointDrawer Matching Studio IA · **W2** Try-match / dry-run (paste + log replay) · **W3** OR assert groups (engine → validation/attribution/IMEX → UI)

## Critical Pitfalls

### Pitfall 1: Try-match / dry-run forks the live matcher

**What goes wrong:**
Admin “试匹配” reimplements branch selection in the UI (or a parallel admin service) instead of calling the same `BranchSelector` + `BodyMatcher` (+ path/query/header) path used on the mock plane. Paste samples “hit branch B” in the drawer while live traffic hits branch A — or the reverse. Trust in Matching Studio collapses; users stop using try-match and file “matching broken” bugs that are actually dual-logic drift.

**Why it happens:**
Drawer has unsaved Form state; wiring a full `MatchRequest` + registry snapshot feels heavy, so the frontend evaluates asserts with a JS JsonPath lib, or a “simplified” dry-run skips default-branch fallback, soft-miss, or priority/`BRANCH_ORDER`. Log replay may omit body encoding / header case / query multi-value that live matching uses.

**How to avoid:**
- Single source of truth: dry-run API (or in-process admin call) builds `MatchRequest` and runs **the same** `RoutingTable`/`BranchSelector`/`BodyMatcher` code as dispatch — no client-side semantic eval.
- Contract: dry-run accepts either **saved endpoint id** or **draft config payload** (unsaved Form); both go through the same matchers.
- Golden parity tests: same fixture request → live mock response branch id ≡ dry-run winner; include default-branch fallback, soft-miss body, empty asserts rejection path.
- Explicitly out of scope: panel “真发” to mock port (PROJECT.md) — avoid inventing a second transport that diverges.

**Warning signs:**
Frontend package adds `jsonpath-plus` / custom assert eval; dry-run DTO lacks fields that `MatchRequest` has; PR description says “approximate match for UX”; try-match and call-log attribution disagree on the same payload; tests only assert UI rendering, not branch id parity.

**Phase to address:** **W2** (design + API in same phase as panel). Spike/contract before UI polish. Do **not** ship drawer chrome that promises “命中预览” without this path.

---

### Pitfall 2: EndpointDrawer IA rewrite regresses MatchingRuleFields contracts

**What goes wrong:**
Near-full drawer redesign moves Matching / Responses / Faults around and accidentally drops: JSON_ASSERT Form.List round-trip, legacy `JSON_PATH` load + convert→`NOT_EMPTY`, Query/Header quick-add/summaries, help Collapse keyed to `BodyMatcherTest`, fault mode fields, script/template cheat sheets, or create vs edit load paths. Save payloads silently change shape; Vitest green only on the new shell.

**Why it happens:**
`EndpointDrawer.tsx` is large and owns mappers (`bodyRuleToForm` / `buildBodyRule`). IA work tempts a “clean rewrite” of form model. MatchingRuleFields was v2.1’s hard-won surface; treating it as disposable markup invites mapper wipe (already flagged in v2.1 pitfalls).

**How to avoid:**
- Treat MatchingRuleFields + matchingHelp + matchSummaries as **stable modules** — relocate in layout, do not rewrite wire mappers unless OR forces a controlled extension.
- Keep EndpointDrawer regression suite as gate: existing `EndpointDrawer.test.tsx` / `MatchingRuleFields.test.tsx` cases must stay green before new IA tests.
- Incremental IA: compose sections (Matching / Responses / Faults / Try-match slot) around the same Form instance; avoid dual form state.
- UI-SPEC sign-off for visual layout; **automated** tests for every interactive path (save, load JSON_ASSERT, convert, mode switch).

**Warning signs:**
PR deletes or “simplifies” `buildBodyRule`; snapshot tests replace behavioral Vitest; “temporary” duplicate form fields for new layout; help Collapse omitted “until later”; create-mode path untested after move.

**Phase to address:** **W1** (IA first, with regression gate). Try-match panel mounts into a slot reserved in W1 but must not require matcher fork.

---

### Pitfall 3: OR groups collide with “lists are AND” mental model

**What goes wrong:**
Users (and implementers) treat OR like Query/Header rule lists. Help still says “多条断言为且” while groups OR. Flat `asserts[]` gets reinterpreted as OR, or OR is applied **across** Query/Header/Body dimensions. Configs that used to require all asserts suddenly match if any assert passes — wrong branch wins on shared servers. Conversely, nesting is so deep users cannot tell group boundaries.

**Why it happens:**
v2.1 locked **multi-assert = AND** (aligned with Query/Header). WireMock/Mockoon expose OR, but at different layers (WireMock `or` combiner on matchers; Mockoon OR|AND **within a response’s rules**, responses themselves OR’d by order). mock-board’s MATCH-F03 is **OR across assert groups; AND inside group** — easy to mis-document as “assert list is now OR”.

**How to avoid:**
- Wire shape: explicit groups, e.g. `assertGroups: [ { asserts: [...] }, ... ]` with semantics `(G0) OR (G1) OR …` and AND inside each group — **do not** overload flat `asserts[]` to mean OR.
- Migration: existing single flat `asserts[]` ≡ one AND group (backward compatible); empty groups rejected at validate.
- Help/tooltips: rewrite v2.1 “多条为且” to “组内且、组间或”; Chinese summaries show `||` between groups and `&&` within.
- Do **not** add OR to Query/Header lists in this milestone (scope creep + confusion).
- Golden tests: two groups each with two asserts; only one group fully satisfied → hit; partial across groups → miss.

**Warning signs:**
UI toggle “OR mode” flips entire list without group chrome; help file still only says 且; summaries join with `&&` only; validator accepts mixed flat+groups ambiguously; designers ask for arbitrary boolean trees (MATCH-F03 is groups, not full AST).

**Phase to address:** **W3** engine + help in lockstep; W1 may reserve visual space but must not invent OR UX before semantics freeze.

---

### Pitfall 4: IMEX / schemaVersion silent strip of OR shape

**What goes wrong:**
OR groups land as nested JSON. Older runtimes (or ignoreUnknown nested paths) **drop** unknown keys and keep a partial `asserts[]`, so import “succeeds” with AND-only semantics — configs look fine, live matching differs from authoring machine. Or schemaVersion stays 1 without fail-loud rules for the new shape, contradicting COMPAT-01 lessons.

**Why it happens:**
`docs/imex-compatibility.md`: package stays schemaVersion 1 for additive `JSON_ASSERT`; `MockConfig` uses `ignoreUnknown = true` for nested keys — **unknown property keys may be ignored**. New group container field is exactly the kind of nested key an older runtime would strip while still accepting `type: JSON_ASSERT` + legacy `asserts[]`.

**How to avoid:**
- Prefer additive field with **fail-loud** on older runtimes that cannot evaluate groups: either (a) bump guidance that unknown group field + non-empty groups must reject import when engine lacks OR, or (b) encode groups in a way old enums/validators cannot accept silently (document like JSON_ASSERT enum fail-loud).
- Round-trip IT: export with multi-group OR → import → identical groups; sibling legacy flat `asserts[]` still round-trips.
- Document operator contract in `docs/imex-compatibility.md` **in the same phase** as the wire change (not a docs-only follow-up).
- Never “upgrade on import” by flattening groups to AND without preview.

**Warning signs:**
PR adds `assertGroups` with only happy-path serde tests; no “old runtime” / unknown-field story; import soft-success logs; COMPAT tests only cover flat asserts.

**Phase to address:** **W3** (wire + IMEX + docs together). Not W1/W2.

---

### Pitfall 5: Attribution / try-match explainability lies about which OR group won

**What goes wrong:**
`AttributionBuilder` today joins asserts with ` && `. After OR, logs and try-match panels still print a flat AND chain, or mark “body matched” without saying **which group** succeeded. Users cannot debug; support diffs try-match vs call log narratives.

**Why it happens:**
Attribution was built for AND-only `JSON_ASSERT`. Short-circuit OR evaluation forgets to record the winning group index; UI shows only final branch name.

**How to avoid:**
- Extend attribution: e.g. `body json_assert (g0: a && b) || (g1: c && d) → matched g1` (or Chinese equivalent); on miss, show first failing assert **per group** or “all groups failed”.
- Try-match panel consumes the **same** attribution payload as call logs (reuse builder), not a hand-written React string.
- Tests in `AttributionBuilderTest` + dry-run IT for multi-group win/lose.

**Warning signs:**
Attribution still only `joining(" && ")`; try-match invents its own “原因” copy; soft-miss and OR-miss share one generic message.

**Phase to address:** **W3** with engine; **W2** try-match must display attribution for current AND semantics and leave a clear extension point for groups.

---

### Pitfall 6: Dry-run performance and side effects on the live plane

**What goes wrong:**
Each keystroke or “试匹配” click rebuilds the full `RoutingTable`, runs fault delay/timeout schedulers, executes GraalJS/Handlebars response generation, or writes call logs. Admin UI feels stuck; shared server CPU spikes; false call-log noise pollutes debugging.

**Why it happens:**
Reuse of dispatch pipeline without a **match-only** / dry-run flag. Log replay triggers the same async fault path as live traffic. Unbounded body paste (multi-MB) into JsonPath evaluation.

**How to avoid:**
- Dry-run = match + attribution (+ optional status/headers preview) — **no** DelayScheduler, connection_reset, malformed emission, script/template render unless explicitly requested later (out of scope for “真发”).
- Do not persist call-log rows for dry-run (or mark `source=dry_run` and filter in UI by default).
- Cap request body size for try-match; reuse existing body size limits where possible.
- Debounce UI; match against draft in-memory without global registry rebuild when only one endpoint draft is under test.

**Warning signs:**
Dry-run endpoint calls the public mock dispatcher; call log count increases during drawer editing; timeouts fire in try-match; no body size validation on paste.

**Phase to address:** **W2**.

---

## Moderate Pitfalls

### Pitfall 7: Log replay reconstructs a different request than the one that was logged

**What goes wrong:**
Call log stores truncated body, redacted headers, or normalized path; replay into try-match misses the branch that originally hit. Users believe matching regressed.

**How to avoid:**
- Document what log fields are authoritative for replay; disable replay or warn when `requestBodyTruncated` / missing headers.
- Prefer storing enough of method/path/query/headers/body for Stage-2 replay, or deep-link “open in try-match” only when complete.

**Warning signs:**
Replay button always enabled; truncated flag ignored; try-match prefill drops Content-Type.

**Phase to address:** **W2**.

---

### Pitfall 8: Unsaved draft vs saved registry mismatch (false confidence)

**What goes wrong:**
Try-match runs against last-saved config while the form shows edited asserts — or the reverse. User saves expecting the previewed behavior and gets another.

**How to avoid:**
- Default dry-run target = **current Form draft**; label clearly 「未保存草稿」vs「已保存」.
- After save, invalidate and re-run against registry snapshot.
- Dirty-state banner when preview is stale.

**Warning signs:**
No dirty indicator; API only accepts endpoint id; tests never cover draft payload path.

**Phase to address:** **W2** (UX + API); **W1** reserves copy/placement for the banner.

---

### Pitfall 9: Empty OR groups / single-assert groups / default branch interaction

**What goes wrong:**
Empty group treated as true (vacuous OR) or false inconsistently; all groups empty soft-misses vs validate-at-save diverge; OR miss falls through to default branch in live traffic but try-match says “no match” (or vice versa).

**How to avoid:**
- Save-time: reject empty `assertGroups` and empty inner `asserts` (extend `BranchConfigValidator`).
- Runtime soft-miss aligned with v2.1 empty-asserts behavior.
- Try-match must show default-branch fallback explicitly when Stage-2 selects `isDefault`.

**Warning signs:**
Validator allows `assertGroups: [{}]`; try-match hides default wins.

**Phase to address:** **W3** (+ W2 default-branch display).

---

### Pitfall 10: Full boolean AST creep

**What goes wrong:**
Milestone expands from “OR across groups” to nested AND/OR/NOT trees, Mockoon-style rule OR across query+body, or WireMock-style arbitrary combinators — blowing schema, UI, and attribution.

**How to avoid:**
- Freeze MATCH-F03 as **one level**: groups OR, rows AND. No NOT-groups, no cross-dimension OR in v2.2.
- Defer richer trees explicitly in roadmap.

**Warning signs:**
UI adds “add nested group”; schema needs recursive `MatchExpr`.

**Phase to address:** Scope lock at milestone plan; enforce in **W3**.

---

## Minor Pitfalls

### Pitfall 11: Help/engine drift on OR (repeat of v2.1 HELP lesson)

**What goes wrong:**
`matchingHelp.ts` documents OR before `BodyMatcherTest` matrix exists, or tooltips still say 且 only.

**How to avoid:**
- Same rule as Phase 13→14: engine tests freeze semantics; help keys gated by tests.

**Phase to address:** **W3**.

---

### Pitfall 12: Performance theater — evaluating all groups after win

**What goes wrong:**
OR short-circuit skipped “for better diagnostics,” evaluating every assert on huge bodies; drawer paste of large JSON feels frozen.

**How to avoid:**
- Short-circuit on first winning group for match boolean; optionally compute extra diagnostics only when attribution requested / miss path.

**Phase to address:** **W3** (+ W2 body size caps).

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Client-side JsonPath “preview” | Fast UI demo | Permanent semantic fork vs Java engine | **Never** for hit/miss; client may syntax-highlight only |
| Overload flat `asserts[]` as OR | No schema change | Breaks all AND configs; IMEX nightmare | **Never** |
| Dry-run via full mock dispatch | Reuse code | Faults, logs, latency, dual-port confusion | **Never** for v2.2 try-match |
| Drawer rewrite from scratch | Cleaner JSX | Mapper/regression loss | Only if MatchingRuleFields extracted unchanged |
| Flatten OR→AND on old import | “Compatible” | Silent behavior change | **Never** — fail loud or dual-write with preview |
| Attribution string-only in React | Ships UI faster | Log vs panel diverge | **Never** — share builder DTO |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| Live `BranchSelector` / `BodyMatcher` | Reimplement in TS | Admin dry-run calls same Java match path |
| Call logs → try-match | Blind replay of truncated events | Gate on completeness; warn on truncate |
| IMEX schemaVersion 1 | Assume ignoreUnknown is safe for groups | Fail-loud / document; round-trip IT |
| `AttributionBuilder` | Keep AND-only join | Group-aware narrative shared with try-match |
| RouteRegistry snapshot | Rebuild global table per keystroke | Draft-local match or scoped rebuild |
| Mockoon/WireMock mental models | Copy their OR scope blindly | OR **only** across JSON_ASSERT groups; Q/H stay AND |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Dry-run runs scripts/faults | Multi-second try-match; scheduler noise | Match-only dry-run | Dozens of concurrent editors |
| No body size cap on paste | UI freeze; JsonPath CPU | Cap + reject with ProblemDetail | Multi-MB pastes |
| Full registry rebuild per preview | Admin latency spikes | Draft endpoint match in isolation | Large route counts (100s+) |
| Evaluate all OR groups always | Latency × group count | Short-circuit on win | Many groups × heavy EQ/REGEX |

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| Dry-run executes GraalJS “to show body” | Script side effects / resource abuse on shared server | No script render in try-match v2.2 |
| Unbounded regex in assert via paste preview | ReDoS on admin thread | Keep save-time regex limits; apply on dry-run too |
| Try-match accepts arbitrary SSRF “fetch URL to test” | Outbound abuse | Paste/log only — no remote fetch |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| OR toggle without visible groups | “Why did this match?” | Group cards with 组内且 / 组间或 labels |
| Try-match looks like “发送” | Users think they hit mock port | Copy: 「试匹配（不发真实请求）」; no send icon that implies live |
| Preview vs dirty form unclear | Save surprise | Explicit 草稿 / 已保存 target |
| Attribution wall of English ops | QA can’t scan | Chinese summaries + winning group highlight |
| IA buries Matching under Responses | Core value path slower | Matching Studio: matching + try-match above the fold |

## "Looks Done But Isn't" Checklist

- [ ] **Try-match parity:** Same fixture → dry-run branch id ≡ live mock branch id (incl. default fallback)
- [ ] **Draft dry-run:** Unsaved Form payload path works and is labeled
- [ ] **Log replay:** Truncated/incomplete logs warn or disable replay
- [ ] **No side effects:** Dry-run does not write call logs / fire faults / run scripts
- [ ] **Drawer regressions:** Prior EndpointDrawer + MatchingRuleFields Vitest suites still green
- [ ] **OR wire:** Flat legacy `asserts[]` ≡ one AND group; multi-group round-trips IMEX
- [ ] **OR help:** matchingHelp no longer claims “多条仅为且” without 组间或
- [ ] **Attribution:** Winning group index/path visible in logs **and** try-match
- [ ] **Validation:** Empty groups rejected with `asserts`/`assertGroups` ProblemDetail pointers
- [ ] **Q/H unchanged:** Query/Header lists remain AND; no accidental OR bleed
- [ ] **IMEX docs:** `docs/imex-compatibility.md` updated in same change as wire
- [ ] **Out of scope held:** No panel 真发; no multipart; no full boolean AST

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Dual matcher logic shipped | HIGH | Delete client eval; route all previews through Java dry-run; add parity IT |
| Drawer mapper wipe | MEDIUM | Restore MatchingRuleFields mappers from v2.1; re-run Vitest; avoid second rewrite |
| Silent IMEX strip of groups | HIGH | Fail-loud import; notify operators; re-export from authoring runtime; document |
| Wrong OR default (list=OR) | HIGH | Migrate data back to grouped AND; feature-flag OR; communicate breaking change |
| Attribution lie | LOW–MEDIUM | Fix builder; backfill not required; fix try-match to consume DTO |
| Dry-run side effects | MEDIUM | Add dry-run flag; purge dry_run logs; disable fault path |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Drawer IA regressions | **W1** | Existing EndpointDrawer/MatchingRuleFields tests + UI-SPEC |
| Try-match ≠ live matcher | **W2** | Parity IT: dry-run vs mock dispatch branch id |
| Log replay / draft confusion / perf side effects | **W2** | Truncation warnings; no call-log on dry-run; match-only path |
| OR semantics vs AND lists | **W3** | BodyMatcherTest group matrix + help key tests |
| IMEX OR compatibility | **W3** | Round-trip IT + imex-compatibility.md + fail-loud story |
| Attribution for OR | **W3** (display hook in **W2**) | AttributionBuilderTest + try-match consumes same DTO |
| Boolean AST creep | Milestone scope lock | REQUIREMENTS / CONTEXT out-of-scope checklist |

**Suggested roadmap order (unchanged from PROJECT.md):** W1 Drawer IA → W2 Try-match → W3 OR asserts. Reversing W2/W3 makes try-match attribution for OR a second rewrite; reversing W1/W2 forces mounting try-match into an unstable shell.

## Sources

- `.planning/PROJECT.md` — v2.2 Matching Studio goals, delivery order, out-of-scope (no 真发 / multipart)
- `docs/imex-compatibility.md` — schemaVersion 1 additive; fail-loud unknown body types; nested ignoreUnknown hazard
- Shipped code: `BodyMatcher.jsonAssert` (AND-fold), `BranchSelector`, `AttributionBuilder.summarizeBodyRule`, `EndpointDrawer` / `MatchingRuleFields`
- WireMock Request Matching — Logical AND/OR combinators (explicit `or` / `and`; bodyPatterns default AND) — [wiremock.org/docs/request-matching](https://wiremock.org/docs/request-matching/) (confidence: LOW per classify-confidence; used as pattern contrast only)
- Mockoon dynamic rules — OR\|AND within response rules; responses ordered — [mockoon.com/docs/latest/route-responses/dynamic-rules](https://mockoon.com/docs/latest/route-responses/dynamic-rules/) (confidence: LOW; UX caution)
- StackOverflow / WireMock OR bodyPatterns — operators must be explicit or AND is assumed (community pattern)
- Prior v2.1 `.planning/research/PITFALLS.md` — help/engine drift, mapper wipe, IMEX silent strip lessons carried forward

---
*Pitfalls research for: mock-board Matching Studio (v2.2)*
*Researched: 2026-07-30*
