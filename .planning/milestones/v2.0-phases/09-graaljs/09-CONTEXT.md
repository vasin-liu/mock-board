# Phase 9: GraalJS 脚本化响应 - Context

**Gathered:** 2026-07-07
**Status:** Ready for planning

<domain>
## Phase Boundary

在 v1.0「静态 / Handlebars 模板」响应体之上，新增**分支级脚本模式**：用户用沙箱 JavaScript 编写返回逻辑（status、headers、body）；引擎在 GraalJS 沙箱中执行（无 FS/网络/主机反射、超时终止）；失败返回可诊断错误且记入调用日志；UI 提供 Monaco JS 编辑并与模板模式清晰切换。

覆盖需求：**DYN-03**（脚本模式）、**DYN-04**（沙箱+超时）、**DYN-05**（请求上下文）、**DYN-06**（失败可诊断+日志）、**DYN-07**（Monaco+模式切换）。

**不在本阶段：** 扩展故障注入（Phase 10）、配置导入导出（Phase 11）、OpenAPI 导入（Phase 12）、脚本 `async`/Promise、保存时 dry-run 试运行、per-branch 超时 UI 配置、端点编辑页「试跑脚本」按钮、响应 Header/状态码的模板化（仍为模板/static 专属）。

</domain>

<decisions>
## Implementation Decisions

### 脚本返回契约
- **D-01:** 主契约为 **`return { status, headers, body }`**；未提供的字段用分支静态配置兜底（status → 分支 `statusCode`，headers 与分支静态合并）。
- **D-02:** `body` 支持 **string 或 object**；object 时按 Content-Type 序列化，默认 `application/json`。
- **D-03:** **headers 合并**：分支静态 headers 为基底，脚本返回 headers **覆盖同名项**（脚本优先）。
- **D-04:** **Content-Type**：脚本 header 中的 Content-Type 优先；未设时 object body → `application/json`，再兜底分支静态 Content-Type。
- **D-05:** `body` 为 `null`/`undefined` → **空响应体**（0 字节）。
- **D-06:** **原始值 return**（`return "hello"` / `return 42`）→ 当作 **body only**；status/headers 走兜底规则。对象 return 走完整契约。
- **D-07:** **v2.0 不支持 `async`/Promise** — 脚本必须同步 return；文档明确说明。

### 请求上下文 API
- **D-08:** 暴露结构化只读 **`request` 对象**：`method`、`path`、`query`、`headers`、`body`、`bodyRaw`、`urlParams`、`match`；对象 **深冻结**。
- **D-09:** **`request.body`**：Content-Type 可解析为 JSON 时为解析后对象；始终提供 **`request.bodyRaw`** 原始字符串。
- **D-10:** **`request.urlParams`**：解码后的命名字段 map（对齐模板 `urlParam`）；正则/Ant 通配 path 不捕获。
- **D-11:** **query 同名多值**：取**第一个**（对齐模板 `queryParam`）。
- **D-12:** **body 超限**（与匹配侧相同上限）：`body`/`bodyRaw` 为空，设 **`request.bodyTruncated=true`**。
- **D-13:** **`request.header('Name')`** 大小写不敏感查找（对齐模板 `{{header}}`）。
- **D-14:** **`request.match` 扩展对象**：含 endpointId、branchId、endpointVersion 及**命中的 query/header/body 规则摘要**（便于调试脚本）。

### 脚本失败表现
- **D-15:** 调用方：**HTTP 500** + JSON `{"error":"script execution failed","message":"..."}`（对齐模板 `template render failed` 形态）。
- **D-16:** **超时**与脚本异常同一 500 JSON 形态，`message` 标明 timeout（非 504）。
- **D-17:** 日志字段：**泛化 `dynamicRenderFailed` + `failureKind: template|script`**（替代仅 `templateRenderFailed`）；需迁移/扩展 `RequestLog`、API DTO、调用日志 UI。
- **D-18:** **调用日志 UI** 展示脚本失败原因（message + 可选 stack 折叠）；详细堆栈同时写服务端日志。

