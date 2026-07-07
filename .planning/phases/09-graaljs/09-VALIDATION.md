---
phase: 9
slug: graaljs
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-07-07
---

# Phase 9 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 + Spring Boot 4.1.0 Test + Testcontainers PG; Vitest + RTL; Playwright |
| **Config file** | `pom.xml` surefire/failsafe split; `mock-board-ui/vitest.config.ts`; `mock-board-ui/playwright.config.ts` |
| **Quick run command** | `./build.ps1 -q test` + `cd mock-board-ui && npm test -- <pattern>` |
| **Full suite command** | `./build.ps1 verify` + `cd mock-board-ui && npm test && npm run test:e2e` |
| **Estimated runtime** | ~180 seconds (sandbox IT + E2E) |

---

## Sampling Rate

- **After every task commit:** Focused `-Dtest=Script*` / `npm test -- EndpointDrawer` / `npm test -- CallLogsPage`
- **After every plan wave:** `./build.ps1 verify` + `npm test`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 09-01-01 | 01 | 1 | DYN-04 | T-09-01 | Graal Context denies host lookup | unit | `./build.ps1 -q -Dtest=GraalJsContextFactoryTest test` | ❌ W0 | ⬜ pending |
| 09-01-02 | 01 | 1 | DYN-04 | T-09-01 | Static scan blocks Java.type at save | unit | `./build.ps1 -q -Dtest=ScriptStaticScannerTest test` | ❌ W0 | ⬜ pending |
| 09-02-01 | 02 | 1 | DYN-05 | — | request API shape + freeze | unit | `./build.ps1 -q -Dtest=ScriptRequestContextTest test` | ❌ W0 | ⬜ pending |
| 09-02-02 | 02 | 1 | DYN-03 | — | return contract status/headers/body | unit | `./build.ps1 -q -Dtest=ScriptRenderServiceTest test` | ❌ W0 | ⬜ pending |
| 09-03-01 | 03 | 1 | DYN-04 | T-09-02 | Java.type rejected at runtime | sandbox IT | `./build.ps1 -q -Dit.test=ScriptSandboxIT verify` | ❌ W0 | ⬜ pending |
| 09-03-02 | 03 | 1 | DYN-04 | T-09-02 | infinite loop timeout | sandbox IT | `./build.ps1 -q -Dit.test=ScriptSandboxIT verify` | ❌ W0 | ⬜ pending |
| 09-04-01 | 04 | 2 | DYN-03 | — | script dispatch sets status/headers/body | integration | `./build.ps1 -q -Dit.test=ScriptDispatchIT verify` | ❌ W0 | ⬜ pending |
| 09-04-02 | 04 | 2 | DYN-04 | T-09-01 | dangerous script rejected on save | api IT | `./build.ps1 -q -Dit.test=MockEndpointApiTest verify` | ✅ | ⬜ pending |
| 09-05-01 | 05 | 2 | DYN-06 | — | failureKind + message persisted | integration | `./build.ps1 -q -Dit.test=RequestLogIT verify` | ✅ | ⬜ pending |
| 09-06-01 | 06 | 3 | DYN-07 | — | 3-way Segmented + Monaco javascript | component | `npm test -- EndpointDrawer` | ✅ | ⬜ pending |
| 09-06-02 | 06 | 3 | DYN-07 | — | script Tag orange in sidebar | component | `npm test -- EndpointDrawer` | ✅ | ⬜ pending |
| 09-07-01 | 07 | 3 | DYN-06/07 | — | call log shows script failure | component + e2e | `npm test -- CallLogsPage` + `npm run test:e2e -- scripts` | ❌ W0 | ⬜ pending |
| 09-07-02 | 07 | 3 | DYN-03–07 | — | full phase gate | gate | `./build.ps1 verify && npm test && npm run test:e2e` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `pom.xml` GraalJS dependencies (`polyglot` + `js` 25.0.x)
- [ ] `engine/script/*` package (`GraalJsContextFactory`, `ScriptRenderService`, `ScriptStaticScanner`)
- [ ] `MockConfig.BodyMode.SCRIPT`
- [ ] `MockDispatchFilter` script branch + header/status merge
- [ ] `BranchConfigValidator` script validation
- [ ] `RouteRegistry` script cache invalidation
- [ ] Flyway V4 + entity/DTO/UI log fields (`dynamic_render_failed`, `render_failure_kind`)
- [ ] `ResponseBodyEditor` / EndpointDrawer 3-mode UI + `ScriptApiCheatSheet.tsx`
- [ ] `ScriptSandboxIT`, `ScriptDispatchIT`, `e2e/scripts.spec.ts`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Monaco JS IntelliSense quality | DYN-07 | Editor UX not assertable in RTL | Open script mode; confirm syntax highlight + basic completion |
| GraalVM JDK perf note | — | Optional deployment target | Document in README if scripts slow on stock JDK |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 180s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
