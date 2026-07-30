---
phase: 17
slug: matching-studio-drawer-ia
status: ready
nyquist_compliant: true
wave_0_complete: true
created: 2026-07-30
---

# Phase 17 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Source: `17-RESEARCH.md` ## Validation Architecture + PLAN.md task map.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest ^4.1.9 + @testing-library/react ^16.3.2 + user-event ^14.6.1 |
| **Config file** | `mock-board-ui/vitest.config.ts` (`environment: jsdom`, `pool: 'threads'`, `maxWorkers: 1`, `fileParallelism: false`) |
| **Quick run command** | `cd mock-board-ui; npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx src/components/TryMatchPanel.test.tsx` |
| **Full suite command** | `cd mock-board-ui; npm test` |
| **Estimated runtime** | ~20–60 seconds (scoped); ~60–120s full UI suite |

**Windows notes:** PowerShell `;` separator; config already pins `pool: 'threads'` + `maxWorkers: 1` — do **not** add `isolate: false`. Prefer `cd mock-board-ui` then `npx vitest run …`.

---

## Sampling Rate

- **After every task commit:** Run that task’s `<automated>` verify from its PLAN.md
- **After every plan wave:** Run quick run command above (wave 1–2 may use typecheck / MatchingRuleFields gate until plan 03 lands full EndpointDrawer STUDIO suite)
- **Before `/gsd-verify-work`:** Full Vitest suite green (`npm test`); no backend Surefire/Failsafe required (UI-only layout)
- **Max feedback latency:** 60 seconds (scoped)

---

## Per-Task Verification Map

| Task ID | Plan | Task | Req ID | Behavior | Automated Command | Status |
|---------|------|------|--------|----------|-------------------|--------|
| 17-01-T1 | 17-01 | Task 1 | STUDIO-01 | Sticky identity strip + live method/path (D-03) | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ⬜ pending |
| 17-01-T2 | 17-01 | Task 2 | STUDIO-01 | Studio Tabs chrome + branch rail + reset to 匹配 (D-01, D-02) | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ⬜ pending |
| 17-02-T1 | 17-02 | Task 1 | STUDIO-02 | Matching tab compose MatchingRuleFields only (D-04, D-06) | `cd mock-board-ui; npx vitest run --maxWorkers=1 --pool=threads src/components/MatchingRuleFields.test.tsx` | ⬜ pending |
| 17-02-T2 | 17-02 | Task 2 | STUDIO-02 | Responses/Faults ownership + Alert reword + 响应 reminder (D-04, D-05) | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ⬜ pending |
| 17-03-T1 | 17-03 | Task 1 | STUDIO-03 | Create TryMatchPanel once + wire 试匹配 (D-08, D-09) | `cd mock-board-ui; npx vitest run --maxWorkers=1 --pool=threads src/components/TryMatchPanel.test.tsx` | ⬜ pending |
| 17-03-T2 | 17-03 | Task 2 | STUDIO-01 | openStudioTab + migrate delay/fault/script suites (D-10) | `cd mock-board-ui; npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx` | ⬜ pending |
| 17-03-T3 | 17-03 | Task 3 | STUDIO-01, STUDIO-02, STUDIO-03 | D-10 STUDIO describe + MatchingRuleFields gate | `cd mock-board-ui; npx vitest run --maxWorkers=1 --pool=threads src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx src/components/TryMatchPanel.test.tsx` | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

### Requirement → plan coverage

| Req ID | Behavior | Plans | Automated Command |
|--------|----------|-------|-------------------|
| STUDIO-01 | Four studio tabs; branch rail; sticky method/path | 17-01, 17-03 | EndpointDrawer.test.tsx (D-10 in 17-03) |
| STUDIO-02 | MatchingRuleFields under 匹配; suite green | 17-02, 17-03 | MatchingRuleFields.test.tsx |
| STUDIO-03 | try-match-panel + 试匹配（不发真实请求） | 17-03 | TryMatchPanel.test.tsx + EndpointDrawer STUDIO describe |

---

## Wave 0 Requirements

Existing infrastructure covers the phase — gaps are test cases + layout refactor, not tooling:

- [x] Framework install: none (Vitest already configured) — Wave 0 N/A for tooling
- [x] Plans map D-10 cases to 17-03-T2/T3 (`openStudioTab` + STUDIO describe)
- [x] TryMatchPanel.test.tsx owned by 17-03-T1
- [x] MatchingRuleFields regression gate on 17-02-T1 and 17-03-T3

`wave_0_complete: true` because no MISSING framework/scaffold blocks plan execution; test-case gaps are owned by PLAN tasks with `<automated>` verifies.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Sticky method/path strip visual stickiness inside Drawer scroll | STUDIO-01 #4 | CSS sticky inside Ant Drawer scroll is brittle in jsdom | Open drawer, scroll branch detail; confirm method/path strip remains visible |
| Tab panel visual density / no double section titles | STUDIO-01 | Pure visual IA | Confirm 匹配/响应/故障/试匹配 tabs replace stacked「匹配条件」+「响应配置」long scroll |

*Interactive behaviors (tab switch, MatchingRuleFields mount, try-match shell text, save) are automated.*

---

## Suggested Locked Assertions (from RESEARCH / CONTEXT)

1. Studio tabs exist with labels 匹配 / 响应 / 故障 / 试匹配
2. Under Matching: `MatchingRuleFields` still mounts (Query/Header/Body nested tabs or existing testids)
3. `getByTestId('try-match-panel')` visible with phrase **试匹配（不发真实请求）**
4. Method + path form values remain visible (sticky strip / live watch)
5. Existing MatchingRuleFields.test.tsx suite stays green (STUDIO-02)
6. Existing EndpointDrawer delay/fault/JSON_ASSERT cases updated to open correct studio tab first

---

## Threat refs (ASVS light — UI layout only)

| ID | Pattern | Mitigation |
|----|---------|------------|
| T-17-01 | Accidental mock-plane send from try-match shell | Disabled action; no API client; locked “不发真实请求” copy |
| T-17-02 | XSS via Empty/description strings | Static Ant Empty strings only — no `dangerouslySetInnerHTML` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING framework references (test cases owned by plans)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** planner signed-off 2026-07-30 (revision iteration 1 — wave structure aligned to ROADMAP)
