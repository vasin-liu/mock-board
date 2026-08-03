---
phase: 19
slug: or-assert-groups
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-03
---

# Phase 19 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + Maven Failsafe; Vitest 4.x + RTL |
| **Config file** | `pom.xml` (surefire/failsafe); `mock-board-ui/vitest.config.ts` (`maxWorkers: 1`, `pool: 'threads'`) |
| **Quick run command** | `mvn -q test -Dtest=BodyMatcherTest` / `cd mock-board-ui && npm test -- --run src/components/MatchingRuleFields.test.tsx` |
| **Full suite command** | `mvn verify` + `cd mock-board-ui && npm test` |
| **Estimated runtime** | ~60–180s full; ~10–30s targeted |

---

## Sampling Rate

- **After every task commit:** Run the targeted `-Dtest=` / Vitest file from the task map
- **After every plan wave:** Run `mvn test` + `cd mock-board-ui && npm test`
- **Before `/gsd-verify-work`:** Full suite must be green (`mvn verify` + full Vitest)
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 19-01-* | 01 | 1 | OR-01 | T-19-01 | Caps unchanged; soft miss not 500 | unit | `mvn -q test -Dtest=BodyMatcherTest` | ✅ extend | ⬜ pending |
| 19-02-* | 02 | 2 | OR-02 | T-19-02 / V5 | Reject empty/over-cap groups fail-loud | unit | `mvn -q test -Dtest=BranchConfigValidatorTest` | ✅ extend | ⬜ pending |
| 19-03-* | 03 | 3 | OR-04 | — | Attribution `\|\|` between groups only | unit | `mvn -q test -Dtest=AttributionBuilderTest` | ✅ extend | ⬜ pending |
| 19-04-* | 04 | 4 | OR-03 | — | Nested Form.List; 组内且、组间或 | unit | `cd mock-board-ui && npm test -- --run src/components/MatchingRuleFields.test.tsx` | ✅ extend | ⬜ pending |
| 19-04-help | 04 | 4 | OR-03 | — | Help copy includes 组间或 | unit | `cd mock-board-ui && npm test -- --run src/matching/matchingHelp.test.ts` | ❌ W0 | ⬜ pending |
| 19-05-* | 05 | 5 | OR-05 | T-19-03 | Round-trip assertGroups; docs fail-loud | unit+IT | `mvn -q test -Dtest=BodyRuleJsonAssertSerdeTest` + `mvn -q verify -Dit.test=ImportExportRoundTripIT` | ✅ extend | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Planner must refine Task IDs to match final PLAN.md task numbering.*

---

## Wave 0 Requirements

- [ ] `BodyMatcherTest` — OR matrix stubs: two groups, partial cross-group, short-circuit, groups-win over asserts
- [ ] `BranchConfigValidatorTest` — `assertGroups[1][0].path`, empty group, >8 groups, >32 total rows
- [ ] `AttributionBuilderTest` — grouped `||` string golden
- [ ] `BodyRuleJsonAssertSerdeTest` — multi-group JSON sample
- [ ] `ImportExportRoundTripIT` — `jsonAssertGroupsRoundTrip` method
- [ ] `MatchingRuleFields.test.tsx` — multi-group mapper + nested add/remove
- [ ] `matchingHelp.test.ts` — assert 组内且、组间或 present
- [ ] `mock-board-ui/src/api/endpoints.ts` — `assertGroups?: BodyAssert[][]` type (as needed)

*Existing JUnit/Vitest infrastructure covers frameworks — Wave 0 is test-case extensions, not framework install.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual group-card density / spacing in EndpointDrawer | OR-03 | Pure layout | Human UI-SPEC sign-off after Matching tab open with ≥2 assert groups |

*Interactive behavior (add/remove group, save policy, help text) remains automated via Vitest.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
