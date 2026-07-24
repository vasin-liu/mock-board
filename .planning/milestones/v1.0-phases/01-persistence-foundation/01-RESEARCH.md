# Phase 1: 持久化地基与工程骨架 - Research

**Researched:** 2026-06-20
**Domain:** JDK 21 + Spring Boot 4.1 工程骨架与持久化地基(JPA/Hibernate JSON 列 + Flyway + H2(MODE=PostgreSQL) + Testcontainers-PG)
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**配置存储模型**
- **D-01:** Mock 配置聚合根以 **JSON 文档列**持久化——Hibernate `@JdbcTypeCode(SqlTypes.JSON)`,复杂结构(匹配规则、响应分支、header、故障配置)存入 JSON 列,便于 H2↔PostgreSQL 平滑迁移与后续无痛演进。
- **D-02:** 实体设计需考虑后续阶段会向该聚合追加匹配规则/多分支/模板/故障字段——JSON 列承载这些可变结构,顶层保留稳定的检索/标识字段。

**仓库与构建结构**
- **D-03:** 采用 **Monorepo**;前端 `mock-board-ui` 构建产物输出到后端 `src/main/resources/static/`,打成**单一可部署 jar**,部署最简、利于团队共享访问。

**端口隔离地基**
- **D-04:** **Phase 1 即预留双连接器**:管理面(UI + 管理 API)走 `server.port`,Mock 分发面占用独立第二端口。地基在骨架阶段定下,Phase 2 实现 catch-all 时不返工。

**PostgreSQL 验证时机**
- **D-05:** **Phase 1 即引入 Testcontainers-PostgreSQL CI**:Flyway 迁移与存储抽象从一开始就在真实 PG 上验证,提前消除 H2↔PG 可移植性风险。

**管理 API 风格**
- **D-06:** 管理 API 前缀 `/api`;错误响应统一用 **ProblemDetail(RFC 7807)**;内置 **Swagger/OpenAPI** 文档。

**测试与自动化框架**
- **D-07:** 后端 **JUnit 5 + MockMvc/RestAssured**;前端 **Vitest**;**Playwright** 做 E2E,目标打通"建接口 → 调用 → 断言"的端到端链路(链路在 Phase 2 才完整,Phase 1 先搭好框架与 CI 钩子)。

**审计与版本字段**
- **D-08:** 数据模型 Phase 1 即预置 **`@Version`(乐观锁)+ `createdAt` / `updatedAt` + `updatedBy`**,为后续快照版本(LIVE-02)与团队并发编辑铺路。`updatedBy` 暂存占位/系统值(v1 无用户体系)。

**数据文件与种子数据**
- **D-09:** H2 数据文件路径**可通过配置/环境变量覆盖**(默认 `./data`);Flyway **种入 1 个示例 Mock** 便于上手验证。

**运行时与容器**
- **D-10:** 运行时选 **GraalVM-for-JDK 21**(为 v1.x 脚本引擎铺路);**Phase 1 即产出 Dockerfile**,便于服务器部署与团队共享。

**项目坐标**
- **D-11:** `groupId=com.mockboard`,`artifactId=mock-board`,基础包 `com.mockboard`,应用名 `mock-board`。

### Claude's Discretion
- Maven 模块拆分粒度、Flyway 迁移文件命名/基线、Actuator 暴露端点集合、虚拟线程开关的具体配置项、双连接器的具体实现方式(Tomcat 额外 Connector vs 独立 context)等技术细节,由 research/planning 决定,遵循上述决策约束。

### Deferred Ideas (OUT OF SCOPE)
- 用户体系 / 认证(`updatedBy` 真实来源)— v2 认证加密阶段
- 脚本化响应(GraalJS 沙箱)— v1.x(DYN-03/04),GraalVM 运行时已为其铺路
- PostgreSQL 正式切换 — 存储抽象与 CI 已就绪,切换本身留待需要时
- 匹配引擎、catch-all 分发实现、UI 建接口/调用闭环 — Phase 2+
- 模板/故障/日志 — Phase 5-7
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| DATA-01 | Mock 配置持久化到数据库(H2),重启后仍存在 | H2 **文件模式** `jdbc:h2:file:./data/mockboard`(非 mem),`DB_CLOSE_ON_EXIT=FALSE` 交由 Spring 管生命周期;JPA Repository 写入;见 §Standard Stack、§Code Examples、Pitfall 1 |
| DATA-02 | 存储经抽象层(JPA/Repository + Flyway),预留切换 PostgreSQL | Spring Data JPA Repository 作为存储缝(storage seam);Flyway 单套迁移在 H2(MODE=PostgreSQL)与真实 PG 上同时通过;Hibernate `@JdbcTypeCode(SqlTypes.JSON)` 屏蔽方言差异;见 §Architecture Patterns Pattern 1/2、Pitfall 2 |
| DATA-03 | 团队成员通过浏览器访问、共享同一套配置 | 单一可部署 jar(前端构建产物入 `static/`)+ Dockerfile + 可配置数据文件路径;管理面绑定 `0.0.0.0:server.port`;见 §Architecture Patterns Pattern 3/4、§Code Examples |
</phase_requirements>

## Summary

Phase 1 是整个项目的"地基浇筑"阶段:它**不交付任何 Mock 业务能力**,而是确立后续所有阶段都要复用的技术底座——JDK 21 + Spring Boot 4.1 工程骨架、Spring Data JPA + Flyway 存储抽象、以 JSON 文档列承载可演进配置的聚合根实体、H2 文件库(PostgreSQL 兼容模式)、从第一天就跑在真实 PostgreSQL(Testcontainers)上的迁移验证,以及面向团队共享的单 jar + Dockerfile 打包。研究已确认这条技术路径上的每个组件版本与互操作性,整体置信度 **HIGH**:Spring Boot 4.1.0 GA(2026-06-10,基于 Spring Framework 7.0.8、Jackson 3、JUnit Jupiter 6)在 JDK 21 上完全受支持。

本阶段最关键、最值得提前消除的技术风险是 **H2↔PostgreSQL 的 JSON 列可移植性**(D-01/D-02)与 **双连接器隔离地基**(D-04)。研究给出明确、已验证的解法:JSON 列用 Hibernate `@JdbcTypeCode(SqlTypes.JSON)` 映射**结构化 Java 类型(record/POJO,而非裸 String)**,Flyway 迁移统一写 `jsonb` 列类型(PG 原生支持),H2 端通过 JDBC URL 的 `INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON` 注入域别名,使**同一套迁移脚本**在两库都能跑;并用 Testcontainers-PostgreSQL 在 CI 中对同一迁移做真实验证(成功标准 3)。双连接器在 Phase 1 用 `WebServerFactoryCustomizer<TomcatServletWebServerFactory>` + `addAdditionalTomcatConnectors` 预留第二端口,但 Phase 1 **不挂载** catch-all,仅留出干净挂载点,供 Phase 2 接入。

