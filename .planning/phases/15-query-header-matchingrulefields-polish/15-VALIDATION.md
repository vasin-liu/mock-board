---
phase: 15
slug: query-header-matchingrulefields-polish
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-30
---

# Phase 15 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Source: `15-RESEARCH.md` ## Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest ^4.1.9 + @testing-library/react ^16.3.2 + user-event ^14.6.1 |
| **Config file** | `mock-board-ui/vitest.config.ts` (`environment: jsdom`, `pool: 'threads'`, `maxWorkers: 1`, `fileParallelism: false`) |
| **Quick run command** | `cd mock-board-ui; npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx -x` |
| **Full suite command** | `cd mock-board-ui; npm test` |
| **Estimated runtime** | ~15–45 seconds (scoped); ~60–120s full UI suite |

**Windows notes:** PowerShell `;` separator; config already pins `pool: 'threads'` + `maxWorkers: 1` — do **not** add `isolate: false`.

---

## Sampling Rate

- **After every task commit:** Run quick run command above
- **After every plan wave:** Run `cd mock-board-ui; npm test`
- **Before `/gsd-verify-work`:** Full Vitest suite green; no backend Surefire/Failsafe required (UI-only)
- **Max feedback latency:** 60 seconds (scoped)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 15-01-01 | 01 | 1 | QH-03 | T-15-01 | Summaries render as React text (no HTML) | unit | `npx vitest run src/matching/matchSummaries.test.ts` | ✅ extend | ⬜ pending |
| 15-02-01 | 02 | 2 | QH-01 | T-15-02 | PRESENT/ABSENT hide+clear value | component | `npx vitest run src/components/MatchingRuleFields.test.tsx` | ✅ extend | ⬜ pending |
| 15-02-02 | 02 | 2 | QH-02 | — | Quick-add exact/present/regex | component | same | ✅ extend | ⬜ pending |
| 15-02-03 | 02 | 2 | QH-03 | T-15-01 | Under-row Chinese summary visible | component | same | ✅ extend | ⬜ pending |
| 15-03-01 | 03 | 3 | QH-01..03 | T-15-02 | Regression: build*Rules omit value; Body/help green | component | `cd mock-board-ui; npm test` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Plan IDs above are provisional — planner may remap waves; keep requirement ↔ command mapping.*

---

## Wave 0 Requirements

Existing infrastructure covers the phase — gaps are test cases + implementation, not tooling:

- [ ] Extend `mock-board-ui/src/matching/matchSummaries.ts` with `summarizeQueryRule` / `summarizeHeaderRule`
- [ ] Extend `mock-board-ui/src/matching/matchSummaries.test.ts` with QH-03 locked examples (RED until implemented)
- [ ] Add QH describe blocks in `MatchingRuleFields.test.tsx` for quick-add / hide-clear / summary (RED until UI)
- [ ] No new test framework or Playwright wiring

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Compact row visual density (gap, no label offset) | QH-01 | Pure visual/layout — human UI-SPEC sign-off | Open Query/Header tabs; confirm single-line rows with placeholders, no `marginTop: 30` delete offset |
| Quick-add button placement vs「添加条件」 | QH-02 | Layout preference | Confirm three shortcuts + dashed add affordance readable when disabled |

*Interactive behaviors (quick-add insert, value hide/clear, summary text) are automated — not manual-only.*

---

## Suggested Locked Assertions (from RESEARCH)

1. `summarizeQueryRule({ name: 'id', type: 'EXACT', value: '42' }) === 'query.id 精确 = "42"'`
2. `summarizeHeaderRule({ name: 'Authorization', type: 'PRESENT' }) === 'header.Authorization 存在'`
3. `summarizeQueryRule({ name: 'q', type: 'REGEX', value: '^A' }) === 'query.q 正则 ^A'`
4. Blank name → `（请填写名称）`
5. RTL: quick-exact / quick-present; PRESENT hides value; EXACT→PRESENT clears; `findByText('query.id 精确 = "42"')`

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** pending
