# Roadmap: mock-board

## Overview

从持久化地基起步,先用最薄的端到端切片打通「UI 建接口 → 调用 → 返回 → 保存即生效」的核心闭环,再逐层加厚:多维匹配引擎与优先级、多响应分支、模板化动态响应、故障注入,最后补上调用日志与命中归因。每个阶段交付一项用户可观察的能力,始终保持可运行的垂直 MVP。脚本化响应、多协议、认证加密、Webhook 等留待 v1.x / v2。

## Phases

**Phase Numbering:**

- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

- [x] **Phase 1: 持久化地基与工程骨架** - Spring Boot 4.1/JDK21 骨架 + JPA/H2/Flyway 存储抽象,团队共享
- [x] **Phase 2: 端到端最小骨架** - UI 建简单接口 + catch-all 分发 + 静态响应 + 保存即生效
- [x] **Phase 3: 多维匹配引擎与优先级** - method/path/query/header/body 匹配 + 确定性优先级 + 兜底 (completed 2026-06-24)
- [x] **Phase 4: 多响应分支与接口编辑** - 一接口多分支按命中返回 + 状态/头 + 编辑删除 (completed 2026-06-25)
- [x] **Phase 5: 模板化动态响应** - 引用请求变量 + Faker 假数据 + 模板编辑器 (completed 2026-06-30)
- [x] **Phase 6: 故障注入** - 延迟/错误注入,且延迟不阻塞服务线程 (completed 2026-06-30)
- [x] **Phase 7: 调用日志与命中归因** - 异步有界日志 + "为何命中" 检视 (completed 2026-07-01)

## Phase Details

### Phase 1: 持久化地基与工程骨架

**Goal**: 建立 JDK 21 + Spring Boot 4.1 工程骨架与持久化地基,Mock 配置经存储抽象写入 H2 并可被团队共享访问。
**Mode:** mvp
**Depends on**: Nothing (first phase)
**Requirements**: DATA-01, DATA-02, DATA-03
**Success Criteria** (what must be TRUE):

  1. 应用以 JDK 21 + Spring Boot 4.1 启动,Actuator 健康检查可用
  2. Mock 配置实体经 JPA/Repository 写入 H2(文件模式,MODE=PostgreSQL),重启后仍保留
  3. Flyway 迁移可在 H2 与真实 PostgreSQL(Testcontainers)上运行通过
  4. 服务部署后,团队成员可通过浏览器访问同一后端、共享同一套配置

**Plans**: 6 plans
Plans:
**Wave 1**