**Primary recommendation:** 用 start.spring.io 生成 Spring Boot 4.1.x(web、data-jpa、validation、actuator、flyway-core、flyway-database-postgresql、h2、postgresql)骨架 → 写一个以 JSON 列承载可变结构、顶层保留稳定标识/审计字段的 `MockEndpoint` 聚合根(+ `@Version` + 审计字段)→ 单套 Flyway `V1` 迁移(`jsonb` 列 + 1 条种子)在 H2(MODE=PostgreSQL,INIT 注入 JSONB 域)与 Testcontainers-PG 双跑通过 → 预留第二连接器、暴露 `/api` + ProblemDetail + springdoc v3.0.x + Actuator health → 前端 Vite 骨架经 `frontend-maven-plugin` 构建入 `static/` 打成单 jar + 产出 GraalVM-for-JDK-21 Dockerfile。

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| 应用启动 / 自动配置 / 虚拟线程 | API / Backend | — | Spring Boot 4.1 应用上下文;`spring.threads.virtual.enabled` 是服务端运行时开关 |
| Mock 配置持久化(DATA-01) | Database / Storage | API / Backend | H2 文件库落盘;JPA 实体/Repository 在后端定义写入口 |
| 存储抽象 / 方言无关(DATA-02) | API / Backend | Database / Storage | JPA Repository 是存储缝;Flyway/Hibernate 屏蔽 H2↔PG 方言 |
| Schema 迁移 | Database / Storage | API / Backend | Flyway 拥有 schema(`ddl-auto=validate`);后端仅校验 |
| 管理 API 骨架(`/api` + ProblemDetail + OpenAPI) | API / Backend | — | Spring MVC `@RestController`,控制面 |
| 双连接器端口隔离地基(D-04) | API / Backend | — | 嵌入式 Tomcat 第二 Connector;为 Phase 2 分发面预留 |
| 团队共享访问(DATA-03) | API / Backend | CDN / Static | 单 jar 内 `static/` 托管前端;`0.0.0.0` 绑定 + Dockerfile |
| 前端构建产物托管 | CDN / Static | API / Backend | Spring 静态资源服务 `classpath:/static`(产物由 Vite 构建) |
| 健康检查 | API / Backend | — | Actuator `/actuator/health` |
| 真实 PG 迁移验证(D-05) | Database / Storage | API / Backend | Testcontainers 拉起真实 PostgreSQL,CI 内运行 |

## Standard Stack

> 版本基线已在项目级 `.planning/research/STACK.md` 确认(HIGH)。下表仅列 **Phase 1 实际需要**的子集,并补充本轮针对 Phase 1 的新增/校验项(springdoc v3、frontend-maven-plugin、Testcontainers 用法)。

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JDK (GraalVM for JDK 21 / Temurin 21 LTS) | 21.0.x | 运行时/语言基线 | 用户指定;LTS;虚拟线程;GraalVM 为 v1.x 脚本引擎铺路(D-10)。`[VERIFIED: graalvm.org]` |
| Spring Boot | 4.1.0 | 框架、DI、自动配置、嵌入式 Tomcat | 当前 GA(2026-06-10),基于 Spring Framework 7.0.8、Spring Security 7.1.0;JDK 17+ 基线、JDK 21 完全支持。`[VERIFIED: github.com/spring-projects/spring-boot v4.1.0]` |
| Spring Web MVC (`spring-boot-starter-web`) | BOM(Spring 7.0) | 管理 API + 静态 SPA + (预留)分发面 | MVC + 虚拟线程,非 WebFlux。`[CITED: STACK.md]` |
| Spring Data JPA (`spring-boot-starter-data-jpa`) | BOM(Hibernate ORM 7.1,JPA 3.2) | 持久化 + 存储抽象缝(DATA-02) | Repository 抽象正是"H2 现在、PG 以后"所需的间接层。`[CITED: STACK.md]` |
| Bean Validation (`spring-boot-starter-validation`) | BOM(Hibernate Validator 9 / Jakarta Validation 3.1) | DTO 校验 | 标准 Jakarta Validation。`[CITED: STACK.md]` |
| Flyway (`flyway-core` + `flyway-database-postgresql`) | 11.x(BOM 管理,**不要 pin**) | 版本化迁移 | Flyway 11 同时支持 H2 2.x 与 PostgreSQL;Boot 4.1 要求 PG 用 `flyway-database-postgresql` 模块。`[CITED: STACK.md]` |
| H2 Database | 2.3.x(BOM 管理) | v1 嵌入式存储(文件模式,免安装) | `MODE=PostgreSQL` 兼容模式,便于后续切 PG。`[CITED: STACK.md]` |
| PostgreSQL JDBC driver (`org.postgresql:postgresql`) | BOM 管理 | Testcontainers/真实 PG 连接 | D-05 真实 PG 验证所需。`[CITED: STACK.md]` |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Spring Boot Actuator (`spring-boot-starter-actuator`) | BOM 管理 | 健康检查(成功标准 1) | 暴露 `/actuator/health`(及 `info`)。`[CITED: STACK.md]` |
| springdoc-openapi (`springdoc-openapi-starter-webmvc-ui`) | **3.0.x**(本轮新增) | Swagger UI + OpenAPI 3(D-06) | **必须用 v3.0.x**——v3 是 Spring Boot 4 / Spring Framework 7 专用系列,v2.x 仅支持 Boot 3.x。`[VERIFIED: github.com/springdoc/springdoc-openapi releases v3.0.x]` |
| Testcontainers (`spring-boot-testcontainers` + `org.testcontainers:postgresql` + `:junit-jupiter`) | spring-boot-testcontainers 由 BOM 管理;TC 模块 1.20+ | CI 内真实 PG 迁移验证(D-05) | 用 `@ServiceConnection` 自动注入 datasource(Boot 3.1+,Boot 4 沿用),免 `@DynamicPropertySource`。`[VERIFIED: docs.docker.com / Spring Boot testcontainers docs]` |
| Rest Assured (`io.rest-assured:rest-assured`) | BOM 管理(test scope) | 端到端 HTTP 契约测试(D-07) | 与 MockMvc 二选一/并用;`spring-boot-starter-test` 已带 MockMvc/JUnit Jupiter/AssertJ/Mockito。`[CITED: STACK.md]` |
| Maven | 3.9.x+ | 后端构建工具 | Boot BOM + 零学习成本。本机已装 3.9.3。`[VERIFIED: 本机 mvn -version]` |
| frontend-maven-plugin (`com.github.eirslett:frontend-maven-plugin`) | 1.15.x(本轮新增) | 在 Maven 构建内安装 Node + 跑 `vite build`,产物入 `static/`(D-03) | 实现单 jar / monorepo 单命令打包。`[ASSUMED]`(npm/构建插件,需在 planning 时按 npm 注册表核对) |
| Vite + React + TypeScript | Vite 8.0.x / React 19 / TS 6 | 前端骨架(D-03;真实 UI 在 Phase 2) | Phase 1 仅建最小骨架打通构建链;UI 业务在 Phase 2。`[CITED: STACK.md]` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| 双连接器(Tomcat 额外 Connector,D-04) | 单端口 + 不可被声明的 `/__admin/**` 前缀 | 用户已锁定双连接器(物理隔离更强、Phase 2 catch-all 不返工);单端口方案仅作降级备选 |
| frontend-maven-plugin | 手动 `npm run build` + `maven-resources-plugin` 拷贝 | 手动方式更简单但破坏"单命令可重现构建"与 CI 一致性 |
| Hibernate `@JdbcTypeCode(SqlTypes.JSON)`(D-01 已锁) | Hypersistence Utils `JsonType` / 自研 `AttributeConverter` | D-01 已锁定原生 `@JdbcTypeCode`;无需第三方库,Hibernate 6+ 内置 |
| GraalVM-for-JDK 21(D-10 已锁) | Temurin/Zulu JDK 21 | 二者皆可运行;GraalVM 为 v1.x GraalJS 脚本引擎的 JIT 性能铺路,故锁定 GraalVM |
| springdoc-openapi | 手写 OpenAPI yaml / 仅 Swagger Core 注解 | springdoc 自动从控制器生成,维护成本最低 |

