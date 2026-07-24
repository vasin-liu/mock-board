# Phase 7: 调用日志与命中归因 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-06-30
**Phase:** 7-调用日志与命中归因
**Areas discussed:** 每条日志记什么, 为何命中展示深度, 日志入口与导航, 保留与容量策略, 未命中与兜底是否记入, 列表刷新策略, 配置版本快照, 手动清空日志, 默认上限数值

---

## 每条日志记什么

| Option | Description | Selected |
|--------|-------------|----------|
| 最小元数据 | method、path、timestamp、status、endpointId/branchId、耗时 | ✓ |
| 标准集 + headers 摘要 | 含 query/header 摘要 | |
| 不记 body | 仅 body 大小/超限标记 | ✓ |
| 不记响应体 | 仅 status、contentType、响应体大小 | ✓ |
| v1 不脱敏 | 团队内网原样记录 | ✓ |
| 总耗时 | wall-clock 含延迟等待 | ✓ |
| 延迟/故障标记 | delayMs、饱和 503、模板失败标记 | ✓ |
| 记录 clientIp | remoteAddr / X-Forwarded-For | ✓ |

**User's choice:** 轻量元数据日志；不存 body/响应体/header；记总耗时、IP、Phase 6 路径标记。

---

## 为何命中展示深度

| Option | Description | Selected |
|--------|-------------|----------|
| 摘要归因 | 接口胜出 + 分支命中原因 | ✓ |
| 接口计分说明 | priority、method 特异性、path 类型 | ✓ |
| 分支规则列表 | 命中的 query/header/body 规则摘要 | ✓ |
| 行内 Tag + 展开 | 列表 Tag，展开看完整归因 | ✓ |
| 记录 endpointVersion | 命中时配置版本 | ✓ |

**User's choice:** 摘要级归因，接口计分 + 分支规则列表，行展开 UI，记录 endpointVersion。

---

## 日志入口与导航

| Option | Description | Selected |
|--------|-------------|----------|
| 全局 /logs 页 | 顶栏新菜单项 | ✓ |
| 列表操作列 | 「查看日志」跳转并预填 endpoint | ✓ |
| 行展开详情 | 非 Drawer/独立详情页 | ✓ |
| 基础过滤 | endpoint、method、status、时间范围 | ✓ |
| 手动刷新 | 无自动轮询 | ✓ |

**User's choice:** 全局日志页 + 列表快捷入口 + 行展开 + 基础过滤 + 手动刷新。

---

## 保留与容量策略

| Option | Description | Selected |
|--------|-------------|----------|
| DB 存储 | JPA + Flyway | ✓ |
| 按条数上限 | 超出删最旧 | ✓ |
| 仅 yml 配置 | 不暴露 UI | ✓ |
| 异步队列 + worker | 请求线程仅 enqueue | ✓ |
| UI 清空全部 | 二次确认 | ✓ |
| 默认 10k/20/1k | 条数上限/分页/队列深度 | ✓ |

**User's choice:** DB 有界存储，FIFO 淘汰，yml 可配，异步队列写入，UI 可清空。

---

## 未命中与兜底是否记入

| Option | Description | Selected |
|--------|-------------|----------|
| 全部路径 | matched/catchall/global_fallback/no_match/saturation | ✓ |
| outcome 类型标记 | 枚举标识兜底类型 | ✓ |
| 文字说明 | 未命中/兜底归因文案 | ✓ |
| 饱和 503 记入 | delay_saturated outcome | ✓ |

**User's choice:** 所有 dispatch 路径写日志，typed outcome + 文字归因，含延迟池饱和。

---

## Claude's Discretion

- 队列满降级、批量写入参数、归因 JSON 结构、Admin API 命名、E2E 断言阈值

## Deferred Ideas

None.
