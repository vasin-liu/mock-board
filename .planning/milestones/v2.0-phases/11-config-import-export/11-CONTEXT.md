# Phase 11: 配置导入导出 - Context

**Gathered:** 2026-07-23
**Status:** Ready for planning

<domain>
## Phase Boundary

用户可备份、迁移、版本化管理 Mock 配置 JSON：导出全部或选定端点（含全局兜底设置），导入时选择合并或全量替换，导入前展示 path+method / ID 冲突预览并确认后执行；经 admin API 完成，schema 版本字段便于向前兼容；UI 有明确成功/失败反馈，导入后配置即时生效。

覆盖需求：**IMEX-01**～**IMEX-05**。

**不在本阶段：** OpenAPI 规范导入（Phase 12）、管理面认证/RBAC、调用日志导入导出、实时多人协同编辑、独立嵌套配置包格式以外的 WireMock/Mockoon 原生格式互操作。

</domain>

<decisions>
## Implementation Decisions

### 导出范围与文件形态
- **D-01:** 导出内容包含 **Mock 端点**（method/path/config/branches/faults）**与全局兜底设置**（`/api/settings`）。
- **D-02:** 默认提供 **全量导出**；端点列表（或迁移页关联选择）支持 **多选后「导出选中」**；全局设置随文件导出（可有「包含全局设置」勾选）。
- **D-03:** 导出提供 **「保留 ID / 匿名化」** 选项；**默认保留 UUID**（面向本机备份与 H2→PG 迁移）。
- **D-04:** 导出 JSON **必须含 schema 版本字段**（IMEX-04）；具体字段名与版本号由 research/planning 定，须可校验、可向前兼容。

### 合并冲突处理
- **D-05:** 策略为 **合并（merge）** 时，冲突端点的 **默认动作是覆盖（overwrite）**。
- **D-06:** 冲突对齐顺序：**先按端点 ID**，无同 ID 再按 **method+path**。
- **D-07:** 冲突预览中用户可 **逐条** 选择动作：**覆盖 / 跳过 / 新建**；默认全部为覆盖。
- **D-08:** 文件含全局 settings 时，合并默认 **写入覆盖本地 settings**；UI 提供 **「导入全局设置」勾选，默认开启**。

### 全量替换安全护栏
- **D-09:** 选择全量替换时，确认门槛为 **输入确认词「替换」** 后才可执行（防误触）。
- **D-10:** 替换（及导入写库）失败时 **整批事务回滚**——要么全成功要么库不变；禁止半套配置。
- **D-11:** 全量替换是否改写 settings **跟随「导入全局设置」勾选**（勾选则一并按文件替换，不勾则只换端点）。
- **D-12:** 替换前 **自动触发一次当前配置备份下载**：**默认勾选，可取消**；不强制备份成功才允许替换（与 D-09 确认词配合）。

### 导入预览与 UI 入口
- **D-13:** UI 入口为导航中的独立页 **「配置迁移」**（非整页塞进端点列表工具栏）。
- **D-14:** 导入提交支持 **上传 `.json` 文件 + 粘贴 JSON**（Tab 切换）。
- **D-15:** 冲突预览表列 **精简**：method、path、冲突类型（ID / path+method）、动作下拉；不做完整 config diff。
- **D-16:** 导入成功后展示 **页内成功摘要**（新增/覆盖/跳过等计数）；**留在配置迁移页**；用户自行回到端点列表。成功后须使端点列表缓存失效/可刷新，保证即时可见（LIVE）。

### 即时生效与测试门槛
- **D-17:** 导入提交成功后调用既有 **`registry.rebuild()`**（或等价）路径，mock 平面 **立即生效**（LIVE-01）。
- **D-18:** 遵循 `.cursor/rules/automated-testing.mdc`：同变更交付测试。至少覆盖——导出 schema 版本与往返；合并冲突预览/覆盖；全量替换事务回滚与确认词；UI 成功/校验失败反馈。Playwright 覆盖至少一条「导出→（清空或新环境）→导入→调用验证」旅程。

### Claude's Discretion
- 导出文件名约定、`schemaVersion` 精确字段与初始版本号（如 `1`）、匿名化时 branchId 是否一并重生。
- admin API 路径形状（如 `/api/import-export/export|import|preview`）与 preview/commit 两阶段契约。
- 多选导出的选择状态是挂在端点列表页再带到迁移页，还是迁移页内自带端点选择器。
- 校验失败 ProblemDetail 的 `errors[]` 字段粒度；大 JSON 体积上限与请求超时。
- 「配置迁移」页在 `App.tsx` Menu 中的图标与排序（相对端点列表 / 调用日志 / 全局设置）。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — IMEX-01～IMEX-05 定义；Out of Scope 中 OpenAPI 仅 import、协同编辑用 IMEX 替代
- `.planning/ROADMAP.md` §Phase 11 — 目标与六条成功标准；UI hint: yes
- `.planning/PROJECT.md` — 核心价值（配置即生效）、v2.0 Import/export 目标
- `.planning/STATE.md` — 当前里程碑；Phase 10 完成后下一焦点为本阶段

