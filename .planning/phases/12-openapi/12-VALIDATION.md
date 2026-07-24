---
phase: 12
slug: openapi
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-24
---

# Phase 12 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Derived from `12-RESEARCH.md` § Validation Architecture.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 via `spring-boot-starter-test`; Failsafe `*IT`; Vitest 4.x + RTL; Playwright 1.61 |
| **Config file** | `pom.xml` surefire/failsafe; `mock-board-ui` vitest + Playwright config |
| **Quick run command** | `mvn -Dtest=SchemaExampleGeneratorTest,OpenApiDocumentGateTest test` && `cd mock-board-ui && npm test -- --run OpenApiImportPage` |
| **Full suite command** | `mvn verify` && `cd mock-board-ui && npm test && npm run test:e2e -- openapi-import.spec.ts` |
| **Estimated runtime** | ~120–300 seconds (full); ~20–40 seconds (quick) |

---

## Sampling Rate

- **After every task commit:** Run targeted surefire/Vitest for the touched class
- **After every plan wave:** `OpenApiImportApiTest` + `SchemaExampleGeneratorTest` + `OpenApiImportPage` Vitest
- **Before `/gsd-verify-work`:** Full suite must be green (`mvn verify` + UI unit + Playwright openapi journey)
- **Max feedback latency:** 40 seconds (quick); 300 seconds (full)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 12-W0-01 | 00 | 0 | OAS-01 | — | N/A | fixtures | petstore-mini JSON/YAML present | ❌ W0 | ⬜ pending |
| 12-W0-02 | 00 | 0 | OAS-01 | T-12-swagger2 | Reject Swagger 2.0 before parser | unit/API | `OpenApiDocumentGateTest` / rejectSwagger2 | ❌ W0 | ⬜ pending |
| 12-01-01 | 01 | 1 | OAS-01 | T-12-ssrf | No remote `$ref` network | unit | `OpenApiImportApiTest#previewPetstoreJson` | ❌ W0 | ⬜ pending |
| 12-01-02 | 01 | 1 | OAS-01 | — | Malformed → ProblemDetail | API | `OpenApiImportApiTest#rejectMalformed` | ❌ W0 | ⬜ pending |
| 12-02-01 | 02 | 1 | OAS-02 | — | Prefer example over schema | unit | `SchemaExampleGeneratorTest#prefersExample` | ❌ W0 | ⬜ pending |
| 12-02-02 | 02 | 1 | OAS-02 | — | Branches + bodyMode STATIC | unit | `OpenApiOperationMapperTest` | ❌ W0 | ⬜ pending |
| 12-03-01 | 03 | 2 | OAS-03 | — | Subset import + UI default-all | API+Vitest | `importSubset` + OpenApiImportPage | ❌ W0 | ⬜ pending |
| 12-04-01 | 04 | 2 | OAS-04 | — | Live mock hit after import | IT | `OpenApiImportLiveIT` | ❌ W0 | ⬜ pending |
| 12-04-02 | 04 | 2 | OAS-04 | — | Skip/overwrite + UUID keep | API | `conflictSkipOverwrite` | ❌ W0 | ⬜ pending |
| 12-04-03 | 04 | 2 | OAS-04 | — | Batch rollback | API | `rollbackOnFailure` | ❌ W0 | ⬜ pending |
| 12-05-01 | 05 | 2 | OAS-05 | — | Callbacks/webhooks warnings | API+Vitest | `unsupportedWarnings` | ❌ W0 | ⬜ pending |
| 12-06-01 | 06 | 3 | OAS-01..05 | T-12-size | maxBytes → PAYLOAD_TOO_LARGE | API | `payloadTooLarge` | ❌ W0 | ⬜ pending |
| 12-06-02 | 06 | 3 | OAS-01..05 | — | E2E journey | e2e | `openapi-import.spec.ts` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/resources/openapi/petstore-mini.json` — small OAS 3.0 with 2 ops + schema example
- [ ] `src/test/resources/openapi/petstore-mini.yaml` — same as YAML
- [ ] `src/test/resources/openapi/swagger2-petstore.json` — reject fixture
- [ ] `src/test/resources/openapi/with-callbacks-webhooks.yaml` — OAS-05 warnings
- [ ] `SchemaExampleGeneratorTest.java` — example preference + cycle + depth
- [ ] `OpenApiImportApiTest.java` — RED stubs then implement (mirror ImportExportApiTest)
- [ ] `OpenApiImportLiveIT.java` — import → hit mock plane
- [ ] `OpenApiImportPage.test.tsx` — default select, tag group, success summary, ProblemDetail Alert
- [ ] `e2e/openapi-import.spec.ts` — paste → select → import → call mock
- [ ] `pom.xml` dependency `swagger-parser:2.1.45` + `dependency:tree` vs springdoc
- [ ] Spike: confirm remote `$ref` does not network when using `readContents` only

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Menu placement vs 配置迁移 | D-01 | Visual density / brand | Confirm sidebar「OpenAPI 导入」appears after 配置迁移 and deep-link `/openapi` loads |

*All core OAS behaviors have automated verification planned above.*

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 40s (quick)
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