**Installation:**
```bash
# 后端:用 start.spring.io 选 starters(版本由 Spring Boot 4.1.x BOM 解析)
#   web, data-jpa, validation, actuator, flyway, h2, postgresql, testcontainers
# 额外(非 BOM 管理,需显式 version):
#   org.springdoc:springdoc-openapi-starter-webmvc-ui:3.0.x

# 前端骨架(产物在 Phase 2 充实):
npm create vite@latest mock-board-ui -- --template react-ts
```

**Version verification:**
- Spring Boot 4.1.0 → Spring Framework 7.0.8、Spring Security 7.1.0、Jackson 3、JUnit Jupiter 6 `[VERIFIED: github.com/spring-projects/spring-boot/releases/tag/v4.1.0]`
- springdoc-openapi v3.0.x 兼容矩阵:Boot 4.0.x / Spring 7.x / Java 17+ → `springdoc-openapi v3.0.x`(Boot 3.x 须用 v2.8.x)`[VERIFIED: springdoc release notes + discussion #3156]`
- 本机:Maven 3.9.3 ✓,Node v24.14.1 ✓,npm 11.13.0 ✓,Git 2.54 ✓;**JDK 21 已装(GraalVM-for-JDK 21.0.11+9.1 @ `E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1`,符合 D-10;Zulu 21.0.9 回退;默认 `java` 仍为 Zulu 8 → 经 build 脚本/toolchains 指向,不改全局 JAVA_HOME)**;**容器运行时 = Podman(已装)**(见 §Environment Availability)。`[VERIFIED: 本机探测 + 用户确认 2026-06-21]`

## Package Legitimacy Audit

> 本阶段后端依赖生态为 **Maven Central**(非 npm/pypi/crates),不在 `gsd-tools query package-legitimacy check`(仅 npm/pypi/crates)覆盖范围内;故以"官方文档/官方仓库坐标 + 知名维护组织"作为合法性依据。前端(npm)真实业务依赖在 **Phase 2** 加入,届时 planner 应对其逐一过 npm 合法性闸门。

| Package | Registry | Age | Source Repo | Verdict | Disposition |
|---------|----------|-----|-------------|---------|-------------|
| org.springframework.boot:* | Maven Central | 多年 | github.com/spring-projects/spring-boot | OK | Approved（官方 BOM） |
| org.springdoc:springdoc-openapi-starter-webmvc-ui | Maven Central | 多年(v3.0.x 2026 新系列) | github.com/springdoc/springdoc-openapi | OK | Approved（v3.0.x 官方发布） |
| com.h2database:h2 | Maven Central | 多年 | github.com/h2database/h2database | OK | Approved |
| org.postgresql:postgresql | Maven Central | 多年 | github.com/pgjdbc/pgjdbc | OK | Approved |
| org.flywaydb:flyway-core / flyway-database-postgresql | Maven Central | 多年 | github.com/flyway/flyway | OK | Approved |
| org.testcontainers:postgresql / junit-jupiter | Maven Central | 多年 | github.com/testcontainers/testcontainers-java | OK | Approved |
| io.rest-assured:rest-assured | Maven Central | 多年 | github.com/rest-assured/rest-assured | OK | Approved |
| com.github.eirslett:frontend-maven-plugin | Maven Central | 多年 | github.com/eirslett/frontend-maven-plugin | OK(标 `[ASSUMED]`,planning 时核对最新版) | Approved（核对版本后） |

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none
**npm 前端业务依赖:** 推迟到 Phase 2 加入并过 npm 合法性闸门(Phase 1 仅 Vite react-ts 官方模板骨架)。

## Architecture Patterns

### System Architecture Diagram

```
                         ┌────────────────────────────────────────────┐
[团队浏览器] ──HTTP──────▶│  管理面 / 控制面  (server.port, 0.0.0.0)     │
  (DATA-03)              │  ┌──────────────────────────────────────┐  │
                         │  │ /api/**   管理 REST (Phase 2+ 充实)    │  │
                         │  │ /         static/ 前端骨架 (D-03)      │  │
                         │  │ /actuator/health  (成功标准 1)         │  │
                         │  │ /swagger-ui  springdoc v3 (D-06)       │  │
                         │  │ ProblemDetail (RFC7807) 全局异常        │  │
                         │  └───────────────┬──────────────────────┘  │
                         │                  │  Service                 │
                         │                  ▼                          │
                         │  ┌──────────────────────────────────────┐  │
                         │  │ Repository (Spring Data JPA) = 存储缝  │  │ ← DATA-02
                         │  │   MockEndpointRepository               │  │
                         │  └───────────────┬──────────────────────┘  │
                         │                  │ Hibernate ORM 7.1        │
                         │                  │ @JdbcTypeCode(JSON)       │ ← D-01/D-02
                         │  ┌───────────────▼──────────────────────┐  │
                         │  │ MockEndpoint 聚合根                     │  │
                         │  │  顶层: id/method/path/priority/enabled │  │ ← 稳定可检索
                         │  │  +审计: version/createdAt/updatedAt/By │  │ ← D-08
                         │  │  payload: jsonb 文档列(可演进)         │  │ ← D-02
                         │  └───────────────┬──────────────────────┘  │
                         │  ╎ 预留第二连接器 (D-04, Phase 1 不挂载)    │
                         │  ╎ Mock 分发面 (mock.port) ← Phase 2 catch-all│
                         └──────────────────┼──────────────────────────┘
                                            │  Flyway V1 迁移(单套脚本)
                                            ▼
              ┌──────────────────────────────┐        ┌────────────────────────┐
              │ H2 file ./data/mockboard      │        │ PostgreSQL (Testcontainers)│
              │ MODE=PostgreSQL               │ ─CI同脚本验证─▶ │ 真实 jsonb 列          │ ← D-05
              │ INIT=CREATE DOMAIN JSONB AS JSON       │        │ (成功标准 3)            │
              └──────────────────────────────┘        └────────────────────────┘
                     (DATA-01 落盘,重启保留)
```

