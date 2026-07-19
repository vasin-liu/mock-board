# Phase 10: 扩展故障注入 - Context

**Gathered:** 2026-07-19
**Status:** Ready for planning

<domain>
## Phase Boundary

在 Phase 6「固定延迟 + status/body 错误响应」之上，为每个响应分支增加**扩展故障模式**：超时断连/网关超时（FAULT-04）、连接重置（FAULT-05）、畸形响应预设（FAULT-06）；经与 Phase 6 相同的**异步 bulkhead 调度**，不阻塞 mock 平面请求线程（FAULT-07）；管理 UI 提供故障类型选择与简短行为说明（FAULT-08）。

**不在本阶段：** 随机/区间延迟、全局兜底链故障、bulkhead 池参数 UI、畸形预设扩展包（空响应抢跑等）、配置导入导出（Phase 11）、OpenAPI 导入（Phase 12）、独立嵌套 `fault{}` 对象。

</domain>

<decisions>
## Implementation Decisions

### 故障类型数据模型
- **D-01:** 使用扁平字段 **`faultMode` 枚举** + 并列参数字段（与现有 `delayMs` 风格一致）；**不**引入嵌套 `fault{}`。
- **D-02:** `faultMode` 取值至少：`timeout` | `connection_reset` | `malformed`；**无扩展故障时省略或 null**（不强制写 `"none"`），与 `delayMs` 省略语义一致。
- **D-03:** 启用扩展故障时，dispatch **忽略**分支 `statusCode` / `body` / `headers` / `contentType` 的常规写出；配置值**保留**在文档中，切回无故障时可复用。
- **D-04:** 非法组合（缺必填参数、未知枚举等）**阻止保存**——Bean Validation + 字段级错误（不静默钳制）。

### 超时行为（FAULT-04）
- **D-05:** `faultMode=timeout` 提供子模式字段 **`timeoutStyle`**：`close` | `gateway`。
- **D-06:** 超时前等待**复用 `delayMs`**；`faultMode=timeout` 时 `delayMs` **必填**（沿用 1–60_000 ms 校验）。
- **D-07:** `timeoutStyle=gateway` → 固定 **HTTP 504** + 扁平 JSON `{"error":"gateway timeout"}`（对齐 mock 平面 404/500/503 风格）。
- **D-08:** `timeoutStyle=close` 与 `faultMode=connection_reset` **必须可区分**：close = 先等 `delayMs` 再掐已建立连接；RST = 尽快连接重置（`delayMs` **可选**叠加）。日志文案、UI 标签、IT 断言均按语义区分，禁止「实现相同仅改名字」。

### 畸形响应（FAULT-06）
- **D-09:** 第一批预设枚举（字段如 `malformedPreset`）：`truncated_body` | `wrong_content_length` | `invalid_json`。
- **D-10:** 畸形原材料 = 分支**已保存的 body 文本**（不跑 template/script 渲染）；在原文上截断/改 CL/破坏 JSON。
- **D-11:** 允许与 **`delayMs` 叠加**（先延迟再畸形写出）；**禁止**先渲染再破坏。
- **D-12:** 畸形响应 HTTP status **固定 200**（不读分支 `statusCode`）。

### 异步调度（FAULT-07）
- **D-13:** 扩展故障的等待/排队复用 Phase 6 **`DelayScheduler` bulkhead** 路径（或等价隔离平台线程池）；**禁止**在请求/虚拟线程上 `Thread.sleep`。饱和时行为延续 Phase 6：**503** + `{"error":"delay pool saturated",...}`，覆盖分支配置。

### 管理 UI（FAULT-08）
- **D-14:** 在分支**响应区上方**增加「故障类型」Select：无 / 超时 / 连接重置 / 畸形；其下按类型显示子控件（`timeoutStyle`、`malformedPreset` 等）。
- **D-15:** 选中扩展故障时：status/body/headers **保持可编辑**，顶部 **Alert** 说明「当前不会写出这些字段」。
- **D-16:** 分支侧栏新增故障 Tag（「超时」「连接重置」「畸形」）；有 `delayMs` 时**仍并列**「延迟 Nms」Tag。
- **D-17:** Select 下方固定 **1–2 句中文行为说明**，随 `faultMode` / `timeoutStyle` / `malformedPreset` 切换（不做折叠面板或仅 tooltip）。

### 即时生效与测试门槛
- **D-18:** 扩展故障字段随 POST/PUT 整包保存后 **`registry.rebuild()` 立即生效**（LIVE-01）。
- **D-19:** 遵循 `.cursor/rules/automated-testing.mdc`：本阶段新增行为同 PR 交付测试。后端 IT 至少覆盖 **两种**扩展故障可观测行为（成功标准 #6）；Vitest 覆盖故障 Select/Alert/Tag/校验；Playwright 覆盖至少一条 UI→可观测故障旅程。
- **D-20:** 复制分支时 **继承** `faultMode` 及子字段（与 `delayMs` 继承一致）。

