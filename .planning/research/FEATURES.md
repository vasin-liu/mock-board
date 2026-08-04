# Feature Research

**Domain:** Matching Debug Depth — confirmed live send, panel near-miss, optional request snapshots (mock-board milestone **v2.3**)
**Researched:** 2026-08-04
**Confidence:** HIGH

> **Scope:** Subsequent milestone on shipped v2.2 (Matching Studio Drawer IA, evaluate-only try-match, OR assert groups, attribution, IMEX). Maps table stakes vs differentiators vs anti-features for: (1) MATCH-F06 confirmed live send to local mock plane, (2) MATCH-F08 try-match panel near-miss + failed assert summaries, (3) TRY-F01 optional call-log request snapshot with body truncation (~64KB). Out of scope: MATCH-F04 multipart, MATCH-F05 OAS→JSON_ASSERT, MATCH-F07 full boolean AST, log-side near-miss, PROXY/STATE/Webhook.

## Competitor Patterns (How Peers Do It)

### Confirmed / live send from editor

| Product | Pattern | Side effects |
|---------|---------|--------------|
| **WireMock Cloud** | Stub form “Test Requester” — configure sample → **Send** against the live mock API host | Full stub path: response, delays, journal entry; no separate evaluate-only mode in UI |
| **WireMock OSS** | No in-UI try panel; admin near-miss / request journal APIs; clients hit mock port directly | Live by definition |
| **Mockoon** | No dry-run panel; user calls the running server (curl / client); Logs tab shows outcome | Always live; first-matching response rules |
| **MockServer** | Split: `PUT /mockserver/debugMismatch` = **analyze without serving**; live traffic separate; `replay` re-issues recorded requests | Diagnose ≠ dispatch; live path writes event log |

**Industry split:** Cloud UIs (WireMock Cloud) default to live send. Programmatic / shared-server tools (MockServer `debugMismatch`, mock-board v2.2) prefer evaluate-only. mock-board already chose the safer default; v2.3 adds **opt-in confirmed** live send to close the “did it really work on the mock plane?” gap without abandoning that default. [Confidence: HIGH — WireMock Cloud docs; MockServer debugMismatch docs; mock-board `TryMatchService` javadoc]

### Near-miss / mismatch diagnostics

| Product | Pattern | Granularity |
|---------|---------|-------------|
| **WireMock** | Distance-ranked “near misses”: stubs closest to a request (or requests closest to a pattern); `/__admin/near-misses/request`, `/request-pattern`, unmatched convenience | Numeric `matchResult.distance`; useful for typo-class misses |
| **WireMock.Net** | Partial match score on unmatched journal entries (`PartialRequestMatchResult` per matcher) | Per-matcher score (Path/Method/Body) |
| **MockServer** | `debugMismatch` / `explainUnmatched`: closest expectation by matched-field count; per-field `differences` + remediation hints; optional 404 diagnostic body/header | Field-level expected vs actual; fail-fast vs full compare toggles |
| **Mockoon** | No ranked near-miss; Logs show served route/response; rules are first-match OR\|AND within response | Hit/miss only — “why not branch B?” is manual |

**Takeaway for MATCH-F08:** Table stake is **explain miss with closest candidates + failed clauses**, not WireMock’s full distance algebra. MockServer-style field/assert summaries map better onto mock-board’s existing `AttributionBuilder` + `JSON_ASSERT` (incl. OR groups). Keep scope **panel-only** (evaluate path); do not mirror WireMock’s journal-wide near-miss APIs this milestone. [Confidence: HIGH]

### Request snapshots in call / request journals

| Product | Pattern | Limits / safety |
|---------|---------|-----------------|
| **Mockoon** | Logs UI always shows full request (headers, query, body) + response; optional “Log the full transactions” for file/CLI (warns disk growth); redacts sensitive headers in file/API/CLI output | Desktop-first; always-on UI fidelity |
| **WireMock** | Request journal stores full requests by default (needed for verify); `maxRequestJournalEntries`; optional **response** body truncation (`maxLoggedResponseSize`); journal disable for load tests | Heap OOM risk if unbounded; request bodies largely untruncated by default |
| **MockServer** | In-memory event log of received requests for verify/retrieve; full request bodies available to matchers | Verification-oriented, not a durable shared DB |
| **mock-board today** | `RequestLog` / `CallLogEvent`: method, path, sizes, `requestBodyTruncated` flag, attribution — **bodies/query/headers never stored** (v1 D-02–D-04). Try-match log seed honestly warns incomplete | Shared H2/PG team server → storage + privacy matter more than Mockoon desktop |