### Recommended Project Structure
```
mock-board/
├── pom.xml                         # Spring Boot 4.1, 含 frontend-maven-plugin
├── Dockerfile                      # GraalVM-for-JDK-21 多阶段 (D-10)
├── src/main/java/com/mockboard/    # 基础包 com.mockboard (D-11)
│   ├── MockBoardApplication.java
│   ├── config/                     # WebServerFactoryCustomizer(第二连接器 D-04)、OpenAPI、虚拟线程
│   ├── admin/                      # 控制面 controllers/DTO/全局异常(ProblemDetail)
│   ├── domain/                     # MockEndpoint 聚合根 + JSON payload 类型 + 审计基类
│   └── repository/                 # MockEndpointRepository(存储缝,DATA-02)
├── src/main/resources/
│   ├── application.yml             # H2 file MODE=PostgreSQL;datasource 路径可覆盖(D-09);ports;虚拟线程
│   ├── db/migration/               # Flyway V1__init.sql(jsonb 列 + 1 条种子 D-09)
│   └── static/                     # 前端构建产物(由 vite build 注入)
├── src/test/java/com/mockboard/
│   ├── ...RepositoryH2Test         # H2 持久化/重启保留(DATA-01)
│   └── ...MigrationPostgresIT      # Testcontainers-PG 同套迁移验证(D-05)
└── mock-board-ui/                  # Vite + React + TS 骨架(Phase 2 充实)
    └── (vite build → ../src/main/resources/static/)
```

### Pattern 1: 存储抽象缝(Repository as Storage Seam)— DATA-02
**What:** 所有 DB 访问只经 Spring Data JPA Repository 接口;实体用 JPA/Hibernate 注解,**不写任何方言特定 SQL**;schema 由 Flyway 管,`spring.jpa.hibernate.ddl-auto=validate`(Flyway 拥有 schema,Hibernate 仅校验)。
**When to use:** 整个数据访问层。
**Example:**
```java
// Source: Spring Data JPA 标准用法
public interface MockEndpointRepository extends JpaRepository<MockEndpoint, UUID> {
    Optional<MockEndpoint> findByMethodAndPath(String method, String path);
    List<MockEndpoint> findByEnabledTrue();
}
```

### Pattern 2: JSON 文档列 + 稳定顶层字段(可演进聚合根)— D-01/D-02
**What:** 聚合根顶层保留**稳定、可检索/可建索引**的标识列(id、method、path、priority、enabled)与审计列;把会随阶段演进的复杂结构(匹配规则、响应分支、header、故障配置)整体塞进一个 `jsonb` 文档列,用 `@JdbcTypeCode(SqlTypes.JSON)` 映射到**结构化 Java 类型**(record/POJO,不是裸 String)。后续阶段往 JSON payload 里加字段**无需 schema 迁移**。
**When to use:** Mock 配置聚合根。
**Example:**
```java
// Source: Hibernate ORM 6+ User Guide §JSON mapping
@Entity
@Table(name = "mock_endpoint")
public class MockEndpoint {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // —— 稳定顶层(可检索/可索引) ——
    @Column(nullable = false) private String method;
    @Column(nullable = false) private String path;
    @Column(nullable = false) private int priority;      // 默认 5(WireMock 风格)
    @Column(nullable = false) private boolean enabled;

    // —— 可演进 JSON 文档列(承载未来匹配/分支/模板/故障字段) ——
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", columnDefinition = "jsonb", nullable = false)
    private MockConfig config;     // record/POJO,Jackson 3 自动序列化

    // —— 审计 + 乐观锁(D-08) ——
    @Version private long version;
    @CreatedDate  private Instant createdAt;
    @LastModifiedDate private Instant updatedAt;
    @Column private String updatedBy;   // v1 占位/系统值
}
```
> 用 `@JdbcTypeCode(SqlTypes.JSON)` 映射结构化类型而非裸 `String`,可避开 H2 原生 JSON 类型对字符串做双重转义的坑(见 Pitfall 4)。审计字段建议用 `@EntityListeners(AuditingEntityListener.class)` + `@EnableJpaAuditing`。

### Pattern 3: 双连接器端口隔离地基(Phase 1 预留,Phase 2 挂载)— D-04
**What:** 用 `WebServerFactoryCustomizer<TomcatServletWebServerFactory>` 调 `addAdditionalTomcatConnectors(...)` 给嵌入式 Tomcat 加第二个 HTTP Connector(端口取自配置,如 `mock.port`)。**Phase 1 只预留连接器、不在其上挂任何 catch-all**——确保 Phase 2 实现分发面时有干净挂载点、管理面绝不会被 Mock 路径吞掉。
**When to use:** 应用配置启动期。
**Example:**
```java
// Source: Spring Boot Howto — Enable Multiple Connectors with Tomcat
@Configuration(proxyBeanMethods = false)
public class DualConnectorConfig {
    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> mockConnector(
            @Value("${mock.port:8081}") int mockPort) {
        return factory -> {
            Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
            connector.setPort(mockPort);
            factory.addAdditionalTomcatConnectors(connector);
        };
    }
}
```
**Trade-offs:** 经 `addAdditionalTomcatConnectors` 添加的连接器**不会**应用标准 Spring Boot 连接器定制器(需手动配置该连接器的属性);两端口共享同一 Servlet 上下文与应用上下文。Phase 1 仅验证"应用以双端口启动";路由隔离逻辑属 Phase 2。

### Pattern 4: 单一可部署 jar + 团队共享访问 — D-03/DATA-03
**What:** `frontend-maven-plugin` 在 Maven `prepare-package` 阶段安装固定版本 Node、跑 `vite build`,把产物输出到 `src/main/resources/static/`;`mvn package` 产出含前端的单一 fat jar。服务绑定 `0.0.0.0:server.port`(默认行为),团队浏览器即可访问同一后端、共享 H2 中的同一套配置。
**When to use:** 打包与部署。
**Trade-offs:** 构建变慢(含前端);换来"一个 jar / 一条命令 / 一处部署"的团队共享体验。

### Anti-Patterns to Avoid
- **用 `ddl-auto=update`/`create` 让 Hibernate 建表:** 与 Flyway 抢 schema 所有权、破坏可移植性验证。→ 用 `ddl-auto=validate`,schema 只由 Flyway 管。
- **JSON payload 映射成裸 `String`:** H2 原生 JSON 类型会对字符串双重转义,出现 `"\"{...}\""` 之类回读异常。→ 映射结构化 record/POJO。
- **Phase 1 就在第二连接器上挂 catch-all:** 越界(属 Phase 2)且易把管理面吞掉。→ Phase 1 只预留连接器。
- **迁移脚本写 H2 专有 DDL 或 PG 专有 `::json` 转换:** 破坏单套脚本跨库。→ 写 `jsonb`,H2 端用 INIT 注入 JSONB 域别名。
- **仅以 H2 绿色作为可移植性闸门:** H2(MODE=PostgreSQL)只是近似。→ Testcontainers-PG 跑同套迁移(D-05)。

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JSON 列读写/序列化 | 自研 `AttributeConverter` + 手动 Jackson | Hibernate `@JdbcTypeCode(SqlTypes.JSON)`(D-01) | Hibernate 6+ 内置、自动探测 Jackson、跨库方言适配 |
| Schema 迁移/基线/校验 | 手写 SQL 顺序执行/启动建表 | Flyway(`V1__init.sql`) | 版本化、可重复、跨 H2/PG;`ddl-auto=validate` 防漂移 |
| 真实 PG 测试环境 | 手装本地 PG / 共享测试库 | Testcontainers `@ServiceConnection`(D-05) | 一次性、隔离、CI 零配置、贴近生产 |
| RFC 7807 错误体 | 自研错误 DTO + `@ExceptionHandler` 拼 JSON | Spring 6+ `ProblemDetail` / `ResponseEntityExceptionHandler`(D-06) | Spring 原生,内容协商、字段标准化 |
| OpenAPI 文档 | 手写/手维护 openapi.yaml | springdoc-openapi v3.0.x(D-06) | 从控制器自动生成 + Swagger UI |
| 跨 H2/PG 类型差异(如 jsonb、serial) | 维护两份迁移脚本 | 单套脚本 + H2 `INIT` 域别名 / Flyway placeholders | 单一可信源,避免脚本漂移 |
| 前端构建并入 jar | 手动拷贝 dist/ | frontend-maven-plugin(D-03) | 可重现、CI 一致、单命令 |
| 审计字段填充 | 在每个 service 手设 createdAt/updatedAt | Spring Data JPA Auditing(`@CreatedDate` 等,D-08) | 声明式、统一、不漏填 |

