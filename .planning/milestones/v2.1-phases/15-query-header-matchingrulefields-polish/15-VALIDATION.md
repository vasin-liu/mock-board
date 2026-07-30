---
phase: 15
slug: query-header-matchingrulefields-polish
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-07-30
updated: 2026-07-30
---

# Phase 15 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Source: `15-RESEARCH.md` ## Validation Architecture + plans `15-01`…`15-04`.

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

- **After every task commit:** Run that task’s `<automated>` verify from its PLAN.md
- **After every plan wave:** Run `cd mock-board-ui; npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx`
- **Before `/gsd-verify-work`:** Full Vitest suite green (`npm test`); no backend Surefire/Failsafe required (UI-only)
- **Max feedback latency:** 60 seconds (scoped)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 15-01-01 | 01 | 1 | QH-03 | T-15-01 | Pure summary strings only (no HTML) | typecheck | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ✅ extend | ⬜ pending |
| 15-01-02 | 01 | 1 | QH-03 | T-15-01 | Locked Chinese exemplars / truncate | unit | `cd mock-board-ui; npx vitest run src/matching/matchSummaries.test.ts` | ✅ extend | ⬜ pending |
| 15-02-01 | 02 | 2 | QH-01 | T-15-02 | Compact + hide/clear + required in source | typecheck | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ✅ edit | ⬜ pending |
| 15-02-02 | 02 | 2 | QH-01 | T-15-02 | PRESENT hide+clear; placeholders | component | `cd mock-board-ui; npx vitest run src/components/MatchingRuleFields.test.tsx -t "QH-01"` | ✅ extend | ⬜ pending |
| 15-03-01 | 03 | 3 | QH-02, QH-03 | T-15-01 | Quick-add + text-node summaries | typecheck | `cd mock-board-ui; npx tsc -p tsconfig.app.json --noEmit` | ✅ edit | ⬜ pending |
| 15-03-02 | 03 | 3 | QH-02, QH-03 | T-15-01 | Quick-add + `query.id 精确 = "42"` RTL | component | `cd mock-board-ui; npx vitest run src/components/MatchingRuleFields.test.tsx -t "QH-02\|QH-03"` | ✅ extend | ⬜ pending |
| 15-04-01 | 04 | 4 | QH-01..03 | T-15-02 | build*Rules omit value for PRESENT/ABSENT | unit | `cd mock-board-ui; npx vitest run src/components/MatchingRuleFields.test.tsx -t "D-10"` | ✅ extend | ⬜ pending |
| 15-04-02 | 04 | 4 | QH-01..03 | T-15-01 | Full QH + Body/help regression | component | `cd mock-board-ui; npx vitest run src/matching/matchSummaries.test.ts src/components/MatchingRuleFields.test.tsx` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 / Wave 1 Requirements

Existing infrastructure covers the phase — gaps are test cases + implementation, not tooling:

- [ ] Extend `mock-board-ui/src/matching/matchSummaries.ts` with `summarizeQueryRule` / `summarizeHeaderRule` (plan 15-01)
- [ ] Extend `mock-board-ui/src/matching/matchSummaries.test.ts` with QH-03 locked examples (plan 15-01)
- [ ] Add QH-01 describe in `MatchingRuleFields.test.tsx` for hide-clear / compact (plan 15-02)
- [ ] Add QH-02 / QH-03 describes for quick-add / summary (plan 15-03)
- [ ] Add D-10 build*Rules smoke + full-file gate (plan 15-04)
- [ ] No new test framework or Playwright wiring

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Compact row visual density (gap, no label offset) | QH-01 | Pure visual/layout — human UI-SPEC sign-off | Open Query/Header tabs; confirm single-line rows with placeholders; delete icon aligned without former label-offset top margin |
| Quick-add button placement vs「添加条件」 | QH-02 | Layout preference | Confirm three shortcuts above dashed add; readable when disabled |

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

- [x] All tasks have `<automated>` verify (plans 15-01…15-04)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 1 covers summary helpers before UI (no MISSING test refs)
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter after plans land

**Approval:** pending
