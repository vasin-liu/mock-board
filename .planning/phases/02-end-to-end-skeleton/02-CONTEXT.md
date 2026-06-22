# Phase 2: 端到端最小骨架 - Context

**Gathered:** 2026-06-22
**Status:** Ready for planning

<domain>
## Phase Boundary

打通"配置即生效"最小闭环:用户在管理 UI 新建一个**固定 method + 固定 path** 的接口并配置**静态响应体**,保存后**无需重启**,即可在 Mock 分发面(独立端口 `mock.port`)发请求命中并取回所配置的响应体。覆盖需求 EP-01(UI 新建)、EP-04(列表浏览/搜索)、RESP-04(静态响应体)、LIVE-01(保存即生效)。

**不在本阶段:**
- 多维匹配(query/header/body、路径参数/正则、优先级与确定性排序)——Phase 3(MATCH-01..07、LIVE-02)
- 可配置兜底响应(MATCH-07)——Phase 3
- 多响应分支、状态码/header 配置、编辑/删除接口——Phase 4(EP-02/03、RESP-01/02/03)
- 模板/Faker/Monaco 编辑器——Phase 5(DYN-01/02)
- 故障注入、调用日志——Phase 6/7
- 跨实例配置同步(version poll / LISTEN-NOTIFY)——Phase 3 起按需

本阶段只做"一个 method+path → 一个静态响应体"的最短可调通链路,并落定 catch-all 分发器 + 不可变路由快照这两块后续阶段复用的脊柱。

</domain>

<decisions>
## Implementation Decisions

### 静态响应配置粒度
- **D-01:** Phase 2 静态响应让用户配置 **响应体 + Content-Type**(以满足 RESP-04 的 JSON/text/XML/HTML 区分);**HTTP 状态码固定 200**。RESP-02(状态码)与 RESP-03(响应 header)留 Phase 4。
- **D-02:** 这些字段进入 `MockConfig`(JSON 列,见 Phase 1 D-01),后续阶段追加状态码/header/多分支字段属无痛演进,无需提前拉入。

### 未命中分发响应(Phase 2 占位)
- **D-03:** Mock 面未命中时返回**固定 404 + 简洁 JSON**(含 `method`、`path` 提示,例如 `{"error":"no mock matched","method":"GET","path":"/foo"}`)。**刻意不复用管理面的 ProblemDetail**——Mock 分发面是数据模拟面,响应应像被模拟的真实接口,不套用管理 API 的 RFC 7807 契约。
- **D-04:** Phase 3 的 MATCH-07 会把此固定 404 替换为**可配置兜底响应**;Phase 2 的固定 404 是临时占位,不写死成对外契约。

### 管理 UI 范围与技术取向
- **D-05:** 引入 **Ant Design** 作为组件库(架构研究已选型)。表单/表格/搜索框开箱即用,后续匹配条件编辑器、多分支管理、日志表格等 UI 阶段持续受益。Phase 1 已是 Vite + React 19 + TS 骨架,本阶段在其上加 AntD。
- **D-06:** **单页**布局:接口列表(AntD Table)+ 新建表单/弹窗(AntD Form/Modal)。**搜索走前端过滤**(EP-04;Phase 2 数据量小,即时筛选体验最佳,无需后端 query 参数)。
- **D-07:** 响应体编辑用**普通 textarea**(AntD `Input.TextArea`)。Monaco 高亮编辑器留 Phase 5(DYN 模板),Phase 2 不引入。

### 即时生效实现深度
- **D-08:** Phase 2 即建**不可变 `RoutingTable` + `AtomicReference<RoutingTable>`** 骨架(架构 Pattern 2 脊柱)。保存(新建)成功后,由管理面**触发重建整张快照**并原子发布;Mock 面 dispatch 走**无锁读** `routingRef.get()`。Phase 3 直接在该快照之上叠加多维匹配/优先级,不返工 dispatch 读路径。
- **D-09:** **跨实例**变更感知(version poll / LISTEN-NOTIFY,LIVE-02)**不在 Phase 2**;本阶段单实例内"写后重建快照"即可满足 LIVE-01。快照重建在写路径同步完成,读路径永不阻塞。

### 分发匹配语义(Phase 2)
- **D-10:** catch-all 仅做**精确 method + 精确 path** 匹配;**忽略 query string**(query 匹配 MATCH-03 在 Phase 3)。
- **D-11:** path **归一化**:强制前导 `/`、**忽略尾部 `/`**、**大小写敏感**。归一化规则同时应用于「存储入库的 path」与「dispatch 入站请求的 path」,确保两端一致。

### 唯一约束与冲突
- **D-12:** **保留 Phase 1 的 `UNIQUE(method, path)`**:Phase 2 一个 method+path 对应一条 mock。重复创建返回明确的 **409 冲突**(管理面,ProblemDetail)。Phase 3 引入多维匹配 + 显式优先级时,再放开为"同 method+path 多候选 + 优先级裁决"。