**Key insight:** Phase 1 的价值在于"把后续所有阶段都要踩的可移植性/迁移/序列化坑用框架内置能力一次性铺平"。任何自研替代都会在 Phase 2+ 反噬。

## Common Pitfalls

### Pitfall 1: H2 用了内存模式或退出即关库,DATA-01"重启后保留"假性通过
**What goes wrong:** 用 `jdbc:h2:mem:...` 或默认退出关库,单测/单次运行看似可持久化,但重启后数据消失,DATA-01 实际未达成。
**Why it happens:** 教程默认用 mem 模式;`DB_CLOSE_ON_EXIT` 默认行为与 Spring 生命周期不一致。
**How to avoid:** 用**文件模式** `jdbc:h2:file:./data/mockboard;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE`;数据文件路径经配置/环境变量可覆盖(D-09,如 `MOCKBOARD_DATA_DIR`)。验证步骤须包含"启动→写入→**重启进程**→读到同一数据"。
**Warning signs:** 测试用 mem 库;`./data` 目录不存在;重启后列表为空。

### Pitfall 2: H2↔PostgreSQL JSON 列可移植性陷阱(本阶段头号风险)
**What goes wrong:** Flyway 迁移在 H2 写 `jsonb` 列 → H2 报 `Unknown data type: "JSONB"`;或在 PG 上盲跑 `CREATE DOMAIN jsonb` 与 PG 内置 `jsonb` 冲突;或 JSON 回读跨库行为不一致。`MODE=PostgreSQL` 只是近似,非真 PG。
**Why it happens:** H2 不原生支持 `jsonb`(只有 `json`);PG 原生有 `jsonb`;把 `MODE=PostgreSQL` 当成真 PG。
**How to avoid（已验证的单套脚本解法）:**
1. 实体侧:`@JdbcTypeCode(SqlTypes.JSON)` + `@Column(columnDefinition = "jsonb")`,映射**结构化类型**。
2. Flyway 迁移侧:统一写 `jsonb`(PG 原生认识,无需改)。
3. H2 侧:在 **JDBC URL** 加 `;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON`——仅 H2 拿到 `JSONB→JSON` 域别名,**迁移脚本本身保持 DB 无关**;PG 不受影响。
4. **不要**把 `CREATE DOMAIN jsonb` 写进 Flyway 迁移(会在 PG 上与内置类型冲突)。
5. 用 Testcontainers-PG 跑**同一套**迁移做真实验证(D-05);H2 绿色不作为唯一闸门。
**Warning signs:** 迁移在 H2 报 Unknown data type JSONB;PG 报 domain 冲突;JSON 回读出现双重转义 `"\"...\""`;无 PG CI 任务。

### Pitfall 3: springdoc / 依赖用错大版本(Boot 4 生态断代)
**What goes wrong:** 引入 `springdoc-openapi v2.x`(Boot 3 系列)→ 因 Spring Boot 4 移动/重命名了类而 ClassNotFound / 启动失败;或误用 JUnit 4、Jackson 2 API。
**Why it happens:** Boot 4 是"代际重置"(Spring 7、Jakarta EE 11、Jackson 3、JUnit Jupiter 6、Tomcat 11),旧教程/旧 BOM 不适配。
**How to avoid:** springdoc 必须用 **v3.0.x**;测试用 **JUnit Jupiter 6**(JUnit 4 已移除);JSON 默认 **Jackson 3**(`tools.jackson.*` 包名,注解仍在 `com.fasterxml.jackson.annotation`);嵌入式服务器用默认 Tomcat(Undertow 已被 Boot 4 移除);让 Boot BOM 管版本、不要 pin Spring Framework。
**Warning signs:** 启动报缺类/方法;`@RunWith` 不被识别;`com.fasterxml.jackson.databind.ObjectMapper` 自动配置缺失。

### Pitfall 4: 实体 JSON 字段映射成裸 String → H2 双重转义
**What goes wrong:** `@Column(columnDefinition="json") private String data;` 在 H2 下被当作 JSON 字符串值存储(含双引号转义),回读得到被转义的字符串而非原 JSON。
**Why it happens:** H2 原生 JSON 类型对字符串做 JSON 字面量转义(见 H2 datatypes 文档)。
**How to avoid:** 映射**结构化类型**(record/POJO/`JsonNode`),由 Hibernate + Jackson 3 处理序列化;确保类路径有 JSON 库(Boot 4 默认 Jackson 3 已满足);在 H2 与 Testcontainers-PG 上都做一次**往返(round-trip)断言**。
**Warning signs:** 回读值形如 `"\"{\\\"k\\\":1}\""`;仅 H2 出问题、PG 正常(或反之)。

### Pitfall 5: 第二连接器属性/绑定地址遗漏,影响团队共享(DATA-03)
**What goes wrong:** 误把服务绑到 `localhost`,团队访问不到;或第二连接器忘了设属性(它不继承标准定制器)。
**Why it happens:** `addAdditionalTomcatConnectors` 添加的连接器不应用 Boot 标准连接器定制;默认绑定地址理解偏差。
**How to avoid:** 主连接器默认绑 `0.0.0.0`(满足团队访问);第二连接器在创建时显式设端口等属性;在 Dockerfile/compose 暴露 `server.port`(及预留的 `mock.port`)。Phase 1 验证"团队/另一台机器浏览器可访问 `/actuator/health` 与 `/`"。
**Warning signs:** 仅本机可访问;`docker run -p` 后外部 404/连接拒绝。

## Code Examples

