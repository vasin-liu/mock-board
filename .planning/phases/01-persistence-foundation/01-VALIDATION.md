---
phase: 1
slug: persistence-foundation
status: approved
nyquist_compliant: true
wave_0_complete: false
created: 2026-06-20
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit Jupiter 6 (backend) / Vitest (frontend) / Playwright (E2E) |
| **Config file** | none — Wave 0 installs (pom.xml test deps, vitest.config, playwright.config) |
| **Quick run command** | `./build.ps1 -q -Dtest=*Test test` (process-scoped JAVA_HOME → GraalVM 21) |
| **Full suite command** | `./build.ps1 -q verify` (includes Testcontainers-PG via local Podman) |
| **Estimated runtime** | ~60–180 seconds (longer when Testcontainers/Podman pulls PG image) |

---

## Sampling Rate

- **After every task commit:** Run `mvn -q -Dtest=*Test test`
- **After every plan wave:** Run `mvn -q verify`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 180 seconds

---

## Per-Task Verification Map

| Task | Plan | Wave | Requirement | Secure Behavior | Test Type | Automated Command | Status |
|------|------|------|-------------|-----------------|-----------|-------------------|--------|
| T1 toolchain | 01-01 | 1 | DATA-03 | JDK 21 + Boot 4.1 工具链就位 | cli | `mvn -version` | ⬜ pending |
| T2 scaffold | 01-01 | 1 | DATA-03 | 应用编译通过 | build | `mvn -q -DskipTests compile` | ⬜ pending |
| T3 yaml+health | 01-01 | 1 | DATA-03 | Actuator health 200;敏感端点不暴露 | integration | `mvn -q -Dtest=HealthCheckTest test` | ⬜ pending |
| T1 entity/repo/V1 | 01-02 | 2 | DATA-01, DATA-02 | 实体经 JPA 写入 H2(JSON 列) | integration | `mvn -q -Dtest=MockEndpointRepositoryH2Test test` | ⬜ pending |
| T2 /api endpoints | 01-02 | 2 | DATA-01 | `/api` 读写;ProblemDetail 错误体 | integration | `mvn -q -Dtest=MockEndpointApiTest test` | ⬜ pending |
| T3 restart | 01-02 | 2 | DATA-02 | 重启后数据仍保留 | integration | `mvn -q -Dtest=PersistenceRestartTest test` | ⬜ pending |
| T1 connector | 01-03 | 2 | DATA-03 | 第二连接器预留(不挂 catch-all) | build | `mvn -q -DskipTests compile` | ⬜ pending |
| T2 dual-port | 01-03 | 2 | DATA-03 | 双端口启动,第二端口可建立 TCP | integration | `mvn -q -Dtest=DualConnectorStartupTest test` | ⬜ pending |
| T1 ProblemDetail | 01-04 | 3 | DATA-03 | RFC 7807 错误体,不泄露堆栈 | integration | `mvn -q -Dtest=OpenApiAndProblemDetailTest test` | ⬜ pending |
| T2 OpenAPI | 01-04 | 3 | DATA-03 | OpenAPI/Swagger 暴露 | integration | `mvn -q -Dtest=OpenApiAndProblemDetailTest test` | ⬜ pending |
| T1 PG IT | 01-05 | 3 | DATA-02 | 同套迁移在真实 PG 通过 | integration (Podman/CI) | `./build.ps1 -q verify` | ⬜ pending |
| T2 CI yaml | 01-05 | 3 | DATA-02 | CI workflow 合法 | cli | `python -c "import yaml; ..."` | ⬜ pending |
| T1 npm gate | 01-06 | 2 | DATA-03 | 前端依赖合法性人工闸门 | checkpoint:human-verify | — | ⬜ pending |
| T2 frontend/jar | 01-06 | 2 | DATA-03 | 前端产物打入单 jar(static/) | build | `mvn -q -DskipTests package` | ⬜ pending |
| T3 Dockerfile | 01-06 | 2 | DATA-03 | GraalVM-JDK21 镜像可构建(CI) | build | `mvn -q -DskipTests package` | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*
*Task IDs reflect the planner's PLAN.md task numbering (plan-task). Refine if the executor renumbers during Wave 0.*

---

## Wave 0 Requirements

- [ ] `pom.xml` — JUnit Jupiter 6, MockMvc/RestAssured, Testcontainers-PostgreSQL, Flyway test deps
- [ ] `src/test/resources/` — shared test config (H2 MODE=PostgreSQL + Testcontainers-PG profiles)
- [ ] `mock-board-ui` — Vitest + Playwright config + CI hooks (framework install)

*The link "建接口 → 调用 → 断言" E2E chain is only complete in Phase 2; Phase 1 installs the harness and CI hooks.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| 团队成员浏览器访问同一后端、共享同一套配置 | DATA-03 (success criterion 4) | Requires a deployed instance + multiple clients; not unit-testable | Deploy single jar / Docker image, open admin UI from two machines, confirm same seeded Mock config visible |

*Deployment-shared-access is validated manually; persistence + migration portability are automated.*

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (tests authored inline; no MISSING refs)
- [x] No watch-mode flags
- [x] Feedback latency < 180s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-06-20 (plan-check: 0 blockers, Dimension 8 PASS)
