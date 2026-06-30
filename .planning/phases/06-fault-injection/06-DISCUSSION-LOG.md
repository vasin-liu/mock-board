# Phase 6: 故障注入 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-30
**Phase:** 6-故障注入
**Areas discussed:** 延迟时序, 错误注入形态, 延迟+错误叠加, 延迟 UI 与上限, 高并发饱和策略, 数据模型与 API, 错误 JSON 形态, 即时生效, 验收测试（部分跳过）

---

## 延迟与响应的时序

| Option | Description | Selected |
|--------|-------------|----------|
| 匹配后 → 延迟 → 渲染 → 发送 | 模拟整段处理慢 | ✓ |
| 匹配后 → 渲染 → 延迟 → 发送 | body 先算好再拖发送 | |
| 你决定 | | |

**User's choice:** 延迟在渲染之前；无延迟 = omit/null；仅命中分支路径；模板失败先延迟再 500；起算点在分支选定后；不含 body 读取；客户端断开则取消。

---

## 错误注入形态

| Option | Description | Selected |
|--------|-------------|----------|
| 复用 statusCode/body/headers | 无独立故障字段 | ✓ |
| 独立 fault 开关 + faultStatus/faultBody | | |
| faultKind 枚举 | | |

**User's choice:** 复用现有字段；错误 body 可选；继承 bodyMode；UI 无单独「故障」概念；headers/contentType 同一套；enabled 门控；仅 HTTP 层；Reason-Phrase 自动；侧栏仅 status Tag。

---

## 延迟 + 错误叠加

| Option | Description | Selected |
|--------|-------------|----------|
| 允许 delayMs + 任意 status | | ✓ |
| 互斥 | | |
| 延迟仅 2xx | | |

**User's choice:** 允许叠加；无 UI 警告；允许 delay+204；复制继承 delayMs；默认分支可延迟；单字段 delayMs。

---

## 延迟 UI 与上限

| Option | Description | Selected |
|--------|-------------|----------|
| 响应区 + 数字框 + 预设 | 500/1000/3000 | ✓ |
| 独立折叠「故障」面板 | | |
| 上限 60s | | ✓ |

**User's choice:** 标签「响应延迟 (ms)」；清除按钮；非法值阻止保存；侧栏「延迟 Nms」Tag；最小 1ms。

---

## 高并发饱和策略

| Option | Description | Selected |
|--------|-------------|----------|
| 排队等待（有界队列） | 满则 503 | ✓ |
| 跳过延迟立即返回 | | |
| 立即 503/429 | | |

**User's choice:** 队列满 → 503 固定 JSON；池参数仅 yml；Actuator 后续；503 覆盖分支响应、不渲染模板；排队中断开则取消。

---

## 数据模型与 API

**User's choice:** `responses[].delayMs`；无延迟 omit/null；校验 1–60000。

---

## 错误 JSON 形态 & 即时生效

**User's choice:** 扁平 `error` 键风格；503 含 `message`；delayMs 保存后立即 registry.rebuild()。

---

## 验收测试

**User's choice (2026-06-30 补充):** 需要完整的 **单元 / IT / E2E / Playwright / playwright-cli** 自动化测试 **全绿** 方可完成 Phase 6。

**Locked in CONTEXT.md D-35–D-43:** `mvn test` + `mvn verify` + `npm test` + `npm run test:e2e` + `scripts/phase06-smoke-playwright-cli.*`；新增 `e2e/faults.spec.ts`、IT 覆盖 FAULT-01/02/03 与饱和 503。

---

## Claude's Discretion

- 线程池/队列默认参数与调度实现选型
- IT/E2E 耗时断言阈值与 CI 容差

## Deferred Ideas

- FAULT-04 连接级故障、随机延迟、全局兜底延迟、fault 嵌套对象、池参数 UI