### application.yml 关键配置(H2 文件 + PostgreSQL 模式 + JSONB 域 + 虚拟线程 + Actuator + Flyway)
```yaml
# Source: 综合 H2/Hibernate/Spring Boot 4.1 官方用法
mock:
  port: ${MOCK_PORT:8081}          # D-04 预留分发面端口(Phase 1 不挂载)

server:
  port: ${SERVER_PORT:8080}        # 默认绑 0.0.0.0,团队共享(DATA-03)

spring:
  threads:
    virtual:
      enabled: true                # JDK 21 虚拟线程(Discretion)
  datasource:
    # DATA-01 文件模式落盘;D-09 路径可覆盖;Pitfall 2 用 INIT 注入 JSONB 域
    url: jdbc:h2:file:${MOCKBOARD_DATA_DIR:./data}/mockboard;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON
    driver-class-name: org.h2.Driver
    username: sa
    password: ""
  jpa:
    hibernate:
      ddl-auto: validate           # Flyway 拥有 schema(Pattern 1)
    open-in-view: false
  flyway:
    enabled: true
    locations: classpath:db/migration

management:
  endpoints:
    web:
      exposure:
        include: health,info       # 成功标准 1(Actuator health 可用)
```

### Flyway 单套迁移 V1__init.sql(jsonb 列 + 1 条种子,跨 H2/PG)— D-09
```sql
-- Source: 跨库可移植 DDL(H2 经 INIT 域别名认识 jsonb;PG 原生支持)
CREATE TABLE mock_endpoint (
    id          UUID         NOT NULL PRIMARY KEY,
    method      VARCHAR(16)  NOT NULL,
    path        VARCHAR(2048) NOT NULL,
    priority    INTEGER      NOT NULL DEFAULT 5,
    enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
    config      JSONB        NOT NULL,         -- 可演进文档列(D-02)
    version     BIGINT       NOT NULL DEFAULT 0,   -- 乐观锁(D-08)
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL,
    updated_by  VARCHAR(255)
);

-- 顶层稳定字段建索引(可检索)
CREATE INDEX idx_mock_endpoint_method_path ON mock_endpoint (method, path);

-- D-09 种子:1 个示例 Mock(config 为最小占位结构,后续阶段扩展)
INSERT INTO mock_endpoint (id, method, path, priority, enabled, config, version, created_at, updated_at, updated_by)
VALUES ('00000000-0000-0000-0000-000000000001', 'GET', '/hello', 5, TRUE,
        '{"description":"sample mock seeded by Flyway"}', 0,
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'system');
```

### Testcontainers-PostgreSQL 集成测试(同套迁移真实验证)— D-05 / 成功标准 3
```java
// Source: Spring Boot Testcontainers @ServiceConnection 官方模式
@SpringBootTest
@Testcontainers
class MigrationPostgresIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockEndpointRepository repository;

    @Test
    void flywayMigratesAndJsonRoundTripsOnRealPostgres() {
        // Flyway 已在真实 PG 上跑完同一套迁移;种子可读
        assertThat(repository.count()).isGreaterThanOrEqualTo(1);
        // JSON 往返断言(Pitfall 4)
        MockEndpoint saved = repository.save(/* 含结构化 config 的实体 */);
        MockEndpoint reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getConfig()).isEqualTo(saved.getConfig());
    }
}
```

### 全局 ProblemDetail(RFC 7807)异常处理 — D-06
```java
// Source: Spring Framework 6+ ProblemDetail
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    ProblemDetail handleNotFound(EntityNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Resource Not Found");
        return pd;
    }
}
```

### Dockerfile(GraalVM-for-JDK-21 JVM 运行时,多阶段)— D-10
```dockerfile
# Source: Oracle GraalVM Container Images (container-registry.oracle.com/graalvm/jdk:21)
# 说明:Phase 1 目标是 GraalVM JVM 运行时(为 v1.x GraalJS 脚本引擎的 Graal JIT 铺路),
#       不是 native-image(native 需 JDK 25 + 反射 hints,超出 Phase 1 范围)。
FROM container-registry.oracle.com/graalvm/jdk:21 AS build
WORKDIR /build
COPY . .
RUN ./mvnw -B -DskipTests package          # 含 frontend-maven-plugin 构建前端入 static/

FROM container-registry.oracle.com/graalvm/jdk:21
WORKDIR /app
COPY --from=build /build/target/mock-board-*.jar app.jar
ENV MOCKBOARD_DATA_DIR=/data
VOLUME /data                                # H2 文件持久化(DATA-01)
EXPOSE 8080 8081                            # 管理面 + 预留分发面(D-04)
ENTRYPOINT ["java","-jar","/app/app.jar"]
```
> 备选基础镜像:社区版 `ghcr.io/graalvm/jdk-community:21`(免 OTN 许可)。`[ASSUMED]` 许可与拉取策略由 planning/部署环境确认。

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Spring Boot 3.x(Spring 6) | Spring Boot 4.1(Spring 7) | 2025-11 GA,4.1 于 2026-06 | Jakarta EE 11、Jackson 3、JUnit 6、Tomcat 11、Undertow 移除 |
| Jackson 2(`com.fasterxml.jackson.databind`) | Jackson 3(`tools.jackson.*`,注解仍 `com.fasterxml.jackson.annotation`) | Boot 4 默认 | 用 `JsonMapper.builder()` 替 `Jackson2ObjectMapperBuilder` |
| JUnit 4 / SpringRunner | JUnit Jupiter 6 / SpringExtension | Spring 7 移除 JUnit 4 | `@Nested` 测试上下文作用域改为方法级(见 Open Questions) |
| springdoc v2.x | springdoc v3.0.x | Boot 4 专用系列 | Boot 4 必须 v3;v2 不兼容 |
| Hibernate 5 `@TypeDef`/第三方 JsonType | Hibernate 6+ `@JdbcTypeCode(SqlTypes.JSON)` | Hibernate 6 | JSON 映射内置,无需第三方库 |
| Testcontainers `@DynamicPropertySource` | `@ServiceConnection`(Boot 3.1+,4 沿用) | Boot 3.1 | datasource 自动注入,样板大减 |
| H2 默认模式 | H2 `MODE=PostgreSQL` + 文件 | 本项目约束 | 可移植性近似;仍需 Testcontainers-PG 真验证 |

**Deprecated/outdated:**
- Undertow 嵌入式服务器:Boot 4 移除 → 用默认 Tomcat。
- `AntPathMatcher` 路由排序:已弃用 → `PathPattern`(与 Phase 2 分发相关)。
- Nashorn / JavaFaker:不存在/已废弃(与 Phase 1 无关,后续阶段注意)。

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `frontend-maven-plugin` 1.15.x 为当前合适版本 | Standard Stack | 版本过旧/不兼容 Node 24;planning 时按 npm/Maven Central 核对最新 |
| A2 | GraalVM Oracle 镜像 `container-registry.oracle.com/graalvm/jdk:21` 许可适合本项目部署 | Code Examples / D-10 | 许可限制;可改用社区版 `ghcr.io/graalvm/jdk-community:21` |
| A3 | H2 `INIT=CREATE DOMAIN ... AS JSON` + Hibernate `SqlTypes.JSON` 在本项目 Hibernate 7.1 上 JSON 往返一致 | Pitfall 2/4 | 若回读不一致,降级 `AS TEXT` 域 + 验证;Testcontainers-PG 为真实闸门(已要求往返断言) |
| A4 | Rest Assured 由 Spring Boot 4.1 BOM 管理且兼容 JUnit Jupiter 6 | Standard Stack | 若未被 BOM 管理需显式 version;MockMvc 始终可作主力,Rest Assured 可选 |
| A5 | springdoc v3.0.x 在 GraalVM JVM(非 native)模式下无额外配置即可用 | Standard Stack | 仅 native image 模式才需 reachability metadata(本阶段非 native),风险低 |

