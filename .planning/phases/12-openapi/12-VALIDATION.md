---
phase: 12
slug: openapi
status: verified
nyquist_compliant: true
wave_0_complete: true
created: 2026-07-24
updated: 2026-07-24
---

# Phase 12 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.
> Derived from `12-RESEARCH.md` § Validation Architecture.
> Gate closed by plan **12-08** (LiveIT + Playwright + suite evidence).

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

Aligned to ROADMAP plans `12-01`..`12-08` and plan frontmatter waves `1`..`7` (Wave 0 gaps closed inside plan 12-01; gate closed in 12-08).

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 12-01-01 | 01 | 1 | OAS-01..05 | T-12-01 | Pin swagger-parser 2.1.45; fixtures for reject/warn paths | fixtures+Maven | petstore-mini JSON/YAML + swagger2 + callbacks present; `dependency:tree -Dincludes=io.swagger*` | ✅ | ✅ green |
| 12-01-02 | 01 | 1 | OAS-01..05 | T-12-02 | SSRF spike stub; Nyquist RED/skip shells | stubs | paths exist: ApiTest, LiveIT, unit gates, Vitest, Playwright | ✅ | ✅ green |
| 12-02-01 | 02 | 2 | OAS-01, OAS-05 | — | Preview/import DTO + OAS_VALIDATION codes | unit/compile | DTOs compile; ApiTest stubs reference types | ✅ | ✅ green |
| 12-02-02 | 02 | 2 | OAS-01, OAS-05 | T-12-02 | Swagger2/malformed/maxBytes; no remote `$ref` network | unit | `OpenApiDocumentGateTest` / rejectSwagger2 / maxBytes | ✅ | ✅ green |
| 12-03-01 | 03 | 2 | OAS-02 | — | Prefer example over schema; cycle/depth caps | unit | `SchemaExampleGeneratorTest#prefersExample` | ✅ | ✅ green |
| 12-03-02 | 03 | 2 | OAS-02, OAS-05 | — | Branches + bodyMode STATIC; callbacks/webhooks warnings | unit | `OpenApiOperationMapperTest` + unsupportedWarnings unit | ✅ | ✅ green |
| 12-04-01 | 04 | 3 | OAS-01, OAS-05 | — | Preview JSON/YAML; reject malformed/Swagger2; warnings[] | API | `OpenApiImportApiTest` preview* / reject* / unsupportedWarnings | ✅ | ✅ green |
| 12-04-02 | 04 | 3 | OAS-01, OAS-03, OAS-05 | — | Preview service lists selectable ops + conflicts | API | `OpenApiImportApiTest#previewPetstoreJson` green | ✅ | ✅ green |
| 12-05-01 | 05 | 4 | OAS-03, OAS-04 | — | Subset import; SKIP/OVERWRITE; batch rollback | API | `importSubset` / `conflictSkipOverwrite` / `rollbackOnFailure` | ✅ | ✅ green |
| 12-05-02 | 05 | 4 | OAS-03, OAS-04 | — | Transactional commit + RouteRegistry.rebuild | API | same ApiTests green after applier | ✅ | ✅ green |
| 12-06-01 | 06 | 5 | OAS-01, OAS-04 | — | openapi.ts Result-union client | Vitest/compile | `openapi.ts` exports preview/import | ✅ | ✅ green |
| 12-06-02 | 06 | 5 | OAS-01, OAS-04 | — | Menu/Route `/openapi` + SpaFallback | Vitest/smoke | App nav + deep-link route present | ✅ | ✅ green |
| 12-07-01 | 07 | 6 | OAS-01, OAS-03, OAS-05 | — | Unskip Vitest contract (incl. group checkbox + invalidate) | Vitest | `npm test -- --run OpenApiImportPage` | ✅ | ✅ green |
| 12-07-02 | 07 | 6 | OAS-01, OAS-03, OAS-05 | T-12-60 | Page: tag groups, 整组勾选, Rule 4 invalidate, conflict/success | Vitest | `npm test -- --run OpenApiImportPage` | ✅ | ✅ green |
| 12-08-01 | 08 | 7 | OAS-02, OAS-04 | — | Live mock hit after import | IT | `OpenApiImportLiveIT` | ✅ | ✅ green |
| 12-08-02 | 08 | 7 | OAS-01..05 | — | Playwright OAS journey + suite green | e2e | `openapi-import.spec.ts` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `src/test/resources/openapi/petstore-mini.json` — small OAS 3.0 with 2 ops + schema example
- [x] `src/test/resources/openapi/petstore-mini.yaml` — same as YAML
- [x] `src/test/resources/openapi/swagger2-petstore.json` — reject fixture
- [x] `src/test/resources/openapi/with-callbacks-webhooks.yaml` — OAS-05 warnings
- [x] `SchemaExampleGeneratorTest.java` — example preference + cycle + depth
- [x] `OpenApiImportApiTest.java` — RED stubs then implement (mirror ImportExportApiTest)
- [x] `OpenApiImportLiveIT.java` — import → hit mock plane
- [x] `OpenApiImportPage.test.tsx` — default select, tag group + 整组勾选, invalidate-on-edit, success summary, ProblemDetail Alert
- [x] `e2e/openapi-import.spec.ts` — paste → select → import → call mock
- [x] `pom.xml` dependency `swagger-parser:2.1.45` + `dependency:tree` vs springdoc
- [x] Spike: confirm remote `$ref` does not network when using `readContents` only

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Menu placement vs 配置迁移 | D-01 | Visual density / brand | Confirm sidebar「OpenAPI 导入」appears after 配置迁移 and deep-link `/openapi` loads |

*All core OAS behaviors have automated verification above. Visual UI-SPEC (Tag hues / Card chrome) remains human sign-off — not claimed automated.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 40s (quick)
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** automated gate green (12-08); visual menu placement still manual