### Claude's Discretion
- 枚举/字段精确 Java/TS 命名（`faultMode` vs `FaultMode` JSON 风格已定扁平）；`connection_reset` 在 Tomcat/Servlet 上实现 RST/abort 的具体 API。
- `truncated_body` / `wrong_content_length` / `invalid_json` 的精确字节规则（截断比例、CL 偏移值、破坏字符位置）——须稳定可测。
- 调用日志如何记录 close/RST/gateway/malformed（outcome 字段、status 可空等）——对齐 Phase 7 归因模型，不阻塞本阶段核心交付时可最小扩展。
- `DelayScheduler` 扩展 vs 新调度器包装的类结构；OpenAPI schema 示例文案。

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Requirements & roadmap
- `.planning/REQUIREMENTS.md` — FAULT-04～FAULT-08 定义
- `.planning/ROADMAP.md` §Phase 10 — 目标与六条成功标准
- `.planning/PROJECT.md` — 核心价值链（配置故障、保存即生效）
- `.planning/STATE.md` — 当前里程碑与 Phase 10 焦点

### Prior phase context
- `.planning/milestones/v1.0-phases/06-fault-injection/06-CONTEXT.md` — `delayMs`、DelayScheduler、503 饱和、延迟在渲染前、显式推迟 FAULT-04
- `.planning/phases/09-graaljs/09-CONTEXT.md` — `bodyMode=script`；本阶段畸形路径不执行脚本
- `.planning/milestones/v1.0-phases/07-call-logs-attribution/07-CONTEXT.md` — 调用日志归因（扩展故障日志字段裁量）
- `.planning/milestones/v1.0-phases/04-multi-response-branches/04-CONTEXT.md` — `responses[]` 分支模型

### Implementation touchpoints
- `src/main/java/com/mockboard/domain/MockConfig.java` — `ResponseBranch`（现有 `delayMs`）
- `src/main/java/com/mockboard/dispatch/DelayScheduler.java` — bulkhead 延迟调度
- `src/main/java/com/mockboard/dispatch/MockDispatchFilter.java` — 命中后延迟→渲染→写响应管线
- `src/main/java/com/mockboard/engine/routing/RouteRegistry.java` — 索引字段与 `rebuild()`
- `src/test/java/com/mockboard/dispatch/FaultDispatchIT.java` — Phase 6 故障 IT 基线
- `mock-board-ui/src/components/EndpointDrawer.tsx` — 延迟控件与分支侧栏 Tag
- `mock-board-ui/e2e/faults.spec.ts` — Phase 6 故障 E2E

### Testing & conventions
- `.cursor/rules/automated-testing.mdc` — 新功能同变更交付自动化测试
- `CONVENTIONS.md` — 分层测试与 Definition of Done

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`DelayScheduler`**: 平台线程池 + 有界队列 + 饱和 Rejected→503；扩展故障等待应复用，避免第二套 sleep 路径。
- **`MockConfig.ResponseBranch`**: 追加 `faultMode` 及子字段；JSON 文档列向前兼容（`@JsonIgnoreProperties`）。
- **`EndpointDrawer`**: 响应区已有 `delayMs` 数字框与预设；在其上方插入故障 Select + Alert + 短文案。
- **`FaultDispatchIT` / `faults.spec.ts`**: 扩展断言模式与 E2E helper。

### Established Patterns
- Mock 平面引擎错误：扁平 `error` 字符串键（404 / template|script failed / delay saturated）；gateway timeout 沿用。
- 非法配置：Bean Validation 阻止保存 + UI 字段级错误。
- 配置变更：`registry.rebuild()` 即时生效。

### Integration Points
- Dispatch 管线在「延迟之后 / 常规渲染写出之前」插入扩展故障分支；malformed/timeout/RST 跳过 template/script。
- Admin API DTO/OpenAPI 与前端 `buildBranchPayload` / `branchToForm` 映射新字段。
- 侧栏 Tag 与复制分支继承逻辑需同步。

</code_context>

<specifics>
## Specific Ideas

- 用户明确选择 **扁平 `faultMode`**，拒绝本阶段引入嵌套 `fault{}`（与 Phase 6 推迟嵌套、但本阶段需要类型选择的折中）。
- **timeout 双形态**（close + gateway）覆盖「真断连」与「网关 504」两种联调需求。
- 畸形强调 **坏在「看似 200 成功」的包上**，并用用户配置的 body 原文作源，便于对照业务 payload。
- UI 不隐藏响应字段：Alert 提示即可，避免切模式丢编辑上下文。

</specifics>

<deferred>
## Deferred Ideas

- 额外畸形预设（如 `empty_with_200`）
- 随机/区间延迟、全局兜底故障
- bulkhead 池参数 UI / Actuator 饱和面板
- 嵌套 `fault{}` 对象（若未来字段爆炸再评估）
- 调用日志 UI 对扩展故障的深度可视化（本阶段可最小后端字段）

None — discussion stayed within phase scope for folded capabilities.

</deferred>

---

*Phase: 10-扩展故障注入*
*Context gathered: 2026-07-19*
