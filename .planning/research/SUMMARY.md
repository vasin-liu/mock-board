# Project Research Summary

**Project:** mock-board (第三方接口模拟与响应服务)
**Domain:** Matching Studio — EndpointDrawer IA + try-match/dry-run + OR assert groups
**Milestone:** **v2.2 Matching Studio** (NOT v2.1)
**Researched:** 2026-07-30
**Confidence:** HIGH

## Executive Summary

v2.2 turns the shipped EndpointDrawer into a scannable **Matching Studio**: reorganize Matching / Responses / Faults, embed an evaluate-only try-match panel (paste sample or seed from call logs — **no** panel live send to the mock plane), then add **OR across JSON_ASSERT groups** (AND within). This is a subsequent milestone on the locked JDK 21 / Spring Boot 4.1 / React 19 + Ant Design 6 stack — **zero new Maven or npm dependencies**. Dry-run is a first-party admin POST over `MatchRequest` → `RoutingTable.matchContext` → `AttributionBuilder`; OR is an additive `BodyRule.assertGroups` fold in existing `BodyMatcher` + Jayway JsonPath.

Experts (WireMock Cloud Test Requester, MockServer `debugMismatch`, Mockoon rules) prove users will not trust matching without feed-sample → hit-branch + why. mock-board’s differentiator is **evaluate-only** dry-run plus attribution-first results and log-seed inside one drawer — safer on shared team servers than live Test Requester. Delivery must stay **W1 Drawer IA → W2 try-match → W3 OR** so try-match has a stable home and OR help/attribution land once, not twice.

Critical risks: (1) forking the matcher in UI/TS — mitigate with server dry-run + branch-id parity ITs; (2) call logs lack body/query/headers today — honest partial seed + Alert, or optional request snapshot; (3) IA rewrite wiping MatchingRuleFields mappers — relocate modules, keep Vitest gates; (4) OR mis-documented as “lists are OR” or silent IMEX strip — explicit groups, help rewrite, fail-loud/docs with wire change.

## Key Findings

### Recommended Stack

See [STACK.md](./STACK.md). **No new dependencies.** Extend admin API + Ant Design Drawer/Tabs/Collapse/Form.List + existing `fetch` clients. Do **not** add TanStack Query, RHF/Zod, client JsonPath, WireMock, or layout libraries.

**Core technologies:**
- **Spring MVC admin POST (try-match)** — dry-run without mock-port hit — same plane as `/api/logs`, `/api/endpoints`
- **`MatchRequest` + `RoutingTable.matchContext` + `AttributionBuilder`** — production matcher semantics + shared attribution wire types
- **Jayway JsonPath 3.0.0 + Jackson 3** — OR groups still use existing `evalOne`; fold only
- **Ant Design 6.4.x Drawer/Tabs/Collapse/Form.List** — Matching Studio IA + assert-group editors; keep Ant Form
- **Vitest + Playwright + JUnit/failsafe** — drawer/try-match/OR interactive coverage; no new runners

**Stack constraint:** `RequestLog` stores method/path/attribution only (D-02–D-04). Default v2.2: log seeds method+path; user pastes body/headers/query. Full one-click replay needs optional Flyway snapshot — not required to ship paste try-match.

### Expected Features

See [FEATURES.md](./FEATURES.md). Aligns with PROJECT.md delivery order and deferred items from the 2026-07-29 matching UX spec.

**Must have (table stakes):**
- Scannable Matching / Responses / Faults + branch list (MATCH-F02)
- Try-match paste → hit branch + attribution (MATCH-F01)
- OR across assert groups; AND within (MATCH-F03)
- Draft-aware dry-run (prefer unsaved form)
- Preserve v2.1 MatchingRuleFields polish inside Matching tab

**Should have (competitive):**
- Call-log seed into try-match (no re-send)
- Evaluate-only dry-run (no mock-plane side effects) — differentiator *and* constraint
- Attribution-first result panel (reuse call-log vocabulary)
- One-drawer Matching Studio composition

**Defer (out of v2.2 / future):**
- Panel live “真发” / WireMock-style Test Requester
- Multipart MATCH-F04; OAS→JSON_ASSERT MATCH-F05
- Full boolean AST / near-miss distance ranking
- AUTH / PROXY / STATE / NOTIF in drawer
- Optional: response preview without faults; “copy curl”; draft-vs-saved toggle polish

