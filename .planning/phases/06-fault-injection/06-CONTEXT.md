# Phase 6: 故障注入 - Context

**Gathered:** 2026-06-30
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 4/5「多分支 + 静态/模板响应」之上，为每个响应分支增加 **固定延迟（FAULT-01）** 与 **基于现有 status/body/headers 的错误响应（FAULT-02）**；延迟通过 **异步调度 + 隔离平台线程池 bulkhead** 实现，**绝不阻塞** Tomcat/虚拟线程载体（FAULT-03）。管理 UI 在分支响应区配置 `delayMs`；错误响应不新增独立故障模式，用户通过 status/body 表达。

**不在本阶段：** FAULT-04（连接重置、超时断连、畸形/空响应体）、随机/区间延迟、全局兜底链延迟、独立 fault 嵌套对象、池参数 UI 配置、调用日志与饱和事件 UI（Phase 7）、GraalJS 脚本。

</domain>

<decisions>
## Implementation Decisions

### 延迟管线与时序
- **D-01:** Dispatch 顺序：**分支命中 → 延迟等待 → 渲染模板/取静态体 → 写响应**（延迟在渲染**之前**，模拟整段处理慢；`{{now}}` 等反映等待结束后的时刻）。
- **D-02:** 延迟从 **分支选定之后**起算；**不含**请求体读取时间（body 读完、匹配完成后才开始）。
- **D-03:** 延迟仅作用于 **命中该分支的正常响应路径**；全局兜底链（catchall → 全局设置 → D-03 404）**不**配置延迟。
- **D-04:** 无延迟：`responses[].delayMs` **省略或 null**（不设显式 `0` 语义）。
- **D-05:** `bodyMode=template` 且渲染失败：**先完成延迟，再渲染**；失败仍 **HTTP 500** + `{"error":"template render failed","message":"..."}`（延续 Phase 5 D-34）。
- **D-06:** 延迟等待或排队期间 **客户端断开** → **取消**后续渲染/发送（释放槽位/队列项）。

### 错误响应（FAULT-02）
- **D-07:** **不新增**独立「故障模式」或 `fault*` 字段；**复用** Phase 4 的 `statusCode` / `body` / `headers` / `contentType`。
- **D-08:** FAULT-02 能力 = 用户将分支配成 **4xx/5xx + 可选 body**；**无单独「故障」Tag**，列表/侧栏继续仅显示 **status Tag**。
- **D-09:** 错误响应 **body 可选**（204/空体合法，延续 Phase 4 D-22）。
- **D-10:** 错误响应 **继承分支 `bodyMode`**（可为 template 或 static）；**headers / contentType** 与正常响应同一套字段。
- **D-11:** **Reason-Phrase** 由容器自动生成，用户不可配（延续 Phase 4 D-20）。
- **D-12:** 本阶段「异常响应」**仅限 HTTP 层**写回 status/body/headers；**不**模拟 TCP reset/断连（留 FAULT-04）。
- **D-13:** `enabled=false` 的分支 **不**执行延迟也不返回该分支响应（走兜底链）。

### 延迟与错误叠加
- **D-14:** **允许叠加**：同一分支可同时 `delayMs` + 任意 `statusCode`/body（含 4xx/5xx、204）。
- **D-15:** 延迟 + 非 2xx **不**做 UI 软提示。
- **D-16:** **默认分支**也可配置 `delayMs` 与错误 status。
- **D-17:** 每分支 **仅一个** `delayMs` 整数（FAULT-01 固定延迟；随机延迟不在本阶段）。
- **D-18:** **复制分支**时 **继承** `delayMs`（与 status/body 一致）。

### 数据模型与 API
- **D-19:** 字段 **`responses[].delayMs`**（`Integer`，与 `statusCode` 同级）；校验 **1–60_000** ms。
- **D-20:** API：无延迟时 PUT **可省略或 null**；GET **省略字段或 null**（不强制始终返回 `delayMs: null`）。
- **D-21:** Bean Validation + 前端保存：**非法值阻止保存** + 字段级错误（不静默钳制）。
- **D-22:** `delayMs` 随 POST/PUT 整包提交；OpenAPI 文档化类型、范围与示例。

### 延迟 UI
- **D-23:** 控件位于分支 **「响应」区**（与 `statusCode` 同组，status 上方或下方）。
- **D-24:** **数字输入框（毫秒）** + 快捷预设 **500 / 1000 / 3000**；提供 **「清除延迟」**（或预设「无」）一键清空为 null。
- **D-25:** 字段标签 **「响应延迟 (ms)」**。
- **D-26:** 分支侧栏：有 `delayMs` 时显示 **「延迟 Nms」Tag**（与 status/默认/模板 Tag 并列）。

