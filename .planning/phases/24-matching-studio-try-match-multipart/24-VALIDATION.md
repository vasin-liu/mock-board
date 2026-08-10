---
phase: 24
slug: matching-studio-try-match-multipart
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-10
---

# Phase 24 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Task/plan IDs in the map below are provisional until the planner finalizes waves — update this file when PLAN.md files land.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest + RTL (FE); JUnit Jupiter 6 + AssertJ (BE) |
| **Config file** | `mock-board-ui/package.json` vitest; `pom.xml` surefire/failsafe |
| **Quick run command (FE)** | `cd mock-board-ui; npm test -- MatchingRuleFields matchingHelp matchSummaries TryMatchPanel` |
| **Quick run command (BE)** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=TryMatchServiceTest,TryMatchLiveSenderTest,BodyMatcherTest" test` |
| **Full suite command** | FE green + `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q verify` |
| **Estimated runtime** | ~60–90s quick FE; ~30–60s quick BE; ~120–300s full verify |

---

## Sampling Rate

- **After every task commit:** Targeted Vitest and/or surefire for the touched seam
- **After every plan wave:** Studio/try-match Vitest subset + `TryMatchServiceTest` (+ live sender if that wave)
- **Before `/gsd-verify-work`:** Full FE + `mvn verify` green; ROADMAP success criteria 1–3 true
- **Max feedback latency:** 120 seconds for quick subset

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 24-*-TS | TBD | 1 | MPART-01 | — | TS types include MULTIPART_FIELDS + multipartFields | typecheck/vitest | MatchingRuleFields / types | ❌ W0 | ⬜ pending |
| 24-*-MAP | TBD | 1 | MPART-01 | — | Mapper round-trip MULTIPART_FIELDS | Vitest | MatchingRuleFields.test | ✅ extend | ⬜ pending |
| 24-*-UI | TBD | 2 | MPART-01 | — | Add/edit/remove multipart rows; PRESENT hides value | Vitest/RTL | MatchingRuleFields.test | ✅ extend | ⬜ pending |
| 24-*-HELP | TBD | 2 | MPART-06 | — | Op help covers enum; body help drops 不支持 | Vitest | matchingHelp.test | ✅ extend | ⬜ pending |
| 24-*-SUM | TBD | 2 | MPART-06 | — | Chinese per-row summary | Vitest | matchSummaries.test | ✅ extend | ⬜ pending |
| 24-*-PARTS | TBD | 1 | TRY-01 | T-24-DoS | Sample.parts DTO + caps | unit | TryMatchServiceTest | ❌ W0 types | ⬜ pending |
| 24-*-SNAP | TBD | 2 | TRY-01 | T-24-DoS | Parts-aware BodySnapshot; BodyMatcher parity | unit | TryMatchServiceTest | ✅ extend | ⬜ pending |
| 24-*-PANEL | TBD | 3 | TRY-01 | — | Panel posts sample.parts | Vitest | TryMatchPanel.test | ✅ extend | ⬜ pending |
| 24-*-LIVE | TBD | 4 | TRY-01 / D-10 | T-24-Lie | Real multipart or honest disable | unit | TryMatchLiveSenderTest | ✅ extend | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner MUST replace provisional Task IDs with concrete plan-task IDs and set `nyquist_compliant: true`.*

---

## Wave 0 Requirements

- [ ] TS `BodyMatchType` + `MultipartFieldOp` + `multipartFields` on BodyRule types
- [ ] Invert help/tests that currently only assert `/multipart/` presence without forbidding “不支持”
- [ ] Java + TS `Sample.parts` additive field
- [ ] `TryMatchService.toBodySnapshot` parts path (+ caps)
- [ ] Live honesty path (multipart or Chinese disable)
- [ ] Framework install: **none** (existing Vitest + JUnit)

*Existing infrastructure covers frameworks; Wave 0 is type/DTO/test stubs and inverted assertions.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual density of multipart Form.List in Drawer | MPART-06 | Spacing/typography not automated | Open EndpointDrawer → Body → Multipart 字段; confirm Query/Header-like density per UI-SPEC |

*Interactive behavior (save, evaluate, live honesty) remains automated.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 120s for quick subset
- [ ] `nyquist_compliant: true` set in frontmatter after plans map tasks

**Approval:** pending planner finalization
