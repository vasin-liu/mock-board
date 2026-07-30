---
phase: 16
slug: compatibility-verification-closeout
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-30
---

# Phase 16 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Derived from `16-RESEARCH.md` ## Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (Surefire `*Test.java`) + Failsafe (`*IT.java`); Vitest 4.x + RTL |
| **Config file** | `pom.xml` (surefire/failsafe); `mock-board-ui/vitest.config.ts` |
| **Quick run command** | `.\build.ps1 -q "-Dtest=BodyMatcherTest" test` |
| **Full suite command** | Commands A–E below (COMPAT closeout gate) |
| **Estimated runtime** | ~3–8 min (filtered); longer if full frontend npm test |

---

## Sampling Rate

- **After every task commit:** Narrowest command for touched layer (A, C, or E)
- **After every plan wave:** Applicable subset of A–E
- **Before `/gsd-verify-work`:** A + B + C + D + E all exit 0
- **Max feedback latency:** ~120 seconds for unit; ~180–300s for single IT class

---

## Explicit verify commands (Windows)

**A — Unit op matrix (+ related):**
```powershell
.\build.ps1 -q "-Dtest=BodyMatcherTest,BodyRuleJsonAssertSerdeTest,BranchConfigValidatorTest" test
```

**B — Dispatch ITs:**
```powershell
.\build.ps1 -q "-Dskip.installnodenpm=true" "-Dskip.npm=true" "-Dsurefire.skip=true" "-Dit.test=BranchDispatchIT" verify
```

**C — IMEX round-trip IT:**
```powershell
.\build.ps1 -q "-Dskip.installnodenpm=true" "-Dskip.npm=true" "-Dsurefire.skip=true" "-Dit.test=ImportExportRoundTripIT" verify
```

**D — Filtered Vitest (COMPAT-02 UI floor):**
```powershell
cd mock-board-ui
npx vitest run --maxWorkers=1 --pool=threads `
  src/matching/matchSummaries.test.ts `
  src/matching/matchingHelp.test.ts `
  src/components/MatchingRuleFields.test.tsx `
  src/components/EndpointDrawer.test.tsx
```

**E — Typecheck:**
```powershell
cd mock-board-ui
npx tsc -p tsconfig.app.json --noEmit
```

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 16-01-01 | 01 | 1 | COMPAT-01 | T-16-01 | JSON_ASSERT+JSON_PATH round-trip; schemaVersion 1 | IT | Cmd C | ❌ W0 extend | ⬜ pending |
| 16-01-02 | 01 | 1 | COMPAT-01 | T-16-01 | Unknown bodyRule.type fail-loud ProblemDetail | API | ImportExportApiTest#rejectUnknownBodyMatchType | ❌ W0 | ⬜ pending |
| 16-02-01 | 02 | 1 | COMPAT-02 / D-09 | — | UpdateEndpointResult mock includes endpoint | typecheck | Cmd E | ⚠️ fix | ⬜ pending |
| 16-02-02 | 02 | 1 | COMPAT-02 / D-09 | — | EndpointDrawer Vitest still green after mock fix | component | vitest EndpointDrawer.test.tsx maxWorkers=1 | ✅ | ⬜ pending |
| 16-03-01 | 03 | 1 | COMPAT-01 | T-16-01 | Docs never-strip / fail-loud / schemaVersion 1 | doc review | docs/imex-compatibility.md wording gate | ❌ W0 | ⬜ pending |
| 16-03-02 | 03 | 1 | COMPAT-01 | T-16-01 | README links imex-compatibility.md | doc review | Select-String README link (fail if missing) | ❌ W0 | ⬜ pending |
| 16-04-01 | 04 | 2 | COMPAT-02 | — | Backend gate A+B+C green (op matrix, dispatch, IMEX) | unit+IT | Cmd A then B then C (fail-fast) | ✅ | ⬜ pending |
| 16-04-02 | 04 | 2 | COMPAT-02 | — | Frontend gate D+E green (Vitest + tsc) | component+typecheck | Cmd D then E | ✅ | ⬜ pending |
| 16-04-03 | 04 | 2 | COMPAT-01/02 | — | Mark REQUIREMENTS + VALIDATION after A–E green | planning | COMPAT checkboxes + nyquist_compliant | — | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] Extend `src/test/java/com/mockboard/admin/ImportExportRoundTripIT.java` — JSON_ASSERT + JSON_PATH sibling round-trip (COMPAT-01 / D-06)
- [ ] Optional: unknown `bodyRule.type` fail-loud in `ImportExportApiTest` or serde unit (D-05)
- [ ] Create `docs/imex-compatibility.md` + README link (D-04)
- [ ] Fix `mock-board-ui/src/components/EndpointDrawer.test.tsx` UpdateEndpointResult mock (D-09)
- [ ] Framework install: **none** — Maven/Vitest already present

*Existing BodyMatcherTest / BranchDispatchIT / Phase 14–15 Vitest cover COMPAT-02 behavioral bullets — re-run only.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Docs state fail-loud / no silent strip | COMPAT-01 | Documentation content | Confirm `docs/imex-compatibility.md` + README link contain D-04 wording; silent strip called a bug |

*All executable behaviors have automated verification after Wave 0 fills.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency acceptable on Windows host with build.ps1
- [ ] `nyquist_compliant: true` set in frontmatter after plans pass Dimension 8

**Approval:** pending
