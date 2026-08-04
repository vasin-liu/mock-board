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
| **Quick run command** | `cd mock-board-ui && npx vitest run src/components/TryMatchPanel.test.tsx` / `mvn -Dtest=EndpointIndexerTest,TryMatchServiceTest,TryMatchApiTest test` |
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
| 18-01-01 | 01 | 1 | D-03 | T-18-02 | Indexer pure compile (no script/template) | unit | `mvn -Dtest=EndpointIndexerTest test` | ❌ W0 | ⬜ pending |
| 18-01-02 | 01 | 1 | D-03 | T-18-03 | Single compile path for rebuild + draft | unit | `mvn -Dtest=EndpointIndexerTest test` | ❌ W0 | ⬜ pending |
| 18-02-01 | 02 | 2 | TRY-01, TRY-02, TRY-05 | T-18-01 | Cap body; no dispatch filter / log writer | unit | `mvn -Dtest=TryMatchServiceTest test` | ❌ W0 | ⬜ pending |
| 18-02-02 | 02 | 2 | TRY-01, TRY-02, TRY-03, TRY-05 | T-18-02 | Match+attribution only; draft/endpoint scopes | unit | `mvn -Dtest=TryMatchServiceTest,EndpointIndexerTest test` | ❌ W0 | ⬜ pending |
| 18-03-01 | 03 | 3 | TRY-01, TRY-05 | T-18-01 | Cap body; RestClient POST try-match | IT | `mvn -Dtest=TryMatchApiTest test` | ❌ W0 | ⬜ pending |
| 18-03-02 | 03 | 3 | TRY-02, TRY-03, TRY-05 | T-18-04, T-18-05 | No log write; branchId parity vs mock.port | IT | `mvn -Dtest=TryMatchApiTest,TryMatchServiceTest,EndpointIndexerTest test` | ❌ W0 | ⬜ pending |
| 18-04-01 | 04 | 4 | TRY-01..03 | T-18-03 | Server-only match; no live send | Vitest | `vitest run TryMatchPanel.test.tsx` | ⚠️ shell only | ⬜ pending |
| 18-04-02 | 04 | 4 | TRY-01..03 | T-18-02 | AttributionPayload display only; no preview | Vitest | `vitest run TryMatchPanel.test.tsx` | ❌ W0 | ⬜ pending |
| 18-05-01 | 05 | 5 | TRY-04 | T-18-04 | Incomplete seed warning always | Vitest | `vitest run TryMatchPanel.test.tsx EndpointDrawer.test.tsx` | ❌ W0 | ⬜ pending |
| 18-05-02 | 05 | 5 | TRY-01, TRY-02, TRY-04 | T-18-05 | Draft props; GET /api/logs only for seed | Vitest | `vitest run TryMatchPanel.test.tsx EndpointDrawer.test.tsx` | ✅ STUDIO | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `EndpointIndexer` (+ `EndpointIndexerTest`) — plan 18-01
- [ ] `TryMatchController` / `TryMatchService` / DTOs + RestClient `TryMatchApiTest` (parity + no log write) — plans 18-02 / 18-03
- [ ] `mock-board-ui/src/api/tryMatch.ts` — plan 18-04
- [ ] Expand `TryMatchPanel.test.tsx` (paste/run/seed/warning; keep locked title + testid) — plans 18-04 / 18-05
- [ ] EndpointDrawer props wiring tests — keep STUDIO gates green — plan 18-05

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
