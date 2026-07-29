# Phase 10: 扩展故障注入 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-19
**Phase:** 10-扩展故障注入
**Areas discussed:** 故障类型数据模型, 超时行为语义, 畸形预设与叠加规则, 故障 UI 与延迟控件

---

## 故障类型数据模型

### Q1 — 分支上如何表达扩展故障？

| Option | Description | Selected |
|--------|-------------|----------|
| faultMode 枚举 + 参数字段 | 扁平，与 delayMs 风格一致 | ✓ |
| 嵌套 fault: { type, ... } | 故障字段收拢一处 | |
| You decide | 扁平优先、向前兼容 | |

**User's choice:** faultMode 枚举 + 参数字段
**Notes:** —

### Q2 — 无扩展故障时 API 怎么表示？

| Option | Description | Selected |
|--------|-------------|----------|
| 省略或 null = 无扩展故障 | 与 delayMs 一致 | ✓ |
| 始终写回 faultMode: none | 显式枚举 | |
| You decide | — | |

**User's choice:** 省略或 null
**Notes:** —

### Q3 — 启用扩展故障时 status/body/headers？

| Option | Description | Selected |
|--------|-------------|----------|
| 忽略响应字段（配置保留） | 切回 none 可复用 | ✓ |
| 部分复用 | timeout→504 等特判 | |
| 强制清空 | 防误解但丢配置 | |

**User's choice:** 忽略但保留配置
**Notes:** —

### Q4 — 非法组合保存？

| Option | Description | Selected |
|--------|-------------|----------|
| 阻止保存 | Bean Validation + 字段级错误 | ✓ |
| 静默钳制/默认 | — | |
| You decide | — | |

**User's choice:** 阻止保存
**Notes:** —

---

## 超时行为语义

### Q1 — timeout 结束后客户端看到什么？

| Option | Description | Selected |
|--------|-------------|----------|
| 两种子模式 close \| gateway | 覆盖断连与网关 | ✓ |
| 仅静默关连接 | — | |
| 仅返回 504 | — | |

**User's choice:** close | gateway 双模式
**Notes:** —

### Q2 — 超时等待时间字段？

| Option | Description | Selected |
|--------|-------------|----------|
| 复用 delayMs | timeout 时必填 | ✓ |
| 独立 timeoutAfterMs | — | |
| You decide | — | |

**User's choice:** 复用 delayMs
**Notes:** —

### Q3 — gateway 响应内容？

| Option | Description | Selected |
|--------|-------------|----------|
| 固定 504 + 扁平 JSON | {"error":"gateway timeout"} | ✓ |
| 固定 504、空 body | — | |
| 可配 502/504 | — | |

**User's choice:** 固定 504 + JSON
**Notes:** —

### Q4 — close vs connection_reset？

| Option | Description | Selected |
|--------|-------------|----------|
| 时序 + 语义标签 | IT/UI/日志可区分 | ✓ |
| 实现层同一 abort | 仅名字不同 | |
| You decide | — | |

**User's choice:** 时序 + 语义标签
**Notes:** —

---

## 畸形预设与叠加规则

### Q1 — 第一批预设？

| Option | Description | Selected |
|--------|-------------|----------|
| 三件套 | truncated_body / wrong_content_length / invalid_json | ✓ |
| 三件套 + empty_with_200 | — | |
| 仅两件 | — | |

**User's choice:** 三件套
**Notes:** —

### Q2 — 畸形原材料？

| Option | Description | Selected |
|--------|-------------|----------|
| 分支已保存 body 文本 | — | ✓ |
| 引擎固定样例 | — | |
| 按预设分流 | — | |

**User's choice:** 分支 body 文本
**Notes:** —

### Q3 — 与 delayMs / 脚本叠加？

| Option | Description | Selected |
|--------|-------------|----------|
| 可叠 delayMs；不跑 template/script | 对原文畸形 | ✓ |
| 先渲染再畸形 | — | |
| 禁止叠加 | — | |

**User's choice:** 可叠 delayMs；不渲染
**Notes:** —

### Q4 — 畸形 HTTP status？

| Option | Description | Selected |
|--------|-------------|----------|
| 固定 200 | — | ✓ |
| 用分支 statusCode | — | |
| 按预设全 200 | 同选项 1 | |

**User's choice:** 固定 200
**Notes:** —

---

## 故障 UI 与延迟控件

### Q1 — 选择器位置？

| Option | Description | Selected |
|--------|-------------|----------|
| 响应区上方 Select | 子控件 + 行为说明 | ✓ |
| 合并折叠面板 | — | |
| 独立故障 Tab | — | |

**User's choice:** 响应区上方 Select
**Notes:** —

### Q2 — 扩展故障时 status/body UI？

| Option | Description | Selected |
|--------|-------------|----------|
| 可编辑 + Alert | 说明当前不写出 | ✓ |
| disabled | — | |
| 折叠隐藏 | — | |

**User's choice:** 可编辑 + Alert
**Notes:** —

### Q3 — 侧栏 Tag？

| Option | Description | Selected |
|--------|-------------|----------|
| 新增故障 Tag + 保留延迟 Tag | — | ✓ |
| 合并为一个 Tag | — | |
| 侧栏不加 Tag | — | |

**User's choice:** 分开展示
**Notes:** —

### Q4 — 行为说明形式？

| Option | Description | Selected |
|--------|-------------|----------|
| Select 下固定短文案 | 1–2 句中文 | ✓ |
| 可折叠面板 | — | |
| 仅 tooltip | — | |

**User's choice:** 固定短文案
**Notes:** —

---

## Claude's Discretion

- RST/abort 的 Servlet/Tomcat 实现细节
- 三个畸形预设的精确字节规则
- 调用日志字段最小扩展方式
- DelayScheduler 复用的类结构包装

## Deferred Ideas

- empty_with_200 等额外畸形预设
- 随机延迟、全局兜底故障、池参数 UI
- 嵌套 fault{}（未来字段爆炸时再评估）