**Takeaway for TRY-F01:** Optional snapshot + ~64KB body cap is the right middle ground — unlocks one-click try-match replay (closes the UI warning) without Mockoon always-on / WireMock unbounded journal. Prefer **opt-in** (global or per-env), truncation flag, and sensitive-header redaction (Mockoon pattern) before storing Authorization/Cookie. [Confidence: HIGH]

## Feature Landscape

### Table Stakes (Users Expect These)

Users who already use Matching Studio + try-match will treat these as “debug depth finished.” Missing them leaves the v2.2 honest gaps (no live proof; miss = opaque; log seed incomplete). [Confidence: HIGH]

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Evaluate-only remains the default try-match** | v2.2 contract (TRY-05); MockServer-style safety on shared servers; accidental fault/delay from every “试匹配” is unacceptable | LOW | MATCH-F06 must not flip default. Keep `TryMatchService.evaluate` path; live send is a second action |
| **Explicit confirm before live send** | WireMock Cloud Send is one click but cloud mocks are isolated; team-shared mock-board can hit timeouts/RST/malformed and pollute logs | LOW–MEDIUM | Modal or two-step: name side effects (写日志、可触发故障、走 mock 端口). Cancel = no dispatch |
| **Live send hits local mock plane (not admin rewrite)** | “真发” means same path as clients: dual-port mock URL, registry, delay scheduler, logging | MEDIUM–HIGH | Prefer HTTP to mock base URL (parity) or internal dispatch that **must** write `CallLogEvent` + apply faults. Draft-scope live send needs clear rule: only **saved/live** routes, or save-first |
| **On miss / soft-miss: show near-miss branches in panel** | WireMock near-miss + MockServer closest-match are the debugging muscle memory; hit-only try-match feels unfinished once multi-branch + JSON_ASSERT exist | MEDIUM–HIGH | Top-N sibling branches for the matched endpoint (or closest endpoints if NO_MATCH). Reuse match engine — may need non-short-circuit evaluation for candidates |
| **Failed assert / rule summaries on near-miss** | MockServer `differences` / “because”; attribution already names matched rules — miss needs the inverse | MEDIUM | Per near-miss branch: which Query/Header/Body assert failed (group index + op + expected vs actual when cheap). Extend try-match response DTO; do **not** require AttributionPayload shape change for logs |
| **Optional request snapshot so log → try-match is complete** | UI already says logs lack Query/Header/Body; Mockoon/WireMock journals always had bodies | MEDIUM | TRY-F01. Opt-in persist query + headers + body (truncate ~64KB); set/clear `requestBodyTruncated`; upgrade log-seed path in `TryMatchPanel` |
| **Truncation + size metadata visible in UI** | WireMock truncates responses; Mockoon warns on full file logs; users must know replay may be partial | LOW | Show “已截断” on log detail + try-match seed banner when truncated |

### Differentiators (Competitive Advantage)

Aligned with Core Value (“配置即生效” + safe team shared server) and shipped Studio strengths. [Confidence: HIGH]

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| **Default dry-run + confirmed live (hybrid)** | WireMock Cloud is live-only; MockServer diagnose-only in one API. mock-board offers both in one panel with safety gate — unique for shared-team UX | MEDIUM | Differentiator is the **gate**, not the send itself |
| **Panel near-miss without log pollution** | WireMock/MockServer put diagnostics on journal/404; we keep MATCH-F08 in try-match only — quieter production logs, faster editor loop | MEDIUM | Explicit PROJECT out-of-scope: log-side near-miss |
| **Assert-aware near-miss (OR groups)** | Competitors’ distance scores don’t speak `JSON_ASSERT` group/`||` vocabulary; our summaries can say “组 2 断言 EQ $.status” | MEDIUM | Depends on v2.2 OR groups + AttributionBuilder language; huge leverage if miss copy matches hit attribution |
| **Opt-in truncated snapshot (not always-on)** | Safer than Mockoon desktop always-full; more useful than today’s method/path-only; fits durable PG/H2 | MEDIUM | Config flag + Flyway columns/JSON; default **off** preserves v1 storage contract until ops enable |
| **Live send result linked back to call log** | After confirm-send, deep-link or show new log row id in panel — closes Studio ↔ Logs loop | LOW–MEDIUM | Natural follow-on once F06 writes logs; nice differentiator, can ship with F06 |

