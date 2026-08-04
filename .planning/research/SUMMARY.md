# Project Research Summary

**Project:** mock-board (第三方接口模拟与响应服务)
**Domain:** Matching Debug Depth — confirmed live send, panel near-miss, optional request snapshot (milestone **v2.3**)
**Researched:** 2026-08-04
**Confidence:** HIGH

## Executive Summary

mock-board v2.3 deepens Matching Studio debugging on a **shipped** evaluate-only try-match + dual-port mock plane — not a greenfield product. Experts (WireMock Cloud, MockServer, Mockoon) split on dry-run vs live send and on journal body capture; mock-board’s recommended approach is a **hybrid**: keep Phase 18 evaluate-only as the default and primary CTA; add **opt-in confirmed「真发」** via admin `RestClient` loopback to `127.0.0.1:${mock.port}`; add **panel-only** near-miss + failed-assert summaries (MockServer-style field diffs, not WireMock distance on the hot path); and add **optional truncated request snapshots** on call logs so log→try-match seed can be complete.

**Zero new Maven/npm dependencies.** Extend first-party seams: `TryMatchService` / `TryMatchPanel`, matcher diagnose APIs beside boolean `matches()`, Flyway V5 snapshot columns, Ant Design Modal confirm. Live send must not collapse dual-port isolation or mutate `RouteRegistry` for drafts; near-miss must never change `BranchSelector` winners; snapshots must be opt-in, capped (~64 KiB), and header-redacted at write.

**Key risks:** blurring dry-run/live (accidental faults/logs on a shared server), forking match semantics for ranking, and persisting secrets via default-on bodies. Mitigate with separate live endpoint + server `confirm` gate, diagnostic-only near-miss budgets, and snapshot default **off** with truncation/seed-completeness contracts. See STACK.md, FEATURES.md, ARCHITECTURE.md, PITFALLS.md.

## Key Findings

### Recommended Stack

v2.3 is **application-code only** on the locked JDK 21 / Spring Boot 4.1 / React 19 / Ant Design 6.4 stack. Live send uses Spring **`RestClient`** (already on classpath; same pattern as dual-port ITs) — not browser CORS to the mock port, not WireMock/MockServer embedding, not an in-process fake dispatcher. Near-miss is a **TryMatchResponse DTO extension** plus diagnose helpers on existing matchers. Snapshot is **Flyway + JPA/entity/writer** additive fields — no HAR parsers, TanStack Query, axios, or ranking libraries.

**Core technologies:**
- Spring `RestClient` + `MockDispatchFilter`: admin-mediated loopback live send — true logs/faults/render without new HTTP client or CORS
- Existing `TryMatchService.evaluate` + matcher diagnose APIs: default dry-run unchanged; near-miss is admin-only cost
- Flyway / `RequestLog` / `CallLogEvent`: optional truncated query/headers/body snapshot — storage change, not stack change
- Ant Design Modal / Alert / Descriptions: confirm gate + near-miss UI — already in `package.json`
- Vitest + Playwright + MockMvc/RestClient ITs: automated-testing rule for confirm, near-miss, snapshot seed

### Expected Features

Three P1 table stakes close v2.2 honest gaps (no live proof; miss opaque; log seed incomplete). Differentiators are the **safety gate** (dry-run default + confirm), **panel-only** near-miss (no log pollution), and **assert/OR-group-aware** failure copy — not WireMock distance APIs or Mockoon always-on full journals.

**Must have (table stakes):**
- Evaluate-only remains default try-match (TRY-05) — users expect no accidental side effects
- Explicit confirm before live send to local mock plane (MATCH-F06) — writes logs; may delay/fault/script
- Panel near-miss branches + failed assert/rule summaries (MATCH-F08) — miss debugging muscle memory
- Optional request snapshot + ~64KB truncate + visible truncated metadata (TRY-F01) — complete log→try-match seed

**Should have (competitive):**
- Hybrid dry-run + confirmed live in one panel — safer than WireMock Cloud live-only for shared servers
- Assert-aware near-miss (OR groups) in Attribution-compatible vocabulary
- Live-send result ↔ call-log link (P2-friendly; can ship with F06)
- Opt-in snapshot (not always-on) + header redaction (P2 if not in MVP)

**Defer (v2.3+ / anti):**
- Log-detail near-miss / unmatched journal APIs; near-miss on 404 bodies
- Always-on unbounded body + response-body storage; live-as-default; draft live without save
- MATCH-F04 multipart, MATCH-F05 OAS→assert, MATCH-F07 boolean AST; PROXY/STATE/Webhook

### Architecture Approach