### 保存时校验
- **D-19:** 保存时 **GraalJS 语法解析** + **静态扫描**禁止 `Java.type` 等危险模式；失败 **阻止保存**（400 ProblemDetail + branchId，对齐模板编译错误）。
- **D-20:** **不做保存时 dry-run**；UI 可选「测试脚本」按钮留给后续（本阶段不实现）。
- **D-21:** 脚本源码上限 **1MB**（与 body/static/template 一致）。
- **D-22:** static/template/script 切换时 **保留同一 body 文本**（对齐 Phase 5 D-05）。

### 脚本内置能力
- **D-23:** 全局 **`faker` 对象**，provider **白名单与模板相同**（name、internet、phone、address、date、number、lorem、uuid）；默认 locale **zh_CN**。
- **D-24:** 独立全局快捷函数 **`uuid()`、`now()`** 等（与 `faker` 并列，非包在 `utils` 对象内）。
- **D-25:** **禁用 `console.log`**（防噪音与侧信道）。

### UI 三模式切换（DYN-07）
- **D-26:** 响应体 Segmented 扩展为三项：**「静态 / 模板 / 脚本」**；`bodyMode` 枚举新增 **`script`**。
- **D-27:** **复用单一 Monaco 组件**，按 mode 切换 language（`handlebars` / `javascript`）；懒加载保留。
- **D-28:** 分支侧栏列表：`bodyMode=script` 时显示 **「脚本」Tag**（orange 色系），与「模板」Tag 并列。
- **D-29:** 脚本模式显示 **「脚本 API 速查」**折叠面板（`request` 形状、return 示例、faker 片段）。

### 执行超时与资源上限
- **D-30:** 默认脚本执行超时 **1 秒**（对齐模板渲染 D-39）。
- **D-31:** 脚本生成响应 body 输出上限 **1MB**；超限按脚本执行失败处理。
- **D-32:** 超时仅 **全局配置**（`application.yml`），本阶段 UI 不提供 per-branch 调整。
- **D-33:** 脚本在 **专用平台线程池 bulkhead** 执行（与请求虚拟线程隔离；对齐研究文档与 Phase 6 故障隔离模式）。

### 编译与缓存
- **D-34:** 编译 Graal **`Source`** 并缓存；key = **endpointId + branchId + body 内容 hash + endpoint @Version**（对齐模板 D-36）。
- **D-35:** **`RouteRegistry.rebuild()`** 时按变更 endpoint **增量失效**（对齐模板 D-37）。
- **D-36:** **每请求新建 Graal `Context`**，执行后 `close`（安全优先，非池化复用）。

### Claude's Discretion
- `ScriptRenderService` / `GraalJsContextFactory` 类命名与包路径（`engine/script/`）；静态扫描危险模式完整列表（除 `Java.type` 外是否含 `Polyglot`、`load` 等）。
- `dynamicRenderFailed` / `failureKind` 的数据库列迁移策略（rename vs 新列 + 兼容读）。
- Monaco 单组件抽象命名（扩展现有 `TemplateBodyEditor` vs 通用 `BodyEditor`）。
- 脚本 return object 的 JSON 序列化细节（Jackson 与 Graal 值互转）。
- 沙箱测试矩阵具体用例（`Java.type` 拒绝、超时、`while(true)`）的 IT 类命名与基类。
- `request.match` 规则摘要的字段粒度与 PII 脱敏。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### 项目与需求
- `.planning/PROJECT.md` — 模板+脚本双轨、未沙箱脚本=out of scope
- `.planning/REQUIREMENTS.md` — DYN-03～DYN-07 定义
- `.planning/ROADMAP.md` §Phase 9 — 目标与六条成功标准

### 研究与架构
- `.planning/research/ARCHITECTURE.md` — Response pipeline STATIC | TEMPLATE | SCRIPT；编译缓存；bulkhead 执行
- `.planning/research/PITFALLS.md` — Pitfall 2（沙箱 RCE）、Pitfall 3（资源耗尽/超时）、Pitfall 5（缓存失效）
- `.planning/research/STACK.md` — GraalVM polyglot 25.0.x 坐标、Monaco、JDK 21
- `.planning/research/SUMMARY.md` — 沙箱为 ship gate；脚本后置 v1.x 决策回顾

