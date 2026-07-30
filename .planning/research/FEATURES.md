# Feature Research

**Domain:** Matching Studio — EndpointDrawer IA, try-match/dry-run, OR assert groups (mock-board milestone **v2.2**)
**Researched:** 2026-07-30
**Confidence:** HIGH

> **Scope:** Subsequent milestone on shipped v2.1 (`JSON_ASSERT` AND asserts, MatchingRuleFields polish, help/tooltips, call logs + attribution, multi-branch responses). Maps table stakes vs differentiators vs anti-features for: (1) EndpointDrawer near-full IA redesign, (2) try-match panel (paste / call-log replay, **no live send**), (3) OR across assert groups (MATCH-F03). Aligns with design deferred from [2026-07-29 matching UX spec](../../docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md) (non-goals: full drawer IA, try-match) and PROJECT.md v2.2 out-of-scope (multipart, OAS→JSON_ASSERT, panel live send, AUTH/PROXY).

## Feature Landscape

### Table Stakes (Users Expect These)

Users who already configure multi-branch mocks in WireMock Cloud / Mockoon / Postman expect these once Matching Studio ships. Missing them makes the editor feel unfinished relative to the “configure → verify → fix” loop. [Confidence: HIGH]

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Scannable Matching vs Responses vs Faults** | WireMock Cloud stub form: Request (+ Advanced matchers) then Response. Mockoon: per-response tabs (Body / Headers / Rules / Latency). Today’s EndpointDrawer nests matching + body + fault on each branch in one dense scroll — hard to scan | MEDIUM | MATCH-F02. Reorg IA first (delivery order). Keep endpoint identity (method/path/priority) above branch studio |
| **Branch list with clear default / priority** | Mockoon flags default response; WireMock uses stub priority + first match. Users need to see which branch is default / order without opening every panel | LOW | Already have multi-branch; IA must surface list + labels, not bury under forms |
| **Try / dry-run against a sample request** | WireMock Cloud “Test Requester”; MockServer `debugMismatch`; WireMock near-misses. Users will not trust matching until they can feed a request and see what hits | MEDIUM–HIGH | MATCH-F01. Admin dry-run API over live routing/match engine — **not** HTTP to mock port |
| **Show hit branch + why (attribution)** | Call logs already ship attribution; MockServer returns field-level `differences`; WireMock Cloud logs diagnose unmatched. Dry-run without “why” is a toy | MEDIUM | Reuse / extend match attribution; on miss show which assert/rule failed (best-effort index/op/group) |
| **Paste sample request (method/path/query/headers/body)** | Every competitor’s test/debug path starts from a concrete request shape | MEDIUM | Structured fields + raw body paste; JSON body default for assert scenarios |
| **OR across body assert groups; AND within group** | Mockoon: within-response rules default **OR**, toggle OR\|AND; across responses = first-match OR of groups. WireMock: clauses AND by default; nested `or()` / `and()` on params. Pure AND-only asserts force duplicate branches for “status=A **or** status=B” | MEDIUM | MATCH-F03. Groups of asserts: `(A∧B) ∨ (C∧D)`. Do **not** flip Query/Header list to OR |
| **Unsaved / draft awareness in try-match** | Editing rules then testing against last-saved config is a classic footgun | MEDIUM | Prefer dry-run against **current form draft** (or explicit “saved vs draft” toggle). Document clearly |
| **Preserve v2.1 matching UX inside Matching tab** | Compact Query/Header, JSON_ASSERT rows, help/tooltips already table stakes from v2.1 | LOW | IA reorg only — do not regress MatchingRuleFields polish |

### Differentiators (Competitive Advantage)

