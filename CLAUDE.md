<!-- GSD:project-start source:PROJECT.md -->

## Project

**mock-board(第三方接口模拟与响应服务)**

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 UI 配置接口:根据请求的参数 / Header / Body 进行条件匹配,返回不同的复杂响应(支持模板与脚本两种方式生成动态数据),并可注入延迟、超时、错误码等故障。配置持久化到数据库供团队共享,保存后即时生效,无需重启。它用于前后端并行联调、模拟难调用/收费的第三方接口、构造测试用例,以及稳定可控的演示。

**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误,保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠,其它一切都围绕它展开。

### Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x —— 用户指定;Boot 4.x 基线 JDK 17+,JDK 21 为 LTS,匹配良好(确切小版本在研究阶段以官方源核对)
- **Tech stack**: 自研 Mock 引擎,借鉴 WireMock/Mockoon —— 保持对 UI/DB/脚本/多协议演进的掌控权
- **Storage**: v1 用 H2,需做存储抽象 —— 便于后续切换 PostgreSQL,避免锁死
- **Deployment**: 服务器部署 + DB 共享配置 —— 满足团队多人协作
- **Scope**: v1 仅 REST/HTTP —— 控制范围,先把核心链路做透

<!-- GSD:project-end -->

<!-- GSD:stack-start source:research/STACK.md -->

## Technology Stack

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| JDK (Temurin/OpenJDK 21 LTS) | 21.0.x | Runtime/language baseline | User-mandated; LTS; enables virtual threads (Loom) that let a simple blocking mock engine scale to high concurrency without reactive complexity. (HIGH) |
| Spring Boot | 4.1.0 | Application framework, DI, auto-config, embedded server | Current GA (2026-06-10), Java 17+ baseline, runs great on JDK 21. Modular auto-config + curated dependency BOM removes version guesswork. (HIGH) |
| Spring Web MVC (`spring-boot-starter-web`) | (BOM-managed, Spring 7.0) | The HTTP layer that serves both the admin API and the dynamic mock endpoints | Use **MVC (servlet), NOT WebFlux**. Mock matching/templating/scripting are inherently blocking and synchronous; MVC + virtual threads (`spring.threads.virtual.enabled=true`) gives massive concurrency with a simple imperative programming model. WebFlux would force reactive plumbing through the script/template engines for no benefit in v1. (HIGH) |
| Spring Data JPA (`spring-boot-starter-data-jpa`) | (BOM-managed; Hibernate ORM 7.1, JPA 3.2) | Persistence of mock configs/branches/logs; the storage-abstraction layer | Repository abstraction is exactly the indirection the project wants for "H2 now, PostgreSQL later." Vendor-neutral via JPA + Flyway. (HIGH) |
| Bean Validation (`spring-boot-starter-validation`) | (BOM-managed; Hibernate Validator 9 / Jakarta Validation 3.1) | Validate mock-config payloads from the UI | Standard Jakarta Validation; declarative request DTO validation. (HIGH) |
| Jackson | 3.x (BOM-managed, default in Boot 4) | JSON (de)serialization for the API and for parsing/building mock response bodies | Boot 4 ships Jackson 3 as the default (`tools.jackson.*` namespace). Do not fight it — build on Jackson 3. (HIGH) |
| Flyway (`spring-boot-starter` integration) | 11.x (BOM-managed — do not pin) | Versioned DB schema migrations | Makes the H2→PostgreSQL swap reproducible and team-shareable. Let the Boot BOM pick the version; Flyway 11 supports both H2 2.x and PostgreSQL. (HIGH on use; MEDIUM on exact patch) |
| H2 Database | 2.3.x (BOM-managed) | v1 embedded storage (file mode, zero-install) | User-mandated for v1. **Run it in PostgreSQL compatibility mode** (see Version Compatibility) so SQL written now ports cleanly to PostgreSQL later. (HIGH) |
| GraalJS (`org.graalvm.polyglot:polyglot` + `:js`) | 25.0.x | Embedded **JavaScript** scripting engine for script-based dynamic responses | The modern Nashorn replacement (Nashorn removed in JDK 15). **Secure-by-default sandbox** (no Java/FS/network access unless explicitly granted) is critical when executing team-authored scripts on a shared server. JS matches the Mockoon inspiration and is familiar to frontend/QA users. Use the `org.graalvm.polyglot.Context` API directly (finer-grained sandboxing) rather than JSR-223 ScriptEngine. (HIGH) |
| Handlebars.java (`com.github.jknack:handlebars`) | 4.5.1 | Template-based dynamic responses (`{{request.x}}`, helpers, Faker) | **Most faithful to the project's stated Mockoon inspiration** — Mockoon's templating *is* Handlebars with helpers. You can replicate Mockoon's helper set (`{{queryParam}}`, `{{body 'json.path'}}`, `{{faker ...}}`) almost 1:1 via custom helpers. 4.5.1 (2026-05) adds Java 21 support + a security fix. Logic-light = safer than a full scripting engine for the common case. (HIGH) |
| React + TypeScript | React 19.0.x / TypeScript 6.0 | Admin SPA (configure endpoints, branches, faults, view logs) | **Recommended over Vue.** Rationale: the UI is a code-editor-heavy admin dashboard (editing JS scripts, JSON bodies, complex conditional forms). React has the deepest ecosystem for exactly this — Monaco editor bindings, Ant Design's data-dense admin components, TanStack Query, React Hook Form. Vue is a fine alternative (see Alternatives) but React minimizes integration risk for the editor/dashboard use case. (MEDIUM-HIGH — this is a defensible judgement call, not a correctness fact) |
| Vite | 8.0.x | Frontend build/dev server | The de-facto standard (98% satisfaction, State of JS); instant HMR. Requires Node **20.19+ / 22.12+**. (HIGH) |
| Maven | 3.9.x+ | Backend build tool | **Recommended over Gradle.** Spring Boot's curated BOM + the ubiquity/zero-learning-curve of Maven make it the lowest-friction choice for a team Spring app. Gradle's incremental-build speed only pays off at larger multi-module scale. (MEDIUM-HIGH — judgement call) |