### 异步调度与饱和（FAULT-03）
- **D-27:** 延迟在 **隔离的平台线程池**（bulkhead）上异步调度；**禁止**在虚拟线程/请求线程上 `Thread.sleep`。
- **D-28:** 池大小与有界队列深度 **仅 `application.yml` 服务端配置**（MVP 不暴露 UI）。
- **D-29:** 有空闲槽位 → 调度延迟；槽位满 → **进入有界队列等待**。
- **D-30:** **队列也满** → 立即 **HTTP 503**，固定 JSON `{"error":"delay pool saturated","message":"..."}`（扁平风格，与 mock 平面 404/500 一致）；**覆盖**分支配置的 status/body；**不**执行模板渲染。
- **D-31:** 排队等待期间客户端断开 → **取消**队列项/任务（同 D-06）。
- **D-32:** 饱和事件本阶段 **不强制 UI**；可选 Actuator 指标留后续。

### 即时生效与错误 JSON 形态
- **D-33:** `delayMs` 保存后 **`registry.rebuild()` 立即生效**（与 status/body 相同，LIVE-01）。
- **D-34:** 引擎生成的错误 JSON 统一 **扁平 `error` 键** 风格：`404 no mock matched`、`500 template render failed`、`503 delay pool saturated` 结构一致（可选 `message` 等补充字段）。

### 验收与自动化测试（硬性门槛）
- **D-35:** Phase 6 **不得标记完成**，除非下列命令在本机 **全部 exit 0（全绿）**：
  1. `mvn test` — 后端单元（Surefire）
  2. `mvn verify` — 后端单元 + 集成（Surefire + Failsafe `*IT.java`）
  3. `cd mock-board-ui && npm test` — 前端 Vitest + RTL
  4. `cd mock-board-ui && npm run test:e2e` — Playwright `@playwright/test`
  5. `scripts/phase06-smoke-playwright-cli.ps1`（Windows）/ `scripts/phase06-smoke-playwright-cli.sh`（Unix）— **playwright-cli** 冒烟脚本（与 E2E 同旅程、可独立复现）
- **D-36:** 遵循 `.cursor/rules/automated-testing.mdc` 与 `CONVENTIONS.md`：**本阶段新增行为同 PR 交付测试**，禁止「先实现后补测」收尾。
- **D-37（后端单元）** 至少覆盖：
  - `delayMs` Bean Validation（1–60000、null 合法）
  - `DelayScheduler`（或等价）调度/取消/不阻塞调用线程（mock 或 Awaitility）
  - 饱和路径返回 503 JSON 形态（可 `@SpringBootTest` 小池配置或纯单元）
- **D-38（后端 IT / Failsafe）** 新增或扩展 `*IT.java`，至少覆盖：
  - **FAULT-01:** mock 面 `delayMs=500` → 端到端耗时 ≥ 阈值（容差计入 CI 抖动）
  - **FAULT-02:** 分支 `statusCode=500` + body → mock 面断言 status/body
  - **D-14 叠加:** 同分支 `delayMs` + `500` → 先延迟再 500
  - **FAULT-03:** 高并发延迟请求（如 50+ 并发 `@Delay(500)`）**不**导致全局超时/死锁；可用 test `application.yml` 缩小池以测 **503 饱和**
  - **LIVE-01:** 更新 `delayMs` 后无需重启即可在下一次请求生效
  - **D-05:** template 分支延迟后渲染失败仍为 500（非 200）
- **D-39（前端 Vitest）** 扩展 `EndpointDrawer.test.tsx`（及必要时拆分组件测），至少覆盖：
  - 延迟输入、预设 500/1000/3000、「清除延迟」→ payload `delayMs` null/省略
  - 非法值阻止保存 + 字段错误
  - 侧栏 **「延迟 Nms」** Tag 显示/隐藏
  - 复制分支继承 `delayMs`
- **D-40（Playwright E2E）** 新增 `mock-board-ui/e2e/faults.spec.ts`（复用 `e2e/helpers/endpoint.ts`），至少：
  - UI 配置延迟 → `request` 调 mock 端口断言耗时与 body
  - UI 配置 status=500 + body → 断言 mock 响应
  - UI 配置延迟 + 500 叠加
  - 保存后列表/编辑回显 `delayMs`（回归 Phase 5 编辑链路）
- **D-41（playwright-cli）** `scripts/phase06-smoke-playwright-cli.*` 必须：
  - 假定 `scripts/start-dev.ps1` / `.sh` 已启动栈（或脚本内检测 `18080/18081/15173`）
  - 用 **playwright-cli** 走通与 D-40 等价的 **≥3 条** UI 旅程（创建/编辑接口、设延迟或 500、保存）
  - 以 **exit code** 表示成败，供 CI/本地一键验收
- **D-42:** `/gsd-verify-work 6` 的 UAT 清单 **不得**依赖纯人工点击；人工仅签 UI-SPEC **纯视觉**项（本阶段若有）。行为验收以 D-35 全绿为准。
- **D-43:** Phase 6 执行期维护 `06-VALIDATION.md`（对齐 Phase 5 格式）：每条需求/决策映射 **Test Type + Automated Command + File Exists**。

