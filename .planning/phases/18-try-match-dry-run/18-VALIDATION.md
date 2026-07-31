---
phase: 18
slug: try-match-dry-run
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-31
---

# Phase 18 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter + failsafe (`*IT.java`); Vitest 4 + RTL + jsdom |
| **Config file** | `mock-board-ui/vitest.config.ts` (`pool: threads`, `maxWorkers: 1`) |
| **Quick run command** | `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` / `mvn -Dtest=EndpointIndexerTest,TryMatchServiceTest test` |
| **Full suite command** | `mvn verify` + `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~120–300 seconds (full); ~15–40s quick FE |

---

## Sampling Rate

- **After every task commit:** Run targeted Vitest file(s) and/or targeted `*Test`
- **After every plan wave:** Run `mvn test` + `npm test`
- **Before `/gsd-verify-work`:** `mvn verify` + full UI suite must be green
- **Max feedback latency:** 300 seconds (full); prefer <40s quick

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 18-01-01 | 01 | 1 | D-03 | — | N/A | unit | `mvn -Dtest=EndpointIndexerTest test` | ❌ W0 | ⬜ pending |
| 18-02-01 | 02 | 2 | TRY-01, TRY-05 | T-18-01 | Cap body; no MockDispatchFilter | IT | RestClient POST `/api/endpoints/try-match` | ❌ W0 | ⬜ pending |
| 18-02-02 | 02 | 2 | TRY-02 | — | Draft vs endpoint scopes | IT | Draft ephemeral vs endpointId | ❌ W0 | ⬜ pending |
| 18-02-03 | 02 | 2 | TRY-05 | T-18-02 | No log write; no delay | IT | Log count unchanged; parity branchId | ❌ W0 | ⬜ pending |
| 18-03-01 | 03 | 3 | TRY-01..04 | — | N/A | Vitest | `vitest run TryMatchPanel.test.tsx` | ⚠️ shell only | ⬜ pending |
| 18-03-02 | 03 | 3 | TRY-03 | — | Reuse AttributionPayload | Vitest | Result region renders payload fields | ❌ W0 | ⬜ pending |
| 18-03-03 | 03 | 3 | STUDIO regress | — | Keep tabs/testid | Vitest | EndpointDrawer STUDIO suite | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `EndpointIndexer` (+ `EndpointIndexerTest`) — extract before/with API
- [ ] `TryMatchController` / `TryMatchService` / DTOs + RestClient IT (parity + no log write)
- [ ] `mock-board-ui/src/api/tryMatch.ts`
- [ ] Expand `TryMatchPanel.test.tsx` (paste/run/seed/warning; keep locked title + testid)
- [ ] EndpointDrawer props wiring tests — keep STUDIO gates green

*Existing infrastructure (Vitest config, failsafe, AttributionBuilderTest) covers frameworks — Wave 0 is new phase files only.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual density of paste form in 试匹配 tab | TRY-01 | Pure layout | Open drawer → 试匹配 → scan editors vs Matching tab density |

*Interactive behaviors (run, seed warning, API errors) are automated.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 300s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