### Supporting Libraries

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Jayway JsonPath (`com.jayway.jsonpath:json-path`) | 3.0.0 | Match/extract from JSON request bodies (`$.user.id`) and pull values into templates | Core to body-condition matching and to `{{body '...'}}`-style template helpers. 3.0.0 (2026-02) is Java 17 baseline with a **Jackson 3 provider** — aligns with Boot 4. (HIGH) |
| Datafaker (`net.datafaker:datafaker`) | 2.5.4 | Fake/random data generation in responses | The maintained successor to JavaFaker (which is abandoned). Java 17+ baseline. Wire it into Handlebars helpers and expose to GraalJS scripts. (HIGH) |
| Testcontainers (`org.testcontainers:postgresql`, `:junit-jupiter`) | (BOM-managed) | Integration tests against real PostgreSQL | Use to validate the storage abstraction against PostgreSQL *now*, so the later swap is de-risked. (HIGH) |
| Spring Boot Actuator (`spring-boot-starter-actuator`) | (BOM-managed) | Health/metrics for the deployed server | Useful for a team-shared deployment; lightweight. (MEDIUM) |
| Ant Design (`antd`) | 6.4.x | React UI component library | Data-dense admin UIs: tables, complex forms, drawers, tabs — exactly what a mock-config console needs. v6 requires React 18+ (we use 19). (HIGH) |
| TanStack Query (`@tanstack/react-query`) | v5.x | Server-state/data fetching + caching for the admin API | Standard for declarative fetching, cache invalidation on save ("config takes effect immediately" UX). Note: there is **no v6 for React** — v5 is current. (HIGH) |
| axios (`axios`) | 1.x | HTTP client under TanStack Query | Interceptors, error normalization. Native `fetch` is an acceptable substitute. (MEDIUM) |
| React Hook Form (`react-hook-form`) + Zod (`zod`) | RHF 7.x / Zod 3.x | Complex dynamic forms (matching rules, multiple response branches, fault config) with schema validation | The matching/branch editor is deeply nested/array-based — RHF handles this performantly; Zod gives shared TS types + validation. (HIGH) |
| Monaco Editor (`@monaco-editor/react`) | 4.x | In-browser code editor for JS scripts and JSON response bodies | VS Code-grade editing: syntax highlight, JSON schema validation, JS IntelliSense. The decisive reason to favor React for this UI. (HIGH) |
| React Router (`react-router-dom`) | v7.x | SPA routing | Standard client-side routing for the dashboard. (HIGH) |

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| Spring Boot DevTools | Hot reload during backend dev | Note: this is dev-time convenience; the product's own "no-restart live reload" of mock configs is an app feature (DB-driven registry refresh), not DevTools. |
| JUnit Jupiter 6 + `spring-boot-starter-test` | Backend unit/integration tests | **JUnit 4 is removed in Boot 4 / Spring 7 — JUnit Jupiter 6 only.** Bundle includes AssertJ + Mockito. Use `MockMvc`/`WebTestClient` (or Rest Assured) for the mock-endpoint HTTP contract tests. (HIGH) |
| Vitest + React Testing Library | Frontend unit/component tests | Vite-native test runner; fast. (HIGH) |
| Playwright | Frontend E2E ("create endpoint → call it → assert response") | Validates the core "config-is-live" loop end-to-end. (MEDIUM) |
| ESLint + Prettier | Frontend lint/format | Standard. (HIGH) |
| Node.js | Frontend toolchain runtime | **20.19+ or 22.12+** required by Vite 8. (HIGH) |