High leverage for mock-board Core Value and Chinese team UX — beyond “also has a send button.” [Confidence: HIGH]

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| **Call-log replay into try-match (no re-send)** | Postman/Mockoon: inspect logs separately; “replay” usually means live re-call or create-route-from-log. Integrating **last / selected log entry → dry-run input** closes the debug loop inside the editor | MEDIUM | Load method/path/query/headers/body from existing call-log API; run same dry-run path as paste |
| **Dry-run = evaluate only (no mock-plane send)** | WireMock Cloud Test Requester **sends live** (triggers delays/faults/side effects, dual-port confusion). MockServer `debugMismatch` is closer: analyze without serving. Explicit no-send is safer on shared team servers and matches PROJECT out-of-scope | MEDIUM | Differentiator *and* constraint. Return predicted branch/status/attribution (+ optional response preview without executing fault delay) |
| **Attribution-first result panel** | Competitors often show response body first; our shipped strength is match attribution. Lead with “命中分支 X / 未命中 · 失败规则 …” then optional body preview | LOW–MEDIUM | Align copy with call-log attribution vocabulary |
| **OR groups scoped to `JSON_ASSERT` only** | Clearer than WireMock nested `or()` on single fields or Mockoon’s global OR\|AND for all rule targets. Keeps Query/Header AND mental model from v2.1 | MEDIUM | Wire shape: `assertGroups: [ { asserts: [...] }, ... ]` with OR between groups; empty = legacy flat AND list |
| **Matching Studio as one drawer composition** | WireMock splits stubs list / request log / test requester. Mockoon splits Logs tab from Rules. One drawer with Matching · Responses · Faults · Try-match reduces context switching for the core loop | HIGH (UX) | Near-full IA redesign — still one EndpointDrawer, not a new app shell |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| **Live “Send” from try-match panel** | Matches WireMock Cloud Test Requester muscle memory | Hits mock plane → delay/timeout/RST side effects; confuses admin vs mock ports; races with concurrent callers; out of milestone scope | Dry-run evaluate + optional “copy curl to mock URL” outside panel |
| **Full boolean expression trees / freeform DSL** | Power users want `(A∨B)∧¬C` nested arbitrarily | UI + validation + attribution explode; WireMock Enterprise Expression Matcher is the cautionary tale | Flat OR of AND-groups (MATCH-F03) only |
| **Default OR for Query/Header lists** | Mockoon defaults OR within a response | Breaks v2.1 AND semantics and Chinese summaries; silent behavior change | Keep Q/H AND; OR only for assert **groups** |
| **Near-miss distance ranking (WireMock-style)** | Great for “almost matched” debugging | Extra scoring model + UI; not needed if attribution names failing clause | Miss panel: failing rule/assert index + expected vs actual when cheap |
| **Multipart / non-JSON body match (MATCH-F04)** | Real APIs use multipart | Separate engine surface; deferred by design | Future milestone |
| **OAS → `JSON_ASSERT` drafts (MATCH-F05)** | Nice import upgrade | Import pipeline risk; not needed for Studio loop | Future |
| **AUTH / PROXY / STATE / NOTIF in drawer** | “While we’re redesigning…” | Product-track creep; bloated IA | Keep Out of Scope |
| **In-panel response scripting / template execution with faults** | “Preview real response” | Couples dry-run to GraalJS/Handlebars + DelayScheduler; flaky UX | Optional static/template render later; faults stay config-only in Faults tab |

## Feature Dependencies

```
EndpointDrawer IA reorg (MATCH-F02)
    └──requires──> Stable Matching / Responses / Faults tab (or section) slots
                       └──enhances──> Try-match panel mount point (MATCH-F01)

Try-match paste sample (MATCH-F01)
    └──requires──> Admin dry-run / match-evaluate API (reuse engine + attribution)
    └──enhances──> Call-log replay (same input DTO)

Call-log replay
    └──requires──> Existing call-log read API + field mapping to sample request

OR assert groups (MATCH-F03)
    └──requires──> v2.1 JSON_ASSERT engine + Body UI
    └──enhances──> Try-match attribution (show which group hit / failed)
    └──conflicts──> Changing Query/Header to OR (do not)

IMEX additive schema for assertGroups
    └──requires──> MATCH-F03 wire shape
    └──conflicts──> schemaVersion bump (prefer additive v1 like JSON_ASSERT)
```

### Dependency Notes

- **IA before try-match:** Panel needs a home; stuffing try-match into today’s per-branch scroll worsens density. Matches PROJECT delivery order: Drawer IA → try-match → OR asserts.
- **Try-match before OR optional but OR last is correct:** Dry-run works with AND-only first; OR groups must update help + attribution after engine change — ship OR last to avoid dual UX churn.
- **OR groups enhance try-match:** Once groups exist, miss/hit copy should name `group[i].assert[j]`.

## MVP Definition

### Ship in v2.2 (Matching Studio)

- [ ] **EndpointDrawer Matching Studio IA** — Matching / Responses / Faults reorg; scannable branch list; endpoint header intact — why: without structure, try-match has nowhere coherent to live
- [ ] **Try-match: paste sample** — dry-run evaluate → hit branch + attribution (and clear miss) — why: table-stakes verify loop
- [ ] **Try-match: replay call-log entry** — pick recent/selected log → fill sample → same dry-run — why: differentiator; uses already-shipped logs
- [ ] **No live send from panel** — evaluate-only contract — why: scoped anti-feature avoidance
- [ ] **OR across assert groups; AND within** — engine + Admin API + Body UI + help — why: MATCH-F03 expressiveness without full boolean trees
- [ ] **IMEX additive + tests** — round-trip groups; Vitest drawer/try-match; engine unit + IT dry-run — why: automated-testing rule

### Add After Validation (v2.2.x / next)