**说明:** 以上为 LOW 置信项,planner/discuss 应在锁定前确认(尤其 A1/A2 的具体版本与镜像许可)。核心技术路径(Boot 4.1、JPA、Flyway、JSON 列、Testcontainers、双连接器)均为 VERIFIED/CITED。

## Open Questions (RESOLVED)

1. **JDK 21 运行时定位(已确定,GraalVM 符合 D-10)**
   - What we know:本机默认 `java` 为 Zulu 8;另已安装 **GraalVM-for-JDK 21.0.11+9.1** 于 `E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1`(及 Zulu 21.0.9 于 `...\zulu-jdk21.0.9` 作回退)。用户要求**不修改全局 JAVA_HOME**,由工程自行指向该目录。
   - **RESOLVED(用户确认 2026-06-21):** 计划 01-01 Task 1 经 `build.ps1`/`build.sh` 设进程级 `JAVA_HOME` 指向 **GraalVM 21** 目录 + 仓库根 `toolchains.xml` `<jdkHome>`(vendor graalvm)锁定,使 Maven 核心与插件运行在 GraalVM JDK 21;全局环境变量不变。符合 D-10 偏好;容器镜像基底亦取 GraalVM(01-06)。

2. **容器运行时(已确定为 Podman)**
   - What we know:本机已装 **Podman**(Docker 不在 PATH)。
   - **RESOLVED(用户确认 2026-06-21):** Testcontainers-PG(01-05)经 Podman socket 本地运行(DOCKER_HOST→podman,rootless 置 `TESTCONTAINERS_RYUK_DISABLED=true`);镜像(01-06)经 `podman build`/`podman run` 本地验证(Dockerfile==Containerfile)。集成测试仍归 `*IT`/Failsafe 与 H2 单测分离;CI 用其容器运行时。

3. **Spring 7 测试上下文作用域变更(`@Nested` 测试)**
   - What we know:Spring Framework 7 的 `SpringExtension` 改用**方法级** `ExtensionContext`;`@Nested` 层级测试在升级后可能失败。
   - What's unclear:本项目是否会用 `@Nested`。
   - Recommendation:若遇到,设 `spring.test.extension.context.scope=test_class`(或 `@SpringExtensionConfig(useTestClassScopedExtensionContext=true)`)。Phase 1 测试简单,风险低,记录备查。
   - **RESOLVED:** Phase 1 测试不使用 `@Nested`(风险低);缓解项已记录备查,无需计划动作。

4. **双连接器在 Phase 1 的验证边界**
   - What we know:Phase 1 仅"预留"第二连接器、不挂 catch-all。
   - What's unclear:成功标准未显式要求验证第二端口已监听。
   - Recommendation:Phase 1 验证"应用以两个端口启动且第二端口可建立 TCP 连接(返回 404/空亦可)";真正的路由隔离断言留给 Phase 2。
   - **RESOLVED:** 计划 01-03 Task 2(`DualConnectorStartupTest`)验证第二端口已监听;路由隔离断言留给 Phase 2。

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|-------------|-----------|---------|----------|
| JDK 21(GraalVM,D-10) | 编译/运行整个应用(成功标准 1) | ✓ | GraalVM-for-JDK 21.0.11+9.1 @ `E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1`(默认 `java` 仍为 Zulu 8;Zulu 21.0.9 @ `...\zulu-jdk21.0.9` 为回退) | 构建经进程级 JAVA_HOME(build.ps1/build.sh)+ toolchains.xml 指向 GraalVM 目录,**不改全局 JAVA_HOME** |
| Maven | 后端构建 | ✓ | 3.9.3 | 经 build 脚本使 Maven 核心运行在 GraalVM 21(Boot 4 插件需 17+) |
| Podman(容器运行时) | Testcontainers-PG(D-05)、镜像构建(D-10) | ✓ | 本机已装 | Testcontainers 经 Podman socket(DOCKER_HOST→podman,rootless 置 TESTCONTAINERS_RYUK_DISABLED=true);镜像经 `podman build`(Dockerfile==Containerfile)。CI 用其容器运行时 |
| Node.js | 前端 Vite 构建(D-03) | ✓ | v24.14.1(满足 Vite 8 的 ≥20.19/22.12) | frontend-maven-plugin 亦可下载固定版 Node |
| npm | 前端依赖 | ✓ | 11.13.0 | — |
| Git | 版本控制/CI | ✓ | 2.54.0 | — |

**Missing dependencies with no fallback:**
- 无 —— Phase 1 所需运行时(JDK 21、容器运行时 Podman、Node/npm、Maven、Git)在本机均已就绪。

**Environment notes:**
- **JDK 21(GraalVM,符合 D-10)**:本机已装 **GraalVM-for-JDK 21.0.11+9.1**(`...\graalvm-jdk-21.0.11+9.1`),作为 Phase 1 本地工具链(Zulu 21.0.9 为回退);容器镜像基底按 D-10 仍取 GraalVM(01-06)。**不修改全局 JAVA_HOME**:经 build.ps1/build.sh 进程级设定 + toolchains.xml 直接指向 GraalVM 21 目录(路径含 `+`,脚本内单引号包裹)。
- **Podman**:本机已装,Testcontainers-PG 集成测试(D-05)与镜像构建(D-10)本地即可经 Podman 运行;CI 经其容器运行时执行。Windows 上需 `podman machine` 已启动并将 DOCKER_HOST 指向 podman socket。

## Validation Architecture

> `.planning/config.json` 中 `workflow.nyquist_validation: true`,故包含本节。

