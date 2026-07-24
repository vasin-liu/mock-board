# Walking Skeleton — mock-board(第三方接口模拟与响应服务)

**Phase:** 1
**Generated:** 2026-06-20

## Capability Proven End-to-End

> 最薄的、可观察的端到端能力,贯穿"启动 → 迁移 → 持久化读写 → 重启保留 → 团队可达"全栈。

一名团队成员在浏览器/HTTP 客户端访问运行中的 mock-board(JDK 21 + Spring Boot 4.1,`0.0.0.0:8080`),`GET /actuator/health` 返回 `UP`;`GET /api/endpoints` 返回 Flyway 种入 H2 文件库的示例 Mock(`GET /hello`);`POST /api/endpoints` 写入一条新配置(其复杂结构存入 `jsonb` 文档列),**重启进程后该数据仍在**。同一套 Flyway 迁移在真实 PostgreSQL(Testcontainers)上也跑通。

这条切片**不交付任何 Mock 业务能力**(匹配引擎、catch-all 分发、UI 建接口闭环均属 Phase 2+),只证明"地基浇筑完成":可启动、可持久化、可移植、可共享。

## Architectural Decisions

| Decision | Choice | Rationale |
|---|---|---|
| 语言/运行时 | JDK 21(本机 GraalVM-for-JDK 21.0.11+9.1 @ `E:\Home\vasin.GENSOKYO\sdk\graalvm-jdk-21.0.11+9.1`,符合 D-10;Zulu 21.0.9 回退) | 用户指定 LTS;虚拟线程;本地经进程级 JAVA_HOME + toolchains 指向 GraalVM 目录(不改全局);GraalVM 兼作镜像基底与 v1.x 脚本引擎 |
| 框架 | Spring Boot 4.1.0 + Spring MVC(servlet,非 WebFlux) | 当前 GA;Mock 匹配/模板/脚本天然阻塞,MVC + 虚拟线程足矣 |
| 构建 | Maven 3.9.x + Spring Boot BOM;Monorepo 单 jar(D-03) | 前端产物入 `static/`,单命令可重现构建,部署最简 |
| 数据层 | Spring Data JPA(Hibernate ORM 7.1)作为存储缝(DATA-02) | 所有 DB 访问只经 Repository,屏蔽 H2↔PG 方言 |
| Schema 所有权 | Flyway 拥有 schema,`hibernate.ddl-auto=validate`(D-05) | 版本化、跨库、防漂移;Hibernate 只校验不建表 |
| 配置存储模型 | JSON 文档列 `jsonb` + `@JdbcTypeCode(SqlTypes.JSON)` 映射结构化 record(D-01/D-02) | 复杂可演进结构入 JSON,顶层留稳定可检索字段;后续阶段加字段免迁移 |
| 嵌入式库 | H2 2.3.x 文件模式 `MODE=PostgreSQL` + `INIT=CREATE DOMAIN JSONB AS JSON`(D-09) | 免安装、落盘持久;`jsonb` 单套迁移脚本跨 H2/PG |
| 可移植性闸门 | Testcontainers-PostgreSQL `@ServiceConnection` CI(D-05) | 同一套迁移在真实 PG 上验证,H2 绿色不作唯一闸门 |
| 端口隔离地基 | 双连接器:管理面 `server.port=8080`,预留分发面 `mock.port=8081`(D-04) | Phase 1 只预留干净挂载点,Phase 2 catch-all 不返工、管理面不被吞 |
| 管理 API 风格 | `/api` 前缀 + ProblemDetail(RFC 7807)+ springdoc-openapi v3.0.x(D-06) | Spring 原生错误体 + 控制器自动生成文档 |
| 审计/并发 | `@Version` 乐观锁 + `createdAt`/`updatedAt`/`updatedBy`(D-08) | 为 LIVE-02 快照版本与团队并发编辑铺路;`updatedBy` 暂存系统占位值 |
| 测试栈 | JUnit Jupiter 6 + MockMvc/Rest Assured;前端 Vitest + Playwright 脚手架(D-07) | E2E 链路在 Phase 2 完整,Phase 1 先搭框架与 CI 钩子 |
| 部署目标 | 单一 fat jar + GraalVM-for-JDK-21 多阶段 Dockerfile,`0.0.0.0` 绑定(D-03/D-10/DATA-03) | 一个 jar / 一条命令 / 一处部署,团队浏览器共享同一后端与配置 |
| 目录布局 | `com.mockboard` 下 `config/`、`admin/`、`domain/`、`repository/`;`mock-board-ui/` 前端独立(D-11) | 与 ARCHITECTURE.md 项目结构一致;`engine/`/`dispatch/` 留待 Phase 2+ |

## Stack Touched in Phase 1

- [x] 项目脚手架(Maven、Spring Boot 4.1、JDK 21、构建、lint、test runner)— 01-01 / 01-06
- [x] 路由 — 至少一条真实路由(`/api/endpoints` 管理 API + `/actuator/health`)— 01-01 / 01-02
- [x] 数据库 — 至少一次真实读 **与** 一次真实写(JPA + Flyway + JSON 列往返,重启保留)— 01-02
- [x] UI — 至少一处可交互元素接通 API(Phase 1 仅前端构建链 + 骨架页;真实建接口 UI 在 Phase 2)— 01-06
- [x] 部署 — dev 环境可运行 + 文档化全栈本地运行命令(`./build.ps1 spring-boot:run` / 单 jar / Podman 镜像)— 01-01 / 01-06

## Out of Scope (Deferred to Later Slices)

> 不属于本骨架。明确列出以防后续阶段重新争论 Phase 1 的最小化边界。

- 匹配引擎(method/path/query/header/body 多维匹配、优先级、兜底)— Phase 3
- catch-all 分发面实现(第二连接器上挂路由)— Phase 2(Phase 1 仅"预留连接器")
- UI 新建/编辑/删除接口的真实业务界面与"配置即生效"闭环 — Phase 2+
- 多响应分支、状态码/头配置 — Phase 4
- 模板化(Handlebars + Faker)与脚本化(GraalJS 沙箱)动态响应 — Phase 5 / v1.x
- 故障注入(异步延迟 / 错误码)— Phase 6
- 调用日志与命中归因 — Phase 7
- 用户体系 / 认证(`updatedBy` 真实来源)— v2
- PostgreSQL 正式切换(抽象层与 CI 已就绪,切换本身按需)— v1.x(DATA-04)
- GraalVM native-image(需 JDK 25 + 反射 hints,超出本阶段;Phase 1 仅 GraalVM JVM 运行时)

## Subsequent Slice Plan

后续阶段在本骨架之上各加一条垂直切片,不改动上述架构决策:

- Phase 2: 用户在 UI 新建固定 method+path 接口 + catch-all 分发 + 静态响应,保存即生效
- Phase 3: 多维匹配引擎与确定性优先级 + 可配置兜底 + 并发安全快照切换
- Phase 4: 一接口多响应分支(状态码/头/体)+ 接口/分支编辑删除
- Phase 5: 模板化动态响应(请求变量 + Faker + Monaco 编辑器)
- Phase 6: 故障注入(异步延迟不阻塞服务线程 + 错误码注入)
- Phase 7: 异步有界调用日志 + "为何命中" 归因检视