- [ ] Draft vs saved toggle if dry-run-on-draft proves confusing
- [ ] Optional response body preview (template render, no fault sleep)
- [ ] Richer miss diffs (expected vs actual value) when attribution alone is insufficient
- [ ] “Copy curl” helper pointing at mock base URL (outside dry-run)

### Future Consideration (explicitly not v2.2)

- [ ] MATCH-F04 multipart / non-JSON
- [ ] MATCH-F05 OpenAPI → JSON_ASSERT
- [ ] Live panel send / WireMock-style Test Requester
- [ ] Nested boolean DSL / Expression Matcher
- [ ] AUTH / PROXY / STATE / NOTIF
- [ ] Near-miss ranked distance UI

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| EndpointDrawer IA (Matching / Responses / Faults) | HIGH | MEDIUM | P1 |
| Try-match paste + hit/miss attribution | HIGH | MEDIUM | P1 |
| Call-log replay into try-match | HIGH | MEDIUM | P1 |
| Dry-run admin API (no mock send) | HIGH | MEDIUM | P1 |
| OR assert groups (engine + UI + help) | HIGH | MEDIUM | P1 |
| Draft-aware dry-run | MEDIUM | LOW–MEDIUM | P1 |
| Response preview without faults | MEDIUM | MEDIUM | P2 |
| Near-miss distance ranking | LOW–MEDIUM | HIGH | P3 |
| Live send from panel | MEDIUM (trap) | MEDIUM | **Anti** |
| Multipart MATCH-F04 | MEDIUM | HIGH | P3 / Future |
| OAS→JSON_ASSERT MATCH-F05 | MEDIUM | MEDIUM | P3 / Future |

**Priority key:** P1 = must ship in Matching Studio · P2 = follow-up · P3 = future / out of milestone

## Competitor Feature Analysis

| Feature | WireMock / Cloud | Mockoon | Postman Mock | MockServer | mock-board v2.2 approach |
|---------|------------------|---------|--------------|------------|--------------------------|
| Editor IA | Stub: Request → Advanced matchers → Response; separate request log + Test Requester | Route → multi-response; Rules/Body/Headers/Latency tabs; Logs top-level | Collection examples + mock config; call log separate | API/JSON expectations; weak visual IA | **One drawer:** Matching · Responses · Faults · integrated try-match |
| Try / verify | Cloud Test Requester **sends live**; OSS near-misses / journal | Logs inspect; create route from log; no in-rules dry-run | Call log inspect; create mock from History; no dry-run matcher | **`debugMismatch`** dry analysis + closestMatch | **Evaluate-only** dry-run + paste + **log replay**; no live send |
| Match diagnosis | Near misses / unmatched log diagnosis | Log shows which response UUID served | “No matching requests” in log | Field-level `differences` | Reuse **attribution** vocabulary in panel + logs |
| Body path asserts | JSONPath + sub-matcher; schema | Body path + equals/regex/null/empty array/includes | Example body scoring (optional exact) | JSONPath / JSON schema / equality | Shipped `JSON_ASSERT` ops (v2.1) |
| OR / AND | Multi-clause **AND**; nested `or`/`and` on params; Enterprise expression matcher | Within response: **OR default**, toggle OR\|AND; across responses first-match | Soft scoring, not boolean groups | Multiple body matchers / not; limited UI | **OR of assert groups**, AND inside; Q/H stay AND |
| Faults in editor | Delay/faults on stub response | Latency tab; chaos separate | Delay on mock server | Error/forward actions | Keep **Faults** section (already shipped modes) |

## Sources

- WireMock request matching (AND/OR, JSONPath, near misses) — https://wiremock.org/docs/request-matching/ · https://wiremock.org/docs/verifying/ — confidence MEDIUM–HIGH (official docs)
- WireMock Cloud advanced stubbing + Test Requester (live send) — https://docs.wiremock.io/advanced-stubbing · WireMock OAS template post (Test Requester) — confidence MEDIUM–HIGH
- Mockoon dynamic rules (OR\|AND, response order) — https://mockoon.com/docs/latest/route-responses/dynamic-rules/ — confidence HIGH
- Mockoon requests logging / record-from-log — https://mockoon.com/docs/latest/logging-and-recording/requests-logging/ — confidence HIGH
- Postman mock matching + call log — https://learning.postman.com/docs/design-apis/mock-apis/matching-algorithm.md · mock-server-calls — confidence HIGH
- MockServer troubleshooting / `debugMismatch` — https://www.mock-server.com/mock_server/troubleshooting_matching.html — confidence HIGH
- In-repo: `.planning/PROJECT.md` (v2.2 Matching Studio), `docs/superpowers/specs/2026-07-29-matching-ux-json-asserts-design.md` (deferred try-match / drawer IA), prior v2.1 FEATURES.md archive context

---
*Feature research for: mock-board Matching Studio (v2.2)*
*Researched: 2026-07-30*