## Installation

# ---- Backend (Maven; versions resolved by the Spring Boot 4.1.0 BOM unless noted) ----

# Generate skeleton via start.spring.io: spring-boot-starter-web, -data-jpa, -validation,

#   -actuator, flyway-core, flyway-database-postgresql, H2, postgresql driver.

# Add (explicit versions — these are NOT in the Spring BOM):

#   org.graalvm.polyglot:polyglot:25.0.2

#   org.graalvm.polyglot:js:25.0.2 (pom)

#   com.github.jknack:handlebars:4.5.1

#   com.jayway.jsonpath:json-path:3.0.0

#   net.datafaker:datafaker:2.5.4

# Test scope: org.testcontainers:postgresql, org.testcontainers:junit-jupiter

# ---- Frontend ----

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| GraalJS (JavaScript) | Apache Groovy (JSR-223) | Choose Groovy if your team prefers Java-like syntax and wants tight, trivial JVM/Spring-bean interop in scripts. Trade-off: Groovy sandboxing is weaker/harder (deprecated SecurityManager, `SecureASTCustomizer`), whereas GraalJS is sandboxed by default — important for shared, multi-user mock servers. |
| Handlebars.java | Pebble (`io.pebbletemplates:pebble` 4.1.1) | Choose Pebble if you want richer template logic, template inheritance, built-in auto-escaping/i18n, a first-class Spring Boot starter, BSD-3 license, and very active maintenance. Pick Handlebars.java when faithful Mockoon-parity (same helper model/migration of Mockoon templates) matters most. |
| React | Vue 3 (+ Vite, Naive UI/Element Plus, Pinia, vue-query) | Choose Vue if the team is already Vue-fluent. Vue has Monaco bindings and strong admin UI libs too; React is recommended only to maximize ecosystem depth around the code-editor/dashboard surface. |
| Spring MVC + virtual threads | Spring WebFlux | Choose WebFlux only if v2 needs streaming responses, server-sent events at huge fan-out, or backpressure. For v1's request/response mocking it adds reactive complexity to templating/scripting for no gain. |
| Maven | Gradle 9 (min 8.14) | Choose Gradle for faster incremental builds and richer build logic in large multi-module setups. Boot 4 supports Gradle 9 fully. |
| H2 (file) → PostgreSQL via Flyway | jOOQ / MyBatis | Choose jOOQ/MyBatis if you outgrow JPA and need hand-tuned SQL. Note jOOQ 3.20 (auto-configured by Boot 4.1) requires Java 21 — fine here, but unnecessary for v1. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| Nashorn JS engine | Removed from the JDK in Java 15 — does not exist on JDK 21 | GraalJS (`org.graalvm.polyglot:js`) |
| JavaFaker (`com.github.javafaker`) | Abandoned (no release in years), has known security/bugs | Datafaker `net.datafaker:datafaker` |
| Spring Boot 3.x for a *new* project | 3.5 is the last 3.x; OSS support ends ~June 2026. Starting greenfield on it means an immediate forced migration | Spring Boot 4.1.0 |
| Jackson 2.x APIs / `com.fasterxml.jackson` assumptions | Boot 4 defaults to Jackson 3 (`tools.jackson.*`); mixing 2.x silently fights the framework | Jackson 3 (BOM default); JsonPath 3.0.0's Jackson 3 provider |
| JUnit 4 / `junit:junit` | Removed in Spring Boot 4 / Spring Framework 7 | JUnit Jupiter 6 (via `spring-boot-starter-test`) |
| Undertow embedded server | Dropped in Boot 4 (not yet Servlet 6.1 / Jakarta EE 11 compatible) | Embedded Tomcat (default) — or Jetty 12.1 |
| Embedding WireMock/MockServer as the engine | Explicitly out of scope per PROJECT.md — its data model would constrain UI/DB/script/protocol evolution | Custom engine *inspired by* WireMock matching + Mockoon templating |
| GraalJS JSR-223 `ScriptEngine` path | Not bundled by default since GraalVM JDK 21; coarser security control | `org.graalvm.polyglot.Context` API directly |
| Create React App / Webpack (no reason) | Effectively deprecated; slow DX | Vite 8 |
| H2 in default (regular) mode for v1 | SQL written against H2's own dialect won't port cleanly to PostgreSQL later | H2 with `MODE=PostgreSQL` compatibility mode |