Preserve dual-port isolation and immutable `RoutingTable`. Extend **three concerns separately**: (1) snapshot capture in `MockDispatchFilter.finalizeLog` → writer; (2) `NearMissDiagnostics` on evaluate only; (3) `TryMatchLiveSender` loopback to mock.port with server confirm. Do not overload `POST /try-match` into live, persist near-miss on `request_log`, or extract a parallel dispatcher that drifts from the filter.

**Major components:**
1. `TryMatchLiveSender` + `/try-match/live` — confirm gate, loopback HTTP, map status/body preview/log hint
2. `NearMissDiagnostics` + matcher diagnose helpers — ranked nearMisses[] / FailedAssertDetail; boolean winners unchanged
3. Request snapshot path (`V5__…`, `CallLogEvent`, writer, log DTOs, panel seed) — optional truncated body/query/headers + completeness warnings

### Critical Pitfalls

1. **Live shares dry-run button/API** — separate endpoint + server `confirm`; primary CTA stays evaluate-only; dry-run IT asserts zero logs/faults
2. **Live against unsaved draft / registry hot-patch** — live = saved registry only; dirty form disables live; evaluate stays draft-first
3. **Near-miss forks match semantics (WireMock distance on hot path)** — diagnostic projection only; winner path unchanged; budget N candidates
4. **Snapshot default-on / secrets / unbounded body** — opt-in default **false**; 64 KiB cap at persist; redact Authorization/Cookie at write
5. **Truncation/seed completeness lie** — seedCompleteness / warnings[] enum; do not leave Phase 18 “仅方法与路径” Alert lying after snapshots ship

## Implications for Roadmap

Based on research, suggested phase structure (**Phases 20–22** continuing after v2.2 Phase 19). **Reconciled order:** dependency-safe **snapshot → near-miss → live send** (ARCHITECTURE), not PITFALLS’ blast-radius-first W1→W2→W3.

### Phase 20: Request Snapshot (TRY-F01)
**Rationale:** Foundational storage + seed honesty with **no** destructive CTA risk. Unlocks complete log→try-match samples that improve fixtures and UX for near-miss and live-send verification. Flyway-only for this feature among the three.
**Delivers:** `V5__request_log_snapshot`; entity/event/writer/DTO; dispatch capture + header redaction; opt-in config; TryMatchPanel seed from snapshot; seedCompleteness / warnings[]; ITs (default-off, truncate, redaction)
**Addresses:** TRY-F01; log seed uses full snapshot when present; truncation metadata visible
**Avoids:** Pitfalls 5, 6, 10, 13 — opt-in default off; one writer path; completeness contract; PG-compatible types
**Uses:** Existing Flyway/JPA JSONB patterns; `mock.logs.snapshot-*` knobs

### Phase 21: Panel Near-Miss (MATCH-F08)
**Rationale:** Still evaluate-only — ships Studio miss-debug value before introducing a destructive control. Engine diagnose work is independent of Flyway but benefits from Phase 20 snapshot-backed samples for assert-heavy fixtures. Must not wait on live send.
**Delivers:** `NearMissDiagnostics`; `BodyMatcher`/`QueryMatcher`/`HeaderMatcher` diagnose APIs; `TryMatchResponse.nearMisses`; panel list + Chinese summaries; unit/service/Vitest tests; winner-selection golden tests unchanged
**Addresses:** MATCH-F08 panel near-miss + failed asserts; assert/OR-group-aware copy
**Avoids:** Pitfalls 3, 4, 8, 12 — no distance in `BranchSelector`; budget N; panel-only (no log column); server-structured DTOs
**Implements:** Architecture Pattern 2 (evaluate-path diagnostics)

### Phase 22: Confirmed Live Send (MATCH-F06)
**Rationale:** Highest shared-server blast radius — ship **last** once seed/near-miss panel UX is stable. Benefits from Phase 20: live traffic can produce snapshot-capable logs when enabled, proving the Studio↔Logs loop. Safety gates from PITFALLS apply **inside** this phase (they are not a reason to build live first).
**Delivers:** `POST …/try-match/live` + `confirm:true`; `TryMatchLiveSender` loopback; Modal UX listing side effects; dirty/save gate; parity IT (dry-run branchId ≡ live log ≡ mock-port); Vitest confirm + in-flight; optional Playwright journey; preserve evaluate primary CTA
**Addresses:** MATCH-F06; optional live→log deep-link (P2 stretch)
**Avoids:** Pitfalls 1, 2, 7, 9, 11 — separate API + server confirm; saved-only live; no browser CORS; no CTA regression
**Implements:** Architecture Pattern 3 (mock-port loopback)

