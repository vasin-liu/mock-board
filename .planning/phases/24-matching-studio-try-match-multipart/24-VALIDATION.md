---
phase: 24
slug: matching-studio-try-match-multipart
status: ready
nyquist_compliant: true
wave_0_complete: false
created: 2026-08-10
updated: 2026-08-10
---

# Phase 24 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Task/plan IDs mapped from `24-0N-PLAN.md` (planner finalized 2026-08-10).

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Vitest + RTL (FE); JUnit Jupiter 6 + AssertJ (BE) |
| **Config file** | `mock-board-ui/package.json` vitest; `pom.xml` surefire/failsafe |
| **Quick run command (FE)** | `cd mock-board-ui; npm test -- MatchingRuleFields matchingHelp matchSummaries TryMatchPanel` |
| **Quick run command (BE)** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q "-Dtest=TryMatchRequestSamplePartsSerdeTest,TryMatchServiceTest,TryMatchLiveSenderTest,BodyMatcherTest" test` |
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
| 24-01-T1 | 01 | 1 | MPART-01 | — | TS MULTIPART_FIELDS + MultipartField* + Sample.parts; help invert stub | Vitest | `npm test -- matchingHelp` | ✅ extend | ⬜ pending |
| 24-01-T2 | 01 | 1 | TRY-01 | T-24-01 | Java Sample.parts additive serde | unit | `mvn -Dtest=TryMatchRequestSamplePartsSerdeTest test` | ❌ create | ⬜ pending |
| 24-02-T1 | 02 | 2 | MPART-06 | T-24-04 | MULTIPART_FIELD_OP_HELP enum sync; no FILENAME_CONTAINS | Vitest | `npm test -- matchingHelp` | ✅ extend | ⬜ pending |
| 24-02-T2 | 02 | 2 | MPART-06 | T-24-03 | Body help drops 不支持; documents caps | Vitest | `npm test -- matchingHelp` | ✅ extend | ⬜ pending |
| 24-03-T1 | 03 | 2 | MPART-06 | — | Chinese summarizeMultipartField verbs | Vitest | `npm test -- matchSummaries` | ✅ extend | ⬜ pending |
| 24-03-T2 | 03 | 2 | MPART-01 | T-24-05 | Mapper/UI rows + tier exclusivity + empty block | Vitest/RTL | `npm test -- MatchingRuleFields matchSummaries` | ✅ extend | ⬜ pending |
| 24-04-T1 | 04 | 2 | TRY-01 | T-24-DoS | Parts-aware BodySnapshot + caps soft-miss | unit | `mvn -Dtest=TryMatchServiceTest test` | ✅ extend | ⬜ pending |
| 24-04-T2 | 04 | 2 | TRY-01 | T-24-07 | Evaluate hit/miss parity vs BodySnapshot fixture | unit | `mvn -Dtest=TryMatchServiceTest test` | ✅ extend | ⬜ pending |
| 24-05-T1 | 05 | 3 | TRY-01 | T-24-Lie | Panel posts sample.parts; interim live disable | Vitest | `npm test -- TryMatchPanel` | ✅ extend | ⬜ pending |
| 24-06-T1 | 06 | 4 | TRY-01 | T-24-Lie | Real multipart live or Chinese reject; never string lie | unit | `mvn -Dtest=TryMatchLiveSenderTest test` | ✅ extend | ⬜ pending |
| 24-06-T2 | 06 | 4 | TRY-01 | T-24-Lie | FE enable live when multipart supported | Vitest | `npm test -- TryMatchPanel` | ✅ extend | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] TS `BodyMatchType` + `MultipartFieldOp` + `multipartFields` on BodyRule types → **24-01-T1**
- [x] Invert help/tests forbidding “不支持 Body 匹配” → **24-01-T1** stub / **24-02-T2** green
- [x] Java + TS `Sample.parts` additive field → **24-01-T1** / **24-01-T2**
- [x] `TryMatchService.toBodySnapshot` parts path (+ caps) → **24-04-T1** / **24-04-T2**
- [x] Live honesty path (multipart or Chinese disable) → **24-05-T1** interim / **24-06** final
- [x] Framework install: **none** (existing Vitest + JUnit)

*Existing infrastructure covers frameworks; Wave 0 gaps are covered by plans 01–06.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual density of multipart Form.List in Drawer | MPART-06 | Spacing/typography not automated | Open EndpointDrawer → Body → Multipart 字段; confirm Query/Header-like density per UI-SPEC |

*Interactive behavior (save, evaluate, live honesty) remains automated.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s for quick subset
- [x] `nyquist_compliant: true` set in frontmatter after plans map tasks

**Approval:** planner finalized 2026-08-10 — ready for `/gsd-execute-phase 24`