### Architecture Approach

See [ARCHITECTURE.md](./ARCHITECTURE.md). Control-plane dry-run never enters `MockDispatchFilter`. Extract shared `EndpointIndexer` so draft try-match cannot drift from `RouteRegistry.rebuild`. OR = ∃ group ∀ assert `evalOne`; flat `asserts[]` remains single AND group (schemaVersion 1 additive).

**Major components:**
1. **EndpointDrawer + TryMatchPanel** — Matching Studio IA; paste/log-seed UI; consume try-match API
2. **TryMatchController / TryMatchService** — build `MatchRequest`; live or ephemeral draft table; return attribution (no log write, no faults/scripts)
3. **BodyMatcher + MockConfig.BodyRule.assertGroups** — OR-of-AND; validator caps; AttributionBuilder OR summaries
4. **RequestLog (optional)** — snapshot fields only if product insists on full log replay

**Suggested phases (from research):** 17 Drawer IA → 18 Try-match → 19 OR → 20 optional E2E closeout. Map 1:1 to waves **W1 / W2 / W3**.

### Critical Pitfalls

See [PITFALLS.md](./PITFALLS.md).

1. **Try-match forks live matcher** — always server `matchContext`; parity IT dry-run branch id ≡ mock dispatch; never client JsonPath eval
2. **Drawer IA regresses MatchingRuleFields** — relocate, don’t rewrite mappers; keep existing Vitest suites green before new IA tests
3. **OR collides with “lists are AND”** — explicit `assertGroups`; Q/H stay AND; help = 组内且、组间或
4. **IMEX silent strip of OR** — document/fail-loud; round-trip IT + `imex-compatibility.md` same phase as wire
5. **Dry-run side effects / incomplete log “replay”** — match-only path, no call-log write; warn on truncated/missing body; label 试匹配（不发真实请求）

## Implications for Roadmap

Based on research, suggested phase structure for **v2.2 Matching Studio** (continue from Phase 17):

### Wave W1 / Phase 17: Matching Studio Drawer IA
**Rationale:** Try-match needs a stable mount; stuffing panel into today’s per-branch scroll worsens density. Locked delivery order starts here.
**Delivers:** EndpointDrawer reorg — Matching / Responses / Faults sections (tabs); scannable branch list; Try-match **shell** (stub or “即将推出”); endpoint identity header intact
**Addresses:** MATCH-F02; FEATURES P1 Drawer IA; preserves v2.1 MatchingRuleFields
**Avoids:** Pitfall 2 (mapper wipe) — compose around same Form; regression gate on existing drawer/rule tests
**Uses:** Ant Design Tabs/Collapse/Drawer only — no new deps

### Wave W2 / Phase 18: Try-match / dry-run
**Rationale:** Verify loop is table stakes; must prove AND semantics + attribution before OR changes strings/UI.
**Delivers:** Admin try-match API + service; paste sample; log seed (method/path ± snapshot decision); draft-first (+ optional live/endpoint scopes); panel wired with hit/miss + attribution; Vitest + MockMvc/IT parity
**Addresses:** MATCH-F01; call-log replay differentiator; draft awareness; no live send
**Avoids:** Pitfalls 1, 5–8 (fork, side effects, log honesty, draft vs saved)
**Uses:** `MatchRequest` / `RoutingTable.matchContext` / `AttributionBuilder`; extract `EndpointIndexer`; extend `api/tryMatch.ts` + `logs.ts`
**Implements:** Pattern 1 (admin dry-run), Pattern 4 (log seed ≠ live send)

### Wave W3 / Phase 19: OR assert groups
**Rationale:** Engine + help + attribution + UI must land together; try-match already validates hit narrative so OR summaries extend one panel.
**Delivers:** `BodyMatcher` OR-of-AND; `assertGroups` wire + validator; AttributionBuilder group narrative; MatchingRuleFields group editor; matchingHelp/summaries; IMEX additive round-trip + docs
**Addresses:** MATCH-F03; FEATURES P1 OR groups
**Avoids:** Pitfalls 3, 4, 5, 9–11 (AND mental model, IMEX strip, attribution lies, empty groups, help drift, AST creep)
**Uses:** Existing JsonPath `evalOne`; Form.List of groups; no schemaVersion bump if additive + documented