### Test Framework
| Property | Value |
|----------|-------|
| Framework(后端) | JUnit Jupiter 6(随 `spring-boot-starter-test`)+ AssertJ + Mockito + MockMvc/Rest Assured |
| Framework(集成) | Testcontainers(`spring-boot-testcontainers` + `:postgresql` + `:junit-jupiter`) |
| Framework(前端) | Vitest(Phase 1 仅骨架);Playwright(E2E 脚手架 + CI 钩子,链路在 Phase 2 才完整) |
| Config file | `pom.xml`(Surefire/Failsafe);`mock-board-ui/vite.config.ts` + `vitest`(骨架) — none yet,见 Wave 0 |
| Quick run command | `mvn -q test`(H2 单测,无需 Docker) |
| Full suite command | `mvn -q verify`(含 Failsafe + Testcontainers-PG IT,需 Docker) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| (成功标准 1) | 应用以 JDK 21 + Boot 4.1 启动、`/actuator/health` 返回 UP | integration(@SpringBootTest + MockMvc) | `mvn -q test -Dtest=HealthCheckTest` | ❌ Wave 0 |
| DATA-01 | Mock 实体写入 H2 文件库、**重启后保留** | integration(H2 file,重启语义) | `mvn -q test -Dtest=PersistenceRestartTest` | ❌ Wave 0 |
| DATA-02 | 经 JPA Repository 读写;Flyway 迁移在 H2 通过;JSON 往返一致 | unit/integration(@DataJpaTest) | `mvn -q test -Dtest=MockEndpointRepositoryH2Test` | ❌ Wave 0 |
| DATA-02 / (成功标准 3) | 同一套 Flyway 迁移在**真实 PostgreSQL** 通过 + JSON 往返 | integration(Testcontainers-PG) | `mvn -q verify -Dit.test=MigrationPostgresIT`(需 Docker) | ❌ Wave 0 |
| DATA-03 / D-04 | 应用以管理面 + 预留分发面双端口启动;`0.0.0.0` 可达 | integration | `mvn -q test -Dtest=DualConnectorStartupTest` | ❌ Wave 0 |
| D-06 | `/api` 错误返回 ProblemDetail(RFC7807);`/v3/api-docs` 可访问 | integration(MockMvc) | `mvn -q test -Dtest=OpenApiAndProblemDetailTest` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `mvn -q test`(H2 单测,秒级,无 Docker 依赖)
- **Per wave merge:** `mvn -q verify`(含 Testcontainers-PG IT;CI 环境有 Docker)
- **Phase gate:** `mvn -q verify` 全绿 + 手动验证"重启保留 / 另一机浏览器访问"后再过 `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `HealthCheckTest` — 覆盖成功标准 1(Actuator health)
- [ ] `PersistenceRestartTest` — 覆盖 DATA-01(文件库重启保留)
- [ ] `MockEndpointRepositoryH2Test` — 覆盖 DATA-02(JPA + H2 + JSON 往返)
- [ ] `MigrationPostgresIT` — 覆盖 DATA-02/成功标准 3(Testcontainers-PG 同套迁移)
- [ ] `DualConnectorStartupTest` — 覆盖 D-04/DATA-03(双端口启动)
- [ ] `OpenApiAndProblemDetailTest` — 覆盖 D-06
- [ ] Maven Failsafe 插件配置(区分 `*Test`/`*IT`)
- [ ] 前端 Vitest 配置 + 1 个冒烟测试;Playwright 脚手架 + CI 钩子(骨架,D-07)
- [ ] 框架安装:start.spring.io 生成 + 加 `springdoc-openapi-starter-webmvc-ui:3.0.x`、Testcontainers、Rest Assured(test)

*(本阶段为绿地工程,所有测试基础设施均需在 Wave 0 建立。)*

## Security Domain

> `.planning/config.json` 中 `security_enforcement: true`、`security_asvs_level: 1`,故包含本节。

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | v1 无用户体系(`updatedBy` 为占位/系统值,D-08);认证属 v2(Deferred) |
| V3 Session Management | no | 无会话(无认证) |
| V4 Access Control | partial | 双连接器物理隔离地基(D-04)为后续"管理面 vs 分发面"访问隔离铺路;Phase 1 仅预留 |
| V5 Input Validation | yes | Jakarta Bean Validation 对管理 API DTO 校验;ProblemDetail 安全错误体(D-06) |
| V6 Cryptography | no | Phase 1 不涉及加密(加密属 Out of Scope) |
| V7 Error Handling & Logging | yes | ProblemDetail 统一错误,**不泄露堆栈/内部路径**;关闭 `server.error.include-stacktrace` |
| V14 Configuration | yes | H2 数据文件路径经环境变量(D-09);默认凭据(H2 sa/空密码)仅限本地;Actuator 仅暴露 health/info |

### Known Threat Patterns for {Spring Boot 4.1 + H2 + JPA}
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| SQL 注入 | Tampering | 全程 JPA/Hibernate 参数化查询,禁拼接 SQL |
| 错误响应泄露内部信息(堆栈/路径) | Information Disclosure | ProblemDetail + `server.error.include-stacktrace=never`/`include-message=never`(生产) |
| Actuator 过度暴露(env/heapdump 等) | Information Disclosure | 仅 `include: health,info`;敏感端点不暴露 |
| H2 控制台 / 默认凭据暴露 | Spoofing / EoP | **禁用 H2 web console**(`spring.h2.console.enabled=false`);文件库不开远程 TCP |
| Mock 分发面将来吞掉管理面(为 Phase 2 预防) | Elevation of Privilege | Phase 1 预留物理端口隔离地基(D-04),Phase 2 落地隔离 |
| 依赖供应链(用错大版本/仿冒包) | Tampering | 用 Spring BOM 管版本;springdoc 锁 v3.0.x;依赖均来自官方 Maven Central 坐标 |

## Sources

### Primary (HIGH confidence)
- github.com/spring-projects/spring-boot — v4.1.0 release(→ Spring Framework 7.0.8、Spring Security 7.1.0);Spring Boot 4.0/4.1 release notes;JSON(Jackson 3 默认)参考文档
- github.com/spring-projects/spring-framework — Spring Framework 7.0 Release Notes(JUnit 4 移除、Jackson 2 弃用、SpringExtension 作用域变更)
- github.com/springdoc/springdoc-openapi — releases v3.0.x + discussion #3156(Boot 4 专用,Boot 3 须用 v2.8.x);兼容矩阵
- Hibernate ORM 6.6 User Guide §JSON mapping — `@JdbcTypeCode(SqlTypes.JSON)`、`hibernate.type.json_format_mapper`
- Spring Boot Howto — Enable Multiple Connectors with Tomcat(`addAdditionalTomcatConnectors`);TomcatServletWebServerFactory API(添加的连接器不应用标准定制器)
- docs.docker.com / Spring Boot Testcontainers docs — `@ServiceConnection` + `@Testcontainers` + `PostgreSQLContainer`
- Oracle GraalVM Container Images(docs.oracle.com / graalvm.org/jdk21)— `container-registry.oracle.com/graalvm/jdk:21`
- 项目内:`.planning/research/STACK.md`、`ARCHITECTURE.md`、`PITFALLS.md`、`FEATURES.md`、`SUMMARY.md`、`CLAUDE.md`、`01-CONTEXT.md`

### Secondary (MEDIUM confidence)
- StackOverflow / 博客:H2 jsonb 不支持 → `CREATE DOMAIN IF NOT EXISTS JSONB AS JSON`(JDBC URL INIT);H2 原生 JSON 双重转义;Flyway 跨库 placeholders
- Vlad Mihalcea / Java Code Geeks:Hibernate 6 JSON 列映射 PG jsonb + `@Column(columnDefinition="jsonb")`

### Tertiary (LOW confidence)
- frontend-maven-plugin 最新版、GraalVM 社区镜像许可细节 — 需 planning 时核对(见 Assumptions A1/A2)

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — Boot 4.1.0 / springdoc v3.0.x / Hibernate JSON / Testcontainers 均经官方源验证
- Architecture: HIGH — 双连接器、存储缝、JSON 聚合根、单 jar 均为标准 Spring 模式 + 官方 howto
- Pitfalls: HIGH — H2↔PG JSON 可移植性、Boot 4 断代、H2 双重转义均有官方/复现来源
- Environment: HIGH(本机已探测;JDK 21 缺失与 Docker 缺失为确定事实)

**Research date:** 2026-06-20
**Valid until:** 2026-07-20(稳定栈,约 30 天;Spring Boot 4.x/springdoc v3.x 仍在演进,锁定前复核小版本)
