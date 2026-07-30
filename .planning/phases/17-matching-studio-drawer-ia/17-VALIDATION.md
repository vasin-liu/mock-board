---
phase: 17
slug: matching-studio-drawer-ia
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-30
---

# Phase 17 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Source: `17-RESEARCH.md` ## Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest ^4.1.9 + @testing-library/react ^16.3.2 + user-event ^14.6.1 |
| **Config file** | `mock-board-ui/vitest.config.ts` (`environment: jsdom`, `pool: 'threads'`, `maxWorkers: 1`, `fileParallelism: false`) |
| **Quick run command** | `cd mock-board-ui; npx vitest run src/components/EndpointDrawer.test.tsx src/components/MatchingRuleFields.test.tsx` |
| **Full suite command** | `cd mock-board-ui; npm test` |
| **Estimated runtime** | ~20–60 seconds (scoped); ~60–120s full UI suite |

**Windows notes:** PowerShell `;` separator; config already pins `pool: 'threads'` + `maxWorkers: 1` — do **not** add `isolate: false`. Prefer `cd mock-board-ui` then `npx vitest run …` over bare `npm test --` path quirks.

---

## Sampling Rate

- **After every task commit:** Run that task’s `<automated>` verify from its PLAN.md
- **After every plan wave:** Run quick run command above
- **Before `/gsd-verify-work`:** Full Vitest suite green (`npm test`); no backend Surefire/Failsafe required (UI-only layout)
- **Max feedback latency:** 60 seconds (scoped)

---

## Per-Task Verification Map

> Planner fills concrete Task IDs when PLAN.md files land. Requirement map from RESEARCH:

| Req ID | Behavior | Test Type | Automated Command | File Exists | Status |
|--------|----------|-----------|-------------------|-------------|--------|
| STUDIO-01 | Four studio tabs; branch rail persists; Matching not long-scroll-only | unit/RTL | `cd mock-board-ui; npx vitest run src/components/EndpointDrawer.test.tsx` | ✅ extend | ⬜ pending |
| STUDIO-01 | method/path visible with form values | unit/RTL | same | ❌ Wave 0 add | ⬜ pending |
| STUDIO-02 | MatchingRuleFields under 匹配; existing MatchingRuleFields suite green | unit/RTL | `cd mock-board-ui; npx vitest run src/components/MatchingRuleFields.test.tsx` + EndpointDrawer JSON_ASSERT cases | ✅ gate | ⬜ pending |
| STUDIO-03 | `try-match-panel` + 试匹配（不发真实请求） | unit/RTL | EndpointDrawer.test.tsx | ❌ Wave 0 add | ⬜ pending |
| Regression | delay/fault/script/save after tab click helpers | unit/RTL | EndpointDrawer.test.tsx | ✅ update | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers the phase — gaps are test cases + layout refactor, not tooling:

- [ ] Extend `EndpointDrawer.test.tsx` with studio tab + identity + try-match shell cases (D-10)
- [ ] Update existing delay/fault/response assertions to click studio tabs (`openStudioTab` helper) before query
- [ ] Optional: `TryMatchPanel.test.tsx` — only if shell component is non-trivial; otherwise cover via drawer
- [ ] Framework install: none (Vitest already configured)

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
| T-17-02 | XSS via placeholder | Static Ant Empty strings only — no `dangerouslySetInnerHTML` |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** pending