### Prior phase context
- `.planning/phases/08-postgresql/08-CONTEXT.md` — D-04～D-07：H2→PG 官方路径曾 defer 到 Phase 11 IMEX bulk 迁移
- `.planning/phases/10-extended-faults/10-CONTEXT.md` — `faultMode` 等字段须纳入导出 JSON；LIVE rebuild 模式
- `.planning/phases/09-graaljs/09-CONTEXT.md` — `bodyMode=script` 源码须随 config 导出/导入
- `.planning/milestones/v1.0-phases/02-end-to-end-skeleton/02-CONTEXT.md`（若存在）/ 端点 CRUD 与 admin `/api` 前缀惯例
- `.planning/milestones/v1.0-phases/04-multi-response-branches/04-CONTEXT.md` — `responses[]` 分支模型

### Implementation touchpoints
- `src/main/java/com/mockboard/admin/MockEndpointController.java` — `/api/endpoints` CRUD 基线
- `src/main/java/com/mockboard/admin/MockEndpointService.java` — 写后 `registry.rebuild()`
- `src/main/java/com/mockboard/admin/GlobalSettingsController.java` — `/api/settings`
- `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` — ProblemDetail 错误形态
- `src/main/java/com/mockboard/domain/MockConfig.java` — 导出/导入的配置文档形状
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 导入后即时生效
- `mock-board-ui/src/api/endpoints.ts` — 端点 DTO / fetch 客户端
- `mock-board-ui/src/App.tsx` — 路由与侧栏 Menu（新增「配置迁移」入口）
- `mock-board-ui/src/components/EndpointTable.tsx` — 列表/搜索；多选导出可复用或在迁移页重做选择器

### Testing & conventions
- `.cursor/rules/automated-testing.mdc` — 新功能同变更交付自动化测试
- `CONVENTIONS.md` — 分层测试与 Definition of Done（若仓库根存在）

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`MockEndpointService` + `RouteRegistry.rebuild()`**: 导入写库后必须走同一即时生效路径。
- **`GlobalSettingsService`**: 导出/导入 settings 应对齐现有 GET/PUT `/api/settings` 载荷。
- **`GlobalExceptionHandler`**: 校验失败返回可恢复 ProblemDetail（IMEX-05）。
- **`Endpoint` / `MockConfig` TS+Java 类型**: 导出包内端点形状应与 admin API 文档一致，避免第二套模型。
- **`App.tsx` Menu + Routes**: 已有端点列表、`/logs`、`/settings`——「配置迁移」按同模式加 Route。

### Established Patterns
- Admin 面 `/api/*`；错误 RFC 7807 ProblemDetail；UI 中文文案 + Ant Design `message`/`modal`。
- 无管理面认证（v2.0）——导入导出同为开放 admin API，文档注明部署层保护。
- 端点 ID 为 UUID；乐观锁/version 字段是否进入导出包由 planning 决定（默认：保留业务 ID，内部 `@Version` 可不导出）。

### Integration Points
- 新 admin 控制器（或挂在现有 admin 包）提供 export / preview / import（commit）。
- 新页面组件（如 `ConfigMigrationPage`）+ `api/imex.ts`（或等价）客户端。
- 导入成功后刷新/失效端点列表与 settings 查询缓存（若用 React Query；当前若手写 fetch 则提供明确刷新入口）。

</code_context>

<specifics>
## Specific Ideas

- 确认词固定为中文 **「替换」**（全量替换护栏）。
- 导出默认 **保留 ID**，并提供匿名化选项（分享场景）。
- 成功反馈要有 **新增/覆盖/跳过计数**，且留在迁移页不自动跳转。

</specifics>

<deferred>
## Deferred Ideas

- OpenAPI 3.x 批量生成端点 — Phase 12（可复用本阶段导入预览/勾选 UX 模式）。
- WireMock/Mockoon 原生格式互导 — 未选入 v2.0。
- 调用日志随配置包导入导出 — 不在 IMEX 范围。

None else — discussion stayed within phase scope.

</deferred>

---

*Phase: 11-配置导入导出*
*Context gathered: 2026-07-23*