### Anti-Features (Commonly Requested, Often Problematic)

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| **Live send as default / auto-send on edit** | Matches WireMock Cloud Test Requester | Shared-server faults, log spam, dual-port confusion; undoes TRY-05 | Default evaluate; confirm for live |
| **WireMock-style global distance ranking API** | Familiar from OSS verifying docs | New scoring model + admin endpoints; overkill when assert failure lines suffice | Panel candidate list + failed clause summaries (MATCH-F08) |
| **Near-miss on every call-log / 404 body** | MockServer optional `attachMismatchDiagnosticToResponse` | Inflates log storage, leaks config to callers, noisy for demo traffic | Panel-only this milestone; revisit later if needed |
| **Always-on unbounded request body storage** | Mockoon Logs feel “complete” | DB growth, PII on shared server, OOM/IO (WireMock journal lessons) | Opt-in + ~64KB truncate + redaction |
| **Store full response bodies in snapshot** | Symmetric with request | Doubles storage; try-match replay only needs request | Request-only snapshot (TRY-F01); keep response size/type metadata |
| **Live send against unsaved draft without save** | Edit → prove immediately | Mock plane only serves registry snapshot; draft≠live causes false confidence | Live send uses **live/saved** scope; evaluate keeps draft-first |
| **In-panel fault sleep / timeout wait** | “See real delay” | Blocks UI for seconds–minutes; RST hard to represent in browser | Live send may wait with timeout + cancel; document long-fault caveat; prefer short test faults |
| **MATCH-F04 / F05 / F07 / PROXY / STATE** | Scope creep while “debugging” | Separate product tracks | Keep Out of Scope |

## Feature Dependencies

```
v2.2 TryMatchService.evaluate (dry-run)
    └──requires──> Shared EndpointIndexer + matchContext + AttributionBuilder
    └──enhances──> MATCH-F08 near-miss payload on same evaluate API
                       └──requires──> Candidate branch evaluation (may extend matcher beyond first-hit)

MATCH-F06 confirmed live send
    └──requires──> Existing evaluate UX (sample form / log seed)
    └──requires──> Mock-plane reachability (base URL) + dispatch/logging/fault path
    └──conflicts──> Changing default from evaluate-only
    └──enhances──> Call log list (new rows from panel sends)

TRY-F01 request snapshot
    └──requires──> RequestLog schema + CallLogEvent / writer changes (Flyway)
    └──enhances──> TryMatchPanel log seed (complete sample)
    └──enhances──> MATCH-F06 (live send produces snapshot-capable logs when enabled)
    └──conflicts──> Always-on unbounded body persist (do not)

MATCH-F08 panel near-miss
    └──requires──> Try-match response DTO extension (nearMisses[], failedAsserts[])
    └──enhances──> OR assert group miss copy (v2.2)
    └──conflicts──> Persisting near-miss into request_log this milestone
```

### Dependency Notes

- **F08 on evaluate path first:** Near-miss is useful without live send; implement on dry-run so draft rules get diagnostics before save. Live send can reuse the same diagnostic block after response returns (optional).
- **F06 after or parallel to F08:** Independent backend; UI shares TryMatchPanel. Prefer shipping confirm UX without blocking near-miss.
- **TRY-F01 unblocks honest log replay:** Today seed is method/path-only (`TryMatchPanel` incomplete banner). Snapshot is the dependency that makes “从日志填充” table-stakes complete; F06 live sends then produce richer logs when snapshot enabled.
- **Engine cost for near-miss:** First-match short-circuit cannot explain losers. Plan a bounded “evaluate top candidates” (same endpoint branches, or top-N by path) — Medium complexity, highest research risk in F08.
- **Draft vs live for F06:** Evaluate stays draft-first (v2.2). Live send should target **saved registry** only, with copy that unsaved draft changes are not on the mock plane.

## MVP Definition

### Ship in v2.3 (Matching Debug Depth)

- [ ] **MATCH-F06** — Default evaluate-only; confirmed “真发” to local mock plane (writes logs, can trigger faults) — why: prove config-is-live without making dry-run unsafe
- [ ] **MATCH-F08** — Try-match panel shows near-miss branches + failed assert/rule summaries — why: table-stakes miss debugging; panel-only
- [ ] **TRY-F01** — Optional call-log request snapshot (query/headers/body), body truncate ~64KB + truncated flag — why: complete log→try-match; close v2.2 honest gap
- [ ] **Tests** — Backend IT for live-send side effects + evaluate unchanged; near-miss unit/IT; Flyway snapshot round-trip; Vitest panel confirm + near-miss render; Playwright journey optional for confirm-send — why: automated-testing rule

### Add After Validation (v2.3.x / next)

- [ ] Sensitive-header redaction policy on stored snapshots (Mockoon-style)
- [ ] Deep-link from live-send result → call log row
- [ ] Richer expected-vs-actual diffs beyond assert summary strings
- [ ] Configurable truncate ceiling (ops) if 64KB proves wrong

### Future Consideration (explicitly not v2.3)