### Phase Ordering Rationale

- **Prefer dependency-safe order over PITFALLS’ W1-first:** PITFALLS argued live-send first because blast radius feels highest. That concern is real but is addressed by **phase-internal** contracts (confirm, saved-only, dry-run ITs) — not by sequencing live before storage/diagnostics. Snapshot has zero side-effect UX risk and **enables complete log→try-match seed**, which improves debug quality of both near-miss and live send.
- **Near-miss before live:** Diagnostics stay on the safe evaluate path; users get miss explanation without a destructive button. Avoids confusing “near miss” chrome with “send.”
- **Live last:** Intentional side effects; reuses snapshot-backed logs for verification; must not regress Phase 18 dry-run default.
- **Do not** implement live by mutating evaluate without confirm; **do not** persist near-miss on `request_log` this milestone.
- **Default reconciliation:** STACK/FEATURES/PITFALLS agree snapshot should be **opt-in (default off)** on a shared server; treat ARCHITECTURE’s “default on for LAN” as a deploy profile choice, not the product default.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 20:** Exact H2 `MODE=PostgreSQL` vs PG column types for body/query/headers (follow V3 jsonb patterns); whether Call Logs detail shows body viewer or seed-only; retention/backup copy
- **Phase 21:** Diagnose helper reuse vs duplicated rule checks (avoid boolean/diagnose drift); ranking formula (failed-rule count vs MockServer field count); always-on nearMisses vs `includeNearMisses` flag
- **Phase 22:** Live transport edge cases (loopback vs rare deploy topologies); timeout UX when DELAY/TIMEOUT faults fire; optional `requestLogId` discovery without hard coupling

Phases with standard patterns (skip research-phase):
- **Phase 20 UI seed wiring:** Extend existing `TryMatchPanel` / `logs.ts` patterns once DTO contract is fixed
- **Phase 22 Ant Design Modal confirm:** Well-documented antd confirm + Vitest gate patterns once API contract locked

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | In-repo verification; zero-new-deps verdict; RestClient already in ITs |
| Features | HIGH | Competitor docs (WireMock/MockServer/Mockoon) + PROJECT.md locks + codebase seams |
| Architecture | HIGH | Grounded in shipped try-match/dispatch/log code; clear component map |
| Pitfalls | HIGH | Phase 18 security/CONTEXT lineage + shared-server failure modes; WireMock distance issues as contrast |

**Overall confidence:** HIGH

### Gaps to Address

- **Snapshot default on vs off:** Research consensus for shared server = **default off**; allow env override. Lock in REQUIREMENTS/CONTEXT.
- **Live-send log id discovery:** Soft hint vs sync return — decide in Phase 22 CONTEXT; do not block MVP on deep-link.
- **Body field-level redaction:** Out for v2.3 unless cheap key denylist; document residual body PII risk.
- **Near-miss on hits (runner-ups):** ARCHITECTURE recommends always returning capped nearMisses including on hit; validate UX copy so users don’t treat #1 near-miss as winner.
- **PITFALLS vs ARCHITECTURE phase order:** Resolved in this SUMMARY — use Phases 20→21→22; map PITFALLS W1/W2/W3 prevention checklists onto 22/21/20 respectively.

## Sources

### Primary (HIGH confidence)
- In-repo: `TryMatchService`, `TryMatchPanel`, `RequestLog`, `CallLogEvent`, `MockDispatchFilter`, `BranchSelector`, `BodyMatcher`, `V3__request_log.sql`, `pom.xml`, `mock-board-ui/package.json`
- `.planning/PROJECT.md` — v2.3 Matching Debug Depth scope & out-of-scope
- Phase 18 CONTEXT / SECURITY — evaluate-only, draft-first, honest partial seed, deferred F06/TRY-F01
- WireMock Verifying / Cloud Test Requester docs; MockServer `debugMismatch` docs; Mockoon request logging docs

### Secondary (MEDIUM confidence)
- WireMock near-miss distance issues (#1817, #1611) — performance/early-exit contrast
- holomekc/wiremock GUI “Test mapping” — live-send UX precedent
- Prior v2.2 research files — zero-new-deps baseline; call-log body gap as Future TRY-F01

### Tertiary (LOW confidence)
- Exact live-send `requestLogId` sync strategy under async DelayScheduler — validate in Phase 22
- Whether snapshot default-on is acceptable for private LAN-only deploys — ops decision, not library choice

---
*Research completed: 2026-08-04*
*Ready for roadmap: yes*
*Milestone: v2.3 Matching Debug Depth — overwrites prior v2.2 SUMMARY*