### Claude's Discretion
- bulkhead 线程池默认 core/max、队列容量具体数值（须满足 FAULT-03 验收：高并发延迟不载体饥饿）。
- 延迟调度实现细节（`ScheduledExecutorService` vs `CompletableFuture.delayedExecutor` 等）与 `MockDispatchFilter` 异步写回方式。
- IT/E2E 耗时断言的具体毫秒阈值与并发数（须稳定通过 CI，可略宽松）。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — FAULT-01/02/03（v1）；FAULT-04 deferred v2
- `.planning/ROADMAP.md` — Phase 6 goal、06-01/06-02 plan hints、success criteria
- `.planning/PROJECT.md` — 核心价值链（配置延迟/错误、保存即生效）
- `.planning/STATE.md` — Phase 6 虚拟线程延迟须异步（blocker note）

### Prior phase context (branch model & dispatch)
- `.planning/phases/04-multi-response-branches/04-CONTEXT.md` — `responses[]`、`statusCode`/headers、默认分支、enabled 双层
- `.planning/phases/05-template-dynamic-response/05-CONTEXT.md` — `bodyMode`、模板渲染管线、500 错误 JSON、dispatch 命中后写响应

### Testing & conventions
- `.cursor/rules/automated-testing.mdc` — 新功能必须同变更交付自动化测试
- `CONVENTIONS.md` — 分层测试工具与 Definition of Done
- `.planning/phases/05-template-dynamic-response/05-VALIDATION.md` — Phase 验证策略模板（本阶段写 `06-VALIDATION.md`）
- `mock-board-ui/playwright.config.ts` — E2E 端口与 webServer
- `mock-board-ui/e2e/helpers/endpoint.ts` — Drawer/保存/mock 平面 helper

### Runtime configuration
- `src/main/resources/application.yml` — `spring.threads.virtual.enabled: true`（JDK 21 虚拟线程）

### Implementation touchpoints
- `src/main/java/com/mockboard/domain/MockConfig.java` — `ResponseBranch` 扩展 `delayMs`
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — 同步写响应；本阶段改为异步延迟路径
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 索引分支字段、`rebuild()` 即时生效
- `mock-board-ui/src/components/EndpointDrawer.tsx` — 分支响应区 UI、`delayMs` 表单与侧栏 Tag

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`MockConfig.ResponseBranch`**: 已有 `statusCode`/`body`/`headers`/`contentType`/`bodyMode`；本阶段追加可空 `delayMs`。
- **`MockDispatchFilter`**: 命中后 `resolveResponseBody` → `writeResponse`；延迟应插入在 `resolveResponseBody` 之前，且整体异步不阻塞 filter 线程。
- **`EndpointDrawer`**: 分支侧栏 Tag 模式（status/默认/模板）；可并列「延迟 Nms」Tag；响应区已有 status 预设快捷按钮模式可复用为延迟预设。
- **`RouteRegistry` / `IndexedBranch`**: 索引时需携带 `delayMs` 供 dispatch 读取。
- **`TemplateRenderService`**: 渲染仍在延迟之后调用；饱和 503 路径跳过渲染。

### Established Patterns
- Mock 平面错误 JSON：**扁平 `error` 字符串键**（404/500 已存在），503 饱和沿用。
- 分支字段校验：**Bean Validation on save** + UI 字段级报错（Phase 4/5）。
- 配置变更：**保存后 `registry.rebuild()`** 即时生效（LIVE-02 不可变快照）。

### Integration Points
- JSON document `mock_endpoint.config` 内 `responses[].delayMs`（Flyway 无需迁移，D-02 向前兼容 `@JsonIgnoreProperties`）。
- Admin API DTO/OpenAPI 与 `EndpointDrawer` `buildBranchPayload` / `branchToForm` 映射。
- 新增 `DelayScheduler`（或等价）Spring bean：平台线程池 + 有界队列 + 饱和 503。

</code_context>

<specifics>
## Specific Ideas

- 用户明确选择 **延迟在渲染前**，以模拟「慢接口整段处理」而非「慢传输」。
- 错误注入 **零新概念**：配 500 + JSON 即故障，UI 不强行营销「故障模式」。
- 饱和时 **503 快速失败**，不浪费模板编译/渲染资源。
- **验收测试（2026-06-30 补充）：** 单元 + IT + Vitest + Playwright + playwright-cli 脚本 **全部全绿** 方可结项。

</specifics>

<deferred>
## Deferred Ideas

- **FAULT-04** — 超时断连、连接重置、畸形/空响应体（REQUIREMENTS v2）
- **随机/区间延迟** — `delayMin`/`delayMax` 或 jitter
- **全局兜底 / catchall 延迟**
- **嵌套 `fault{}` 对象** — 用户选择扁平 `delayMs` + 复用 status/body
- **bulkhead 池参数 UI** — 仅 application.yml
- **延迟/饱和 Actuator 指标与 Phase 7 日志联动**

</deferred>

---

*Phase: 6-故障注入*
*Context gathered: 2026-06-30*