- [ ] Log-detail near-miss / unmatched journal APIs (WireMock-style)
- [ ] Attach near-miss diagnostics to mock-plane 404 bodies
- [ ] MATCH-F04 multipart; MATCH-F05 OAS→JSON_ASSERT; MATCH-F07 boolean AST
- [ ] PROXY / STATE / Webhook / AUTH admin

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Evaluate-only default preserved | HIGH | LOW | P1 |
| Confirm gate + live send (MATCH-F06) | HIGH | MEDIUM–HIGH | P1 |
| Panel near-miss + failed asserts (MATCH-F08) | HIGH | MEDIUM–HIGH | P1 |
| Optional request snapshot + truncate (TRY-F01) | HIGH | MEDIUM | P1 |
| Log seed uses full snapshot when present | HIGH | LOW | P1 (with TRY-F01) |
| Snapshot header redaction | MEDIUM | LOW–MEDIUM | P2 |
| Live-send → log deep-link | MEDIUM | LOW | P2 |
| WireMock distance API / log near-miss | LOW (this mile) | HIGH | P3 / anti |
| Always-on full body + response body store | LOW | MEDIUM | Anti |

**Priority key:** P1 = must ship in v2.3 · P2 = should have soon after · P3 = defer / avoid

## Competitor Feature Analysis

| Capability | WireMock / Cloud | Mockoon | MockServer | mock-board v2.3 approach |
|------------|------------------|---------|------------|---------------------------|
| Editor try / test | Cloud: live Send | Call live server | `debugMismatch` analyze | **Hybrid:** default evaluate + confirmed live |
| Near-miss | Distance-ranked stubs/requests | None (logs only) | Closest expectation + field diffs | **Panel** near-miss branches + assert failure summaries |
| Request journal body | Full by default; entry cap; response truncate | Full in UI; optional full file tx + redact | Full for verify | **Opt-in** snapshot, **~64KB** request truncate, no response body |
| Side-effect safety | Live send = side effects | Always live | Diagnose separate from serve | Confirm modal names 写日志 / 故障 |
| Shared DB persistence | Usually in-memory journal | Desktop / file | In-memory events | H2/PG — opt-in matters |

## Complexity & Existing Surface (Implementation Anchors)

| Area | Existing seam | v2.3 delta |
|------|---------------|------------|
| Dry-run | `TryMatchService` / `TryMatchController` — never dispatch, delay, render, or persist logs | Keep; extend response for F08; do not overload evaluate into live |
| Panel | `TryMatchPanel.tsx` — paste + log seed + incomplete-seed banner | Confirm control for F06; near-miss result UI; seed from snapshot fields |
| Logging | `CallLogEvent` / `RequestLog` — sizes + truncated **flag**, no body | Optional snapshot columns/JSON; writer truncation; API expose for seed |
| Attribution | `AttributionPayload` — hit narratives | F08 may add **try-match-only** near-miss DTOs rather than bloating persisted attribution |
| Matching | `matchContext` first-hit | F08 needs candidate evaluation / miss reasons — highest engine touch |

## Sources

- [WireMock Verifying / Near misses](https://wiremock.org/docs/verifying/) — distance-ranked near misses, request journal, unmatched — **HIGH**
- [WireMock Configuration — request journal / logged response size](https://wiremock.org/docs/configuration/) — journal caps, response truncation — **HIGH**
- [WireMock Cloud Test Requester / stub testing](https://docs.wiremock.io/samples/mock-rest-api) — live Send from stub UI — **HIGH**
- [Mockoon Requests logging](https://mockoon.com/docs/latest/logging-and-recording/requests-logging/) — full UI logs, optional full transactions, disk warning, header redaction — **HIGH**
- [Mockoon Dynamic rules](https://mockoon.com/docs/latest/route-responses/dynamic-rules/) — first-match responses; no near-miss ranking — **HIGH**
- [MockServer Troubleshooting Matching](https://www.mock-server.com/mock_server/troubleshooting_matching.html) — `debugMismatch`, closest match, field differences — **HIGH**
- [MockServer request-processing / debugMismatch](https://github.com/mock-server/mockserver-monorepo/blob/master/docs/code/request-processing.md) — analyze vs serve; explainUnmatched — **HIGH**
- mock-board codebase: `TryMatchService`, `TryMatchPanel`, `CallLogEvent`, `RequestLog` (bodies never stored) — **HIGH** (primary)
- `.planning/PROJECT.md` v2.3 Active / Out of Scope — milestone contract — **HIGH**

---
*Feature research for: mock-board Matching Debug Depth (v2.3)*
*Researched: 2026-08-04*
*Overwrites prior v2.2 Matching Studio FEATURES.md content*
