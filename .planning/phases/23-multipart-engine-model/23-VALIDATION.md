---
phase: 23
slug: multipart-engine-model
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-08-09
---

# Phase 23 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + AssertJ + Spring Boot Test (`spring-boot-starter-test`) |
| **Config file** | `pom.xml` surefire/failsafe (existing) |
| **Quick run command** | `mvn -q -Dtest=BodyMatcherTest,RequestBodyReaderTest,BranchConfigValidatorTest test` |
| **Full suite command** | `mvn -q verify` |
| **Estimated runtime** | ~120–300 seconds (full verify) |

---

## Sampling Rate

- **After every task commit:** Run targeted surefire classes for the touched seam
- **After every plan wave:** Run `mvn -q test` (unit) + relevant `*IT`
- **Before `/gsd-verify-work`:** Full suite must be green (`mvn -q verify`)
- **Max feedback latency:** 120 seconds for quick unit subset

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| TBD | TBD | 0–N | MPART-02 | T-23-DoS / — | Cap parse; no unbounded buffer | IT | `mvn -q -Dtest=MultipartDispatchIT test` (or failsafe) | ❌ W0 | ⬜ pending |
| TBD | TBD | 0–N | MPART-02 | — | Parts snapshot non-null | unit | `mvn -q -Dtest=RequestBodyReaderTest test` | ✅ invert | ⬜ pending |
| TBD | TBD | 0–N | MPART-03 | — | Chinese FailedAssertDetail | unit | `mvn -q -Dtest=BodyMatcherTest test` | ✅ extend | ⬜ pending |
| TBD | TBD | 0–N | MPART-04 | T-23-DoS | Over-cap soft miss | unit | `BodyMatcherTest` / `RequestBodyReaderTest` | ❌ W0 | ⬜ pending |
| TBD | TBD | 0–N | MPART-05 | — | IMEX round-trip | IT | `ImportExportApiTest` | ✅ extend | ⬜ pending |
| TBD | TBD | 0–N | MPART-05 | — | Unknown type fail-loud | IT | `ImportExportApiTest#rejectUnknownBodyMatchType` | ✅ exists | ⬜ pending |

*Planner must replace TBD task IDs when PLAN.md files are written. Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `MultipartDispatchIT` (or extend `BranchDispatchIT`) — live mock.port multipart hit (MPART-02)
- [ ] Invert/replace `RequestBodyReaderTest.returnsNullForMultipart`
- [ ] `BodyMatcherTest` multipart op matrix (PRESENT/EQUALS/CONTAINS/FILENAME_EQUALS + AND + overflow diagnose)
- [ ] `BodyRuleMultipartSerdeTest` (mirror `BodyRuleJsonAssertSerdeTest`)
- [ ] Tomcat casual-multipart + Boot multipart max config proof on mock plane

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
- [ ] Feedback latency < 120s for quick subset
- [ ] `nyquist_compliant: true` set in frontmatter after plans map tasks

**Approval:** pending
