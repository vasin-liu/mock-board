---
phase: 14
slug: body-assert-ui-in-editor-help
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-29
---

# Phase 14 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest ^4.1.9 + @testing-library/react ^16.3.2 |
| **Config file** | `mock-board-ui/vitest.config.ts` |
| **Quick run command** | `cd mock-board-ui && npx vitest run src/matching/matchSummaries.test.ts src/matching/matchingHelp.test.ts -x` |
| **Full suite command** | `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~30–60 seconds |

---

## Sampling Rate

- **After every task commit:** Run `npx vitest run <affected-test-files> -x`
- **After every plan wave:** Run `cd mock-board-ui && npm test`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 14-01-01 | 01 | 0 | BODY-02 | T-14-01 | Summaries as text nodes (no HTML) | unit | `npx vitest run src/matching/matchSummaries.test.ts` | ❌ W0 | ⬜ pending |
| 14-01-02 | 01 | 0 | HELP-02 | T-14-01 | Static help copy; no dangerouslySetInnerHTML | unit | `npx vitest run src/matching/matchingHelp.test.ts` | ❌ W0 | ⬜ pending |
| 14-02-01 | 02 | 1 | BODY-01 | T-14-02 | Client field rules; no eval | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "body assert"` | ❌ W0 | ⬜ pending |
| 14-02-02 | 02 | 1 | BODY-03 | — | Convert only on explicit click | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "JSON_PATH convert"` | ❌ W0 | ⬜ pending |
| 14-03-01 | 03 | 2 | HELP-01 | — | Collapse default closed | component | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "匹配规则说明"` | ❌ W0 | ⬜ pending |
| 14-03-02 | 03 | 2 | HELP-02 | T-14-01 | Tooltip / short-label smoke | unit/component | `npx vitest run src/matching/matchingHelp.test.ts && npx vitest run src/components/MatchingRuleFields.test.tsx -t "操作符|tooltip"` | ❌ W0 | ⬜ pending |
| 14-04-01 | 04 | 3 | BODY-01 | — | Round-trip asserts in save payload | component | `npx vitest run src/components/EndpointDrawer.test.tsx -t "JSON_ASSERT"` | ❌ W0 | ⬜ pending |
| 14-04-02 | 04 | 3 | D-13 | — | buildBodyRule/bodyRuleToForm JSON_ASSERT | unit | `npx vitest run src/components/MatchingRuleFields.test.tsx -t "mapper"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

> Aligns with plan **14-01** artifacts only. Component suites land in later waves (14-02/03 create `MatchingRuleFields.test.tsx`; 14-04 extends `EndpointDrawer.test.tsx`).

- [ ] `mock-board-ui/src/api/endpoints.ts` — `JsonAssertOp`, `BodyAssert`, `JSON_ASSERT`, `BodyRule.asserts` (D-13)
- [ ] `mock-board-ui/src/matching/matchSummaries.ts` + `matchSummaries.test.ts` — BODY-02 locked Chinese summaries
- [ ] `mock-board-ui/src/matching/matchingHelp.ts` + `matchingHelp.test.ts` — HELP-02 op/type help aligned with BodyMatcherTest

*Existing Vitest + RTL infrastructure covers runners; Wave 0 fills matching pure modules + types.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual spacing of assert rows in EndpointDrawer | BODY-01 | Pure layout/style | Open drawer → Body tab → Path asserts → confirm row layout vs UI-SPEC |
| Tooltip readability on dense Select | HELP-02 | Hover timing / overflow | Hover each op option; confirm definition + ± examples readable |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
