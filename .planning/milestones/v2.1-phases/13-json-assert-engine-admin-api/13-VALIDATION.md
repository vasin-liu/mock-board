---
phase: 13
slug: json-assert-engine-admin-api
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-29
---

# Phase 13 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter (Spring Boot 4.1 / `spring-boot-starter-test`) |
| **Config file** | `pom.xml` (surefire `*Test.java`, failsafe `*IT.java`) + `toolchains.xml` (JDK 21) |
| **Quick run command** | `./mvnw -t toolchains.xml -q -Dtest=BodyMatcherTest,BodyRuleJsonAssertSerdeTest,BranchConfigValidatorTest,AttributionBuilderTest test` |
| **Full suite command** | `./mvnw -t toolchains.xml -q test` then `./mvnw -t toolchains.xml -q -Dit.test=BranchDispatchIT verify` (or `build.ps1`) |
| **Estimated runtime** | ~60–180 seconds (unit quick set); IT longer |

---

## Sampling Rate

- **After every task commit:** Run quick unit set for touched classes
- **After every plan wave:** Run matching/admin/logging surefire scope
- **Before `/gsd-verify-work`:** Full unit matrix green + ≥2 `BranchDispatchIT` JSON_ASSERT methods green
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 13-01-01 | 01 | 1 | ASSERT-04 | — | N/A | unit | `./mvnw -t toolchains.xml -Dtest=BodyRuleJsonAssertSerdeTest test` | ❌ W0 | ⬜ pending |
| 13-02-01 | 02 | 2 | ASSERT-01 | — | N/A | unit | `./mvnw -t toolchains.xml -Dtest=BodyMatcherTest test` | ✅ extend | ⬜ pending |
| 13-02-02 | 02 | 2 | ASSERT-03 | T-13-01 | Soft miss, no 500 / no throw | unit | `./mvnw -t toolchains.xml -Dtest=BodyMatcherTest test` | ✅ extend | ⬜ pending |
| 13-03-01 | 03 | 3 | ASSERT-02 | T-13-02 / V5 | ProblemDetail errors[] + REGEX≤512 | unit | `./mvnw -t toolchains.xml -Dtest=BranchConfigValidatorTest test` | ❌ W0 | ⬜ pending |
| 13-04-01 | 04 | 4 | D-13 | — | N/A | unit | `./mvnw -t toolchains.xml -Dtest=AttributionBuilderTest test` | ✅ extend | ⬜ pending |
| 13-04-02 | 04 | 4 | ASSERT-01 | — | N/A | IT | `./mvnw -t toolchains.xml -Dit.test=BranchDispatchIT verify` | ✅ extend ≥2 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/com/mockboard/domain/BodyRuleJsonAssertSerdeTest.java` — ASSERT-04 round-trip
- [ ] `src/test/java/com/mockboard/admin/BranchConfigValidatorTest.java` — ASSERT-02 save validation
- [ ] Extend `BodyMatcherTest` op matrix — ASSERT-01/03
- [ ] Extend `AttributionBuilderTest` for `json_assert` summary — D-13
- [ ] ≥2 methods on `BranchDispatchIT` (EXISTS+EQ, EMPTY)
- [ ] ProblemDetail mapping coverage for `ASSERT_VALIDATION` / `errors[].path`

*Existing JUnit / failsafe infrastructure covers the framework — no new runner install.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| — | — | — | All phase behaviors have automated verification. |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
