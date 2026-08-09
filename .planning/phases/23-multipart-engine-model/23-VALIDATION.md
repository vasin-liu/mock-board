---
phase: 23
slug: multipart-engine-model
status: ready
nyquist_compliant: true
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
| **Quick run command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q -Dtest=BodyMatcherTest,RequestBodyReaderTest,BranchConfigValidatorTest test` |
| **Full suite command** | `$env:JAVA_HOME='E:\Home\vasin.GENSOKYO\sdk\zulu-jdk21.0.9'; mvn -q verify` |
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
| 23-01-T1 | 23-01 | 1 | MPART-05 | T-23-01 | Fail-loud enum surface (serde RED) | unit | `mvn -q -Dtest=BodyRuleMultipartSerdeTest test` | ❌ W0 | ⬜ pending |
| 23-01-T2 | 23-01 | 1 | MPART-05 | T-23-01 | Additive MULTIPART_FIELDS serde | unit | `mvn -q -Dtest=BodyRuleMultipartSerdeTest,BodyRuleJsonAssertSerdeTest test` | ❌ W0 | ⬜ pending |
| 23-02-T1 | 23-02 | 1 | MPART-04 | T-23-03 | Casual multipart enablement | unit | `mvn -q -Dtest=DualConnectorConfigMultipartTest test` | ❌ W0 | ⬜ pending |
| 23-02-T2 | 23-02 | 1 | MPART-04 | T-23-03 | yml caps + Boot multipart max | config assert | yml key grep (plan verify) | ✅ yml | ⬜ pending |
| 23-03-T1 | 23-03 | 2 | MPART-02/04 | T-23-05 | Invert null multipart + over-cap RED | unit | `mvn -q -Dtest=RequestBodyReaderTest test` | ✅ invert | ⬜ pending |
| 23-03-T2 | 23-03 | 2 | MPART-02/04 | T-23-05/06 | Capped Parts parse; never null | unit | `mvn -q -Dtest=RequestBodyReaderTest test` | ✅ | ⬜ pending |
| 23-05-T1 | 23-05 | 2 | MPART-02 | T-23-11 | Indexed save validation | unit | `mvn -q -Dtest=BranchConfigValidatorTest test` | ✅ extend | ⬜ pending |
| 23-05-T2 | 23-05 | 2 | MPART-02 | — | Attribution multipart summary | unit | `mvn -q -Dtest=AttributionBuilderTest test` | ✅ extend | ⬜ pending |
| 23-07-T1 | 23-07 | 2 | MPART-05 | T-23-15 | IMEX round-trip schemaVersion 1 | IT | `mvn -q -Dtest=ImportExportApiTest test` | ✅ extend | ⬜ pending |
| 23-07-T2 | 23-07 | 2 | MPART-05 | T-23-15 | Unknown type/op fail-loud | IT/unit | `mvn -q -Dtest=ImportExportApiTest,BodyRuleMultipartSerdeTest test` | ✅/❌ | ⬜ pending |
| 23-04-T1 | 23-04 | 3 | MPART-02/03/04 | T-23-09 | Op matrix + Chinese diagnose RED | unit | `mvn -q -Dtest=BodyMatcherTest test` | ✅ extend | ⬜ pending |
| 23-04-T2 | 23-04 | 3 | MPART-02/03/04 | T-23-08/10 | Match + diagnose + bodyCost | unit | `mvn -q -Dtest=BodyMatcherTest,NearMissDiagnosticsTest test` | ✅ | ⬜ pending |
| 23-06-T1 | 23-06 | 3 | MPART-02 | T-23-13 | Snapshot honesty RED | unit | `mvn -q -Dtest=RequestSnapshotCaptureTest test` | ✅ extend | ⬜ pending |
| 23-06-T2 | 23-06 | 3 | MPART-02 | T-23-13 | No binary snapshot payloads | unit | `mvn -q -Dtest=RequestSnapshotCaptureTest test` | ✅ | ⬜ pending |
| 23-08-T1 | 23-08 | 4 | MPART-02 | T-23-17 | Live mock.port branch hit | IT | `mvn -q -Dtest=MultipartDispatchIT test` | ❌ W0 | ⬜ pending |
| 23-08-T2 | 23-08 | 4 | MPART-04 | T-23-17/18 | Over-cap soft miss no 500 | IT | `mvn -q -Dtest=MultipartDispatchIT test` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `MultipartDispatchIT` — live mock.port multipart hit + over-cap (23-08)
- [ ] Invert/replace `RequestBodyReaderTest.returnsNullForMultipart` (23-03)
- [ ] `BodyMatcherTest` multipart op matrix + overflow diagnose (23-04)
- [ ] `BodyRuleMultipartSerdeTest` (23-01)
- [ ] Tomcat casual-multipart + Boot multipart max config (23-02)
- [ ] Cap property wiring on `RequestBodyReader` bean (23-03)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| — | — | — | All phase behaviors have automated verification. |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 120s for quick subset
- [x] `nyquist_compliant: true` set in frontmatter after plans map tasks

**Approval:** pending execution