### v1 模板与日志（直接前置）
- `.planning/milestones/v1.0-phases/05-template-dynamic-response/05-CONTEXT.md` — bodyMode、Monaco、模板错误 500、1s 超时、编译缓存
- `.planning/milestones/v1.0-phases/07-call-logs-attribution/07-CONTEXT.md` — 调用日志归因、`templateRenderFailed`

### 现有实现
- `src/main/java/com/mockboard/domain/MockConfig.java` — `BodyMode` 枚举（待增 `script`）
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — 响应管线、`resolveResponseBody`、模板失败路径
- `src/main/java/com/mockboard/engine/template/TemplateRenderService.java` — 模板编译缓存模式（脚本可对齐）
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 快照重建与缓存失效
- `src/main/java/com/mockboard/domain/RequestLog.java` — `templateRenderFailed`（待泛化）
- `mock-board-ui/src/components/EndpointDrawer.tsx` — Segmented bodyMode、分支 Tag
- `mock-board-ui/src/components/TemplateBodyEditor.tsx` — Monaco 懒加载（待扩展 script language）
- `mock-board-ui/src/api/endpoints.ts` — `ResponseBodyMode` 类型（待增 `script`）

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`TemplateBodyEditor` + Monaco lazy import**：可扩展为按 `bodyMode` 切换 `handlebars`/`javascript` 语言（D-27）。
- **`TemplateRenderService` 缓存模式**：Caffeine/版本 key/`RouteRegistry` 失效 — 脚本 `Source` 缓存可对齐（D-34/35）。
- **`MockDispatchFilter.resolveResponseBody`**：模板分支入口；脚本应在同管线插入 `SCRIPT` 分支，失败抛统一异常类型。
- **`CallLogsPage` + `templateRenderFailed` Tag**：扩展为 `dynamicRenderFailed` + `failureKind` 展示（D-17/18）。
- **Phase 6 bulkhead 模式**：故障延迟专用平台线程池 — 脚本执行复用同类隔离（D-33）。

### Established Patterns
- **`bodyMode` 三分支**：`STATIC` 直出、`TEMPLATE` → `TemplateRenderService`；新增 `SCRIPT` → `ScriptRenderService`。
- **保存时编译校验**：模板语法错误 → 400 + branchId；脚本语法+静态扫描同理（D-19）。
- **错误响应 JSON**：`{"error":"...","message":"..."}` 统一形态（模板已建立）。
- **E2E helper `setResponseBodyMode`**：需扩展支持 `script` 模式与 Monaco `javascript` 可见性。

### Integration Points
- **`MockConfig.BodyMode` + OpenAPI enum** — admin API / 前端 `ResponseBodyMode` 同步新增 `script`。
- **`MatchResult` / `IndexedRoute`** — 向脚本传入 `request.match` 规则摘要。
- **Flyway 迁移** — `request_log` 表列调整（`dynamic_render_failed`、`render_failure_kind` 或等价）。
- **`pom.xml`** — 新增 `org.graalvm.polyglot:polyglot` + `:js` 25.0.x（当前未引入）。

</code_context>

<specifics>
## Specific Ideas

- 脚本 return 契约参考 Mockoon 风格对象 return，但允许原始值 shorthand 当作 body only。
- `request` 对象为主 API；不强制扁平 helper 函数（与 Handlebars helper 命名解耦，但语义对齐）。
- 分支「脚本」Tag 用 orange 色系，与模板 geekblue 区分。
- 调用日志 UI 是脚本失败诊断的主入口（本阶段不做端点内试跑）。

</specifics>

<deferred>
## Deferred Ideas

- **保存时 / 端点内「测试脚本」按钮** — 需 mock request 上下文；本阶段仅运行时+日志 UI 诊断（D-20）。
- **`async`/Promise 脚本** — v2.0 明确不支持；若未来需要需单独评估超时语义。
- **per-branch `scriptTimeoutMs` UI** — 先全局 `application.yml`（D-32）。
- **`console.log` 捕获到服务端日志** — 用户选择禁用；若后续需要调试可再开。
- **响应 status/header 的模板化** — 仍为 static/template 专属；仅 script 模式可动态 status/headers。

</deferred>

---

*Phase: 9-GraalJS 脚本化响应*
*Context gathered: 2026-07-07*