### Phase 20 (optional closeout): Matching Studio verification
**Rationale:** Playwright journey + REQUIREMENTS/docs traceability after 17–19.
**Delivers:** E2E: configure OR → paste try-match → save → mock hit; IMEX compat checks; docs

### Phase Ordering Rationale

- **W1 → W2 → W3** matches PROJECT.md and FEATURES dependency graph: IA home → dry-run API → OR enhances attribution.
- Reversing W2/W3 forces a second try-match attribution rewrite; reversing W1/W2 mounts try-match into an unstable shell.
- Architecture patterns (indexer extract, match-only dry-run, OR-of-AND not AST) prevent the dual-plane and dual-logic failure modes competitors hit with live Test Requester.

### Research Flags

Phases likely needing deeper research / discuss during planning:
- **W2 / Phase 18:** Exact path (`/api/endpoints/try-match` vs alternatives); whether request snapshot Flyway is **must** or partial seed + `warnings[]` is enough; draft-only vs “would lose to higher-priority sibling”
- **W3 / Phase 19:** Max groups / total assert caps; Jackson unknown-property policy for older servers stripping `assertGroups`; IMEX fail-loud vs docs-only

Phases with standard patterns (skip heavy research-phase):
- **W1 / Phase 17:** Ant Design Drawer/Tabs IA — in-repo patterns; protect MatchingRuleFields contracts
- **Phase 20:** Playwright journey — established project E2E pattern

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | In-repo `pom.xml` / `package.json` + zero-new-deps verdict; call-log gap confirmed in `RequestLog` |
| Features | HIGH | PROJECT.md locks + competitor contrast (WireMock/Mockoon/MockServer/Postman) |
| Architecture | HIGH | Grounded in shipped `RoutingTable` / `BodyMatcher` / `AttributionBuilder` / dual-plane |
| Pitfalls | HIGH | Maps to W1–W3; carries v2.1 mapper/IMEX/help lessons |

**Overall confidence:** HIGH

### Gaps to Address

- **Log replay completeness:** Decide in discuss/plan W2 — partial seed (default stack) vs Flyway request snapshot
- **Try-match URL + scopes:** Finalize contract sketch from ARCHITECTURE.md
- **OR group limits:** Cap values (e.g. 8 groups / 32 asserts total) in W3 plan
- **IMEX older-server drop risk:** Confirm deserializer policy; choose fail-loud vs documented silent-drop
- **Draft vs multi-endpoint scoring:** Defer sibling-priority overlay unless discuss demands it

## Sources

### Primary (HIGH confidence)
- In-repo: `EndpointDrawer`, `MatchingRuleFields`, `BodyMatcher`, `RoutingTable`, `RouteRegistry`, `AttributionBuilder`, `RequestLog`, `api/logs.ts`, `package.json`, `pom.xml`
- `.planning/PROJECT.md` — v2.2 Matching Studio goals, delivery order, out-of-scope
- `.planning/research/STACK.md`, `FEATURES.md`, `ARCHITECTURE.md`, `PITFALLS.md` (this milestone)
- `docs/imex-compatibility.md` — schemaVersion 1 additive; nested ignoreUnknown hazard
- Prior v2.1 research / Phase 13–16 closeout — AND asserts, help=engine tests, COMPAT fail-loud

### Secondary (MEDIUM confidence)
- WireMock request matching / near-misses / Cloud Test Requester — dry-run inspiration; do not embed; live-send contrast
- Mockoon dynamic rules (OR\|AND) — group OR inspiration; do not flip Q/H to OR
- MockServer `debugMismatch` — evaluate-without-serve pattern closest to mock-board try-match
- Postman mock matching + call log — separate inspect vs dry-run; log-seed differentiator

### Tertiary (LOW confidence)
- Community WireMock OR bodyPatterns threads — pattern contrast only
- Optional Monaco for paste body — MEDIUM stack note; TextArea first

---
*Research completed: 2026-07-30*
*Milestone: v2.2 Matching Studio*
*Ready for roadmap: yes*
*Waves: W1 Drawer IA → W2 Try-match → W3 OR assert groups*