## Stack Patterns by Variant

- GraalJS still works (it's a normal Java library since Truffle "unchained" at JDK 21) but scripts are JIT-compiled like any code, so cold-start/throughput is lower.
- Because: for best script performance, deploy on **GraalVM for JDK 21** so the Graal compiler optimizes the JS engine. Not required for v1 correctness.
- Swap GraalJS for Groovy and harden with `SecureASTCustomizer` + an allowlist.
- Because: lower learning curve for Java devs, but you take on the sandboxing burden GraalJS gives for free.
- Develop against PostgreSQL in Testcontainers from day one; keep H2 only for fast unit tests.
- Because: catches dialect drift early and proves the storage abstraction continuously.
- Vue 3 + Vite + Pinia + `@tanstack/vue-query` + Naive UI + `monaco-editor` works 1:1 with this architecture.
- Because: developer familiarity beats marginal ecosystem depth.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| Spring Boot 4.1.0 | JDK 17 – 25 (run on JDK 21 LTS) | Baseline Java 17; Java 21/25 recommended. JDK 21 fully supported. (HIGH) |
| Spring Boot 4.1.0 | Spring Framework 7.0, Jakarta EE 11, Tomcat 11, Hibernate ORM 7.1, Jackson 3 | Generational reset — let the BOM manage all of these; do not pin Spring Framework. (HIGH) |
| GraalJS polyglot/js 25.0.x | JDK 21+ | Polyglot libs are backward-compatible with the latest LTS GraalVM (started at JDK 21). Runs on stock OpenJDK 21; best perf on GraalVM JDK 21. (MEDIUM on perf nuance, HIGH on availability) |
| JsonPath 3.0.0 | Java 17+, Jackson 3 | Ships a Jackson 3 provider — matches Boot 4's default. Avoid 2.x with Boot 4. (HIGH) |
| Datafaker 2.5.4 | Java 17+ | 2.x needs Java 17 (we have 21). (HIGH) |
| Handlebars.java 4.5.1 | Java 21 (CI-tested) | 2026-05 release adds Java 21 to CI and bumps handlebars.js to 4.7.9 (security). (HIGH) |
| Flyway 11.x | H2 2.x, PostgreSQL 13+ | Use a recent Flyway (BOM-managed). Old Flyway (≤8.x) does NOT support H2 2.x. (HIGH) |
| H2 2.3.x | `MODE=PostgreSQL` | e.g. `jdbc:h2:file:./data/mockboard;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE`. Eases later PostgreSQL swap; disable auto-shutdown so Spring controls lifecycle. (HIGH) |
| Ant Design 6.4.x | React 18+ (use 19) | v6 dropped <React 18 and IE; v5→v6 is a smooth upgrade. (HIGH) |
| TanStack Query v5 | React 18/19 | No React v6 exists; v5 is current. (HIGH) |
| Vite 8.0.x | Node 20.19+ / 22.12+ | ESM-only; older Node will fail. (HIGH) |

## Sources

- spring.io/blog "Spring Boot 4.0.0 available now" (2025-11-20) — Boot 4 GA, Jackson 3, modular jars, Java 17 + first-class Java 25. HIGH
- GitHub spring-projects/spring-boot v4.1.0 release + InfoQ "Spring Boot 4.1" (2026-06-10) — current version is 4.1.0; jOOQ 3.20 needs Java 21 but baseline stays 17. HIGH
- Spring Boot 4.0 Migration Guide (GitHub wiki) — "requires Java 17 or later," Jakarta EE 11 / Servlet 6.1, Undertow dropped. HIGH
- Baeldung "Spring Boot 4 & Spring Framework 7" — Jakarta EE 11 (Servlet 6.1, JPA 3.2, Validation 3.1), Jackson 3, JUnit 4 removed → Jupiter 6, Java 21/25 recommended. HIGH
- graalvm.org GraalJS docs + Nashorn Migration Guide + ScriptEngine page — Nashorn removed JDK 15; GraalJS secure-by-default; `org.graalvm.polyglot` coordinates; ScriptEngine not bundled by default since JDK 21. HIGH
- graalvm.org/javascript — polyglot/js 25.0.2 Maven coordinates. HIGH
- "Truffle Unchained" (GraalVM Medium) — Polyglot libs from Maven Central, backward-compatible with latest LTS GraalVM starting JDK 21. MEDIUM
- GitHub json-path/JsonPath 3.0.0 (2026-02-22) — Java 17 baseline, Jackson 3 provider. HIGH
- datafaker.net + GitHub datafaker-net/datafaker 2.5.4 (2026-02) + DiUS/java-faker abandonment issue. HIGH
- GitHub jknack/handlebars.java v4.5.1 (2026-05-05) — Java 21 CI, handlebars.js 4.7.9 security bump. HIGH
- PebbleTemplates/pebble 4.1.1 (2026-02) — BSD-3, active; alternative templating. MEDIUM
- Vite CHANGELOG (8.0.16, 2026-06) + "Vite 7 is out" (Node 20.19+/22.12+, ESM-only). HIGH
- React v19.0.7 release (2026-06-01); TypeScript 6.0 bridge release. HIGH
- Ant Design changelog 6.4.4 (2026-06-12) + "Ant Design 6.0 is Here" (React 18+ min). HIGH
- TanStack Query — no React v6; v5 current (Medium analysis, 2026-04). HIGH
- Spring Boot Build Systems docs (4.1) — Maven or Gradle recommended; BOM manages dependency versions. HIGH
- Flyway/H2 compatibility (GitHub flyway issue #3466, StackOverflow) — old Flyway can't handle H2 2.x; use recent Flyway + PostgreSQL compat mode. MEDIUM-HIGH

<!-- GSD:stack-end -->

<!-- GSD:conventions-start source:CONVENTIONS.md -->

## Conventions

Conventions not yet established. Will populate as patterns emerge during development.
<!-- GSD:conventions-end -->

<!-- GSD:architecture-start source:ARCHITECTURE.md -->

## Architecture

Architecture not yet mapped. Follow existing patterns found in the codebase.
<!-- GSD:architecture-end -->

<!-- GSD:skills-start source:skills/ -->

## Project Skills

No project skills found. Add skills to any of: `.claude/skills/`, `.agents/skills/`, `.cursor/skills/`, `.github/skills/`, or `.codex/skills/` with a `SKILL.md` index file.
<!-- GSD:skills-end -->

<!-- GSD:workflow-start source:GSD defaults -->

## GSD Workflow Enforcement

Before using Edit, Write, or other file-changing tools, start work through a GSD command so planning artifacts and execution context stay in sync.

Use these entry points:

- `/gsd-quick` for small fixes, doc updates, and ad-hoc tasks
- `/gsd-debug` for investigation and bug fixing
- `/gsd-execute-phase` for planned phase work

Do not make direct repo edits outside a GSD workflow unless the user explicitly asks to bypass it.
<!-- GSD:workflow-end -->

<!-- GSD:profile-start -->

## Developer Profile

> Profile not yet configured. Run `/gsd-profile-user` to generate your developer profile.
> This section is managed by `generate-claude-profile` -- do not edit manually.
<!-- GSD:profile-end -->