### Claude's Discretion
- catch-all 的具体落地形态(Servlet `Filter` vs `RouterFunction` vs 专用 `DispatcherServlet`,挂到 `mock.port` 连接器的具体绑定方式)、`RoutingTable` 的内部索引结构(Phase 2 可简单 Map<method+path, branch>)、快照重建的触发线路(Service 事件 / `ApplicationEventPublisher` / 直接调用)、404 JSON 的精确字段集、AntD 主题/版本与按需加载、前端搜索的匹配字段(method/path/描述)等技术细节,由 research/planning 决定,遵循上述决策约束。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 核心价值"配置即生效"、约束(JDK21/Spring Boot 4.x、自研引擎、H2→PG)、关键决策
- `.planning/REQUIREMENTS.md` — EP-01 / EP-04 / RESP-04 / LIVE-01 定义及 v1 范围边界
- `.planning/ROADMAP.md` §Phase 2 — 目标、四条成功标准、计划草图(02-01/02/03)

### 研究产出
- `.planning/research/ARCHITECTURE.md` — **两平面隔离(控制面/分发面)、catch-all 单一分发器、不可变快照路由(AtomicReference, Pattern 2)、反模式(竞争性 `@RequestMapping("/**")`、活动路由表原地修改)**;本阶段 D-08/D-10 直接落地这些模式
- `.planning/research/PITFALLS.md` — catch-all 吞掉管理 API、H2↔PG 可移植性、双端口隔离防护
- `.planning/research/STACK.md` — React 19 / Vite / AntD 选型(D-05 依据)、H2 MODE=PostgreSQL
- `.planning/research/FEATURES.md` — MVP 定义背景

### 前序阶段决策
- `.planning/phases/01-persistence-foundation/01-CONTEXT.md` — JSON 列模型(D-01/02)、双连接器(D-04)、管理 API 风格(ProblemDetail/OpenAPI, D-06)、审计/版本字段(D-08)——本阶段在其上构建

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `com.mockboard.domain.MockEndpoint`(JPA 聚合根):`method`/`path`/`priority`/`enabled`/`config`(jsonb→`MockConfig`)/`@Version`/审计字段已就位——Phase 2 在 `MockConfig` record 上追加 `body` 与 `contentType`(D-01)。
- `com.mockboard.domain.MockConfig`(record,当前仅 `description`):静态响应字段(`body`、`contentType`)在此扩展。
- `com.mockboard.repository.MockEndpointRepository`:`findByMethodAndPath`、`findByEnabledTrue` 已存在——`findByEnabledTrue` 直接用于构建初始 `RoutingTable` 快照(D-08)。
- `com.mockboard.admin.MockEndpointController`:`GET /api/endpoints`(列表)、`GET /{id}`、`POST`(新建)已存在——Phase 2 在 POST 成功后触发快照重建(D-08),并把静态响应字段纳入请求/响应 DTO。
- `com.mockboard.admin.GlobalExceptionHandler`(ProblemDetail):新增唯一约束冲突 → 409 映射(D-12)。
- `mock-board-ui`(Vite + React 19 + TS):加 AntD,实现列表 + 新建单页(D-05/06/07)。

### Established Patterns
- **存储抽象 seam**:所有 DB 访问经 JPA Repository——Phase 2 新增的快照构建只读 Repository,不绕过。
- **管理面错误契约** = ProblemDetail(RFC 7807);**分发面**刻意不复用(D-03)——两平面错误风格分离。
- **JSON 列承载可变结构**(Phase 1 D-01/02):静态响应配置进 `MockConfig`,演进无 schema 迁移痛点。

### Integration Points
- **`config.DualConnectorConfig`**:Phase 1 已在 `mock.port`(默认 8081)预留**零路由**的第二 Tomcat 连接器——Phase 2 的 catch-all 分发器正挂在此连接器上(架构两平面隔离的落地点)。
- **管理面 POST 新建 → 触发快照重建 → `AtomicReference.set` → 下一个 Mock 请求即见新配置**:这条线是 LIVE-01"保存即生效"的实现主干(D-08)。
- **`RoutingTable` + `AtomicReference`** 是 Phase 3 多维匹配/优先级、Phase 4 多分支、LIVE-02 并发安全切换的共同挂载点。

</code_context>

<specifics>
## Specific Ideas

- 用户全选五个灰区且偏好稳健的"架构脊柱先到位"取向:即时生效选择**现在就建不可变快照骨架**(D-08)而非每请求查库,明确接受小成本换取 Phase 3 不返工。
- 分发面响应"要像被模拟的真实接口"——故未命中走简洁 JSON 404 而非管理契约 ProblemDetail(D-03)。
- UI 取向务实:用成熟组件库(AntD)铺路后续所有 UI 阶段,但响应体编辑器克制在 textarea,把 Monaco 留到真正需要的模板阶段(D-05/07)。

</specifics>

<deferred>
## Deferred Ideas

- **可配置兜底响应**(替换 D-03 的固定 404)——Phase 3,MATCH-07。
- **多维匹配 + 路径参数/正则 + 优先级**,以及随之放开 `UNIQUE(method,path)`——Phase 3,MATCH-01..06。
- **响应状态码 / header 配置、多响应分支、接口编辑/删除**——Phase 4,EP-02/03、RESP-01/02/03。
- **Monaco 高亮编辑器、模板/Faker**——Phase 5,DYN-01/02。
- **跨实例配置同步(version poll / LISTEN-NOTIFY)与并发安全切换**——Phase 3,LIVE-02(Phase 2 已用 AtomicReference 打好单实例基础)。

None beyond the above — discussion stayed within phase scope.

</deferred>

---

*Phase: 2-端到端最小骨架*
*Context gathered: 2026-06-22*