- [x] 01-01-PLAN.md — 工程脚手架、JDK21 工具链、全栈 application.yml 与 Actuator 健康检查(Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 01-02-PLAN.md — Mock 配置聚合根 + JPA 存储抽象 + Flyway V1(jsonb+种子)+ 持久化读写切片与重启保留(Wave 2)
- [x] 01-03-PLAN.md — 双连接器端口隔离地基 + 0.0.0.0 团队可达(Wave 2)
- [x] 01-06-PLAN.md — 单一可部署 jar + 前端 Vite/React 骨架 + GraalVM Dockerfile(Wave 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 01-04-PLAN.md — ProblemDetail(RFC 7807)+ OpenAPI/Swagger + 错误硬化(Wave 3)
- [x] 01-05-PLAN.md — Flyway 迁移在真实 PostgreSQL(Testcontainers-PG)验证 + CI(Wave 3)

### Phase 2: 端到端最小骨架

**Goal**: 用户能在 UI 新建一个固定 method+path 的接口并配置静态响应体,保存后无需重启即可被调通。
**Mode:** mvp
**Depends on**: Phase 1
**Requirements**: EP-01, EP-04, RESP-04, LIVE-01
**Success Criteria** (what must be TRUE):

  1. 用户在 UI 新建接口(method + path + 静态响应体),并在列表中浏览/搜索
  2. 向该接口发送请求,返回所配置的静态响应体
  3. catch-all 分发面与管理 API/UI 物理隔离,管理面不被 Mock 路径吞掉
  4. 保存后立即生效,无需重启

**Plans**: 7 plans

Plans:
**Wave 1**

- [x] 02-01-PLAN.md — 失败优先的双端口集成测试骨架(RED:RESP-04/LIVE-01/D-03/平面隔离)(Wave 1)
- [x] 02-05-PLAN.md — AntD 安装合法性人工核验闸 + ConfigProvider/App 外壳(Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 02-02-PLAN.md — 路由脊柱:不可变 RoutingTable + AtomicReference + PathNormalizer + MockConfig 加 body/contentType(Wave 2)
- [x] 02-06-PLAN.md — fetch API 客户端 + AntD 列表/前端搜索 + 新建弹窗,保存后刷新列表(Wave 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 02-03-PLAN.md — 端口隔离 catch-all 分发过滤器(命中写体/未命中 404 JSON)(Wave 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 02-04-PLAN.md — 新建 Service:归一化→保存→重建快照(即时生效)+ 409 + 校验(Wave 4)

**Wave 5** *(blocked on Wave 4 + Wave 2 UI completion)*

- [x] 02-07-PLAN.md — Playwright「新建→调用→断言」端到端 + UI-SPEC 人工视觉签收(Wave 5)

**UI hint**: yes

### Phase 3: 多维匹配引擎与优先级

**Goal**: 引擎能按 method、path(精确/路径参数/正则)、query、header、body 多维匹配,并以显式优先级确定性命中;无匹配走可配置兜底。
**Mode:** mvp
**Depends on**: Phase 2
**Requirements**: MATCH-01, MATCH-02, MATCH-03, MATCH-04, MATCH-05, MATCH-06, MATCH-07, LIVE-02
**Success Criteria** (what must be TRUE):

  1. 用户可为接口设置 path(精确 / `/users/{id}` / 正则)、query、header、body(JSON 语义/JSONPath/包含/正则)匹配条件
  2. 多条候选匹配时按显式优先级确定性命中,优先级与平局规则可见且稳定
  3. 无匹配时返回可配置的默认/兜底响应(非堆栈异常)
  4. body 匹配按 JSON 语义处理,正确处理字符集与大体积(有上限,不 OOM)
  5. 配置变更在持续读流量下安全切换(不可变快照,不读到半更新状态)

**Plans**: 8 plans

Plans:
**Wave 1**

- [x] 03-01-PLAN.md — Schema migration + json-path dep + PathPatternClassifier + PathNormalizer decode (Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 03-02-PLAN.md — Matcher chain: PathMatcher + QueryMatcher + HeaderMatcher (Wave 2)
- [x] 03-03-PLAN.md — Body matching pipeline: RequestBodyReader + BodyMatcher (Wave 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 03-04-PLAN.md — MatchScorer + IndexedRoute + RoutingTable upgrade to scored match (Wave 3)
- [x] 03-05-PLAN.md — MockDispatchFilter multidim dispatch + fallback chain + concurrency IT (Wave 3)
- [x] 03-06-PLAN.md — Admin API: global settings CRUD + endpoint pathType + duplicate warning (Wave 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 03-07-PLAN.md — UI: Drawer + Tabs matching editor + endpoint table columns (Wave 4)

**Wave 5** *(blocked on Wave 4 completion)*

- [x] 03-08-PLAN.md — UI: Global settings page + navigation + Playwright E2E (Wave 5)

**UI hint**: yes

### Phase 4: 多响应分支与接口编辑

**Goal**: 一个接口下可配置多个响应分支,按命中分支返回对应状态码/头/体;接口与分支可编辑删除。
**Mode:** mvp
**Depends on**: Phase 3
**Requirements**: EP-02, EP-03, RESP-01, RESP-02, RESP-03
**Success Criteria** (what must be TRUE):

  1. 用户可在一个接口下新增/编辑/删除多个响应分支,每个分支绑定匹配条件
  2. 请求按命中的分支返回对应的状态码、header 与响应体
  3. 用户可编辑与删除已有接口

**Plans**: 8 plans

Plans:
**Wave 1**

- [x] 04-01-PLAN.md — MockConfig responses[] schema + startup migration runner (Wave 1)
- [x] 04-02-PLAN.md — BranchScorer + BranchSelector unit tests (Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 04-03-PLAN.md — IndexedEndpoint + RoutingTable two-stage match + RouteRegistry refactor (Wave 2)
- [x] 04-04-PLAN.md — MockDispatchFilter branch status/headers + BranchDispatchIT (Wave 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 04-05-PLAN.md — PUT/DELETE/PATCH admin API + optimistic lock 409 (Wave 3)
- [x] 04-06-PLAN.md — Response header validation + branch invariants on save (Wave 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 04-07-PLAN.md — EndpointDrawer 960px shell + branch sidebar + branch detail (Wave 4)

**Wave 5** *(blocked on Wave 4 completion)*

- [x] 04-08-PLAN.md — EndpointTable actions + API client + Playwright D-43 E2E (Wave 5)

**UI hint**: yes

### Phase 5: 模板化动态响应

**Goal**: 响应体可用模板引用请求变量并生成假数据,降低动态响应门槛。
**Mode:** mvp
**Depends on**: Phase 4
**Requirements**: DYN-01, DYN-02
**Success Criteria** (what must be TRUE):

  1. 响应体可引用请求变量(path/query/header/body)动态渲染
  2. 模板可调用内置函数与 Faker 生成假数据
  3. UI 提供带语法高亮的模板编辑器,编译后的模板按版本缓存

**Plans**: 4 plans

Plans:

**Wave 1**

- [x] 05-01-PLAN.md — Handlebars pipeline + bodyMode + request helpers (query/header/body/method/path) + dispatch (Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 05-04-PLAN.md — urlParam path capture + PathMatcher extraction + extended dispatch IT (Wave 2)

**Wave 3** *(blocked on Wave 2 completion)*

- [x] 05-02-PLAN.md — Faker + time helpers + render timeout + admin branchId ProblemDetail (Wave 3)

**Wave 4** *(blocked on Wave 3 completion)*

- [x] 05-03-PLAN.md — UI Segmented/Monaco/速查 + Playwright D-46–D-48 E2E (Wave 4)

**UI hint**: yes

### Phase 6: 故障注入

**Goal**: 可为响应配置延迟与错误,且延迟以异步实现,绝不阻塞服务线程。
**Mode:** mvp
**Depends on**: Phase 5
**Requirements**: FAULT-01, FAULT-02, FAULT-03
**Success Criteria** (what must be TRUE):

  1. 用户可为响应配置固定延迟,调用时按延迟返回
  2. 用户可注入自定义错误码/异常响应
  3. 高并发延迟请求下不发生线程/虚拟线程载体饥饿(异步调度 + 隔离线程池)

**Plans**: 3/4 plans executed

Plans:

- [x] 06-01-PLAN.md
- [x] 06-02-PLAN.md
- [x] 06-03-PLAN.md
- [x] 06-04-PLAN.md

**Wave 1**

- [x] 06-01: 异步延迟调度(不阻塞服务线程)+ 隔离 bulkhead 平台线程池

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 06-02: 错误码/异常响应注入 + UI 故障配置

**UI hint**: yes

### Phase 7: 调用日志与命中归因

**Goal**: UI 可查看调用日志、命中的响应分支与原因,日志异步写入且有界。
**Mode:** mvp
**Depends on**: Phase 6
**Requirements**: LOG-01, LOG-02, LOG-03
**Success Criteria** (what must be TRUE):

  1. UI 可查看每次调用的请求记录(分页)
  2. 日志展示本次命中的响应分支及匹配原因("为何命中")
  3. 日志异步写入、有容量上限与保留策略,不影响响应性能

**Plans**: 2/2 plans complete

Plans:

**Wave 1**

- [x] 07-01-PLAN.md — 异步有界日志写入 + 归因 + dispatch 集成 + GET/DELETE /api/logs + 后端测试 (Wave 1)

**Wave 2** *(blocked on Wave 1 completion)*

- [x] 07-02-PLAN.md — CallLogsPage + 导航 + 过滤 + 行展开归因 + EndpointTable 深链 + E2E (Wave 2)

**UI hint**: yes

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 5 → 6 → 7

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. 持久化地基与工程骨架 | 6/6 | Complete | 2026-06-22 |
| 2. 端到端最小骨架 | 7/7 | Complete | 2026-06-23 |
| 3. 多维匹配引擎与优先级 | 8/8 | Complete    | 2026-06-24 |
| 4. 多响应分支与接口编辑 | 8/8 | Complete    | 2026-06-25 |
| 5. 模板化动态响应 | 4/4 | Complete    | 2026-06-30 |
| 6. 故障注入 | 4/4 | Complete    | 2026-06-30 |
| 7. 调用日志与命中归因 | 2/2 | Complete    | 2026-07-01 |
