# Phase 11: 配置导入导出 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-23
**Phase:** 11-配置导入导出
**Areas discussed:** 导出范围与文件形态, 合并冲突处理规则, 全量替换安全护栏, 导入预览与 UI 入口

---

## 导出范围与文件形态

### 导出内容应包含什么？

| Option | Description | Selected |
|--------|-------------|----------|
| 仅 Mock 端点 | method/path/config/branches/faults | |
| 端点 + 全局兜底设置 | 含 `/api/settings` | ✓ |
| You decide | 端点必含、settings 可选开关 | |

**User's choice:** 端点 + 全局兜底设置
**Notes:** —

### 导出范围怎么选？

| Option | Description | Selected |
|--------|-------------|----------|
| 默认全量 + 多选导出选中 | 全局设置随文件/可勾选 | ✓ |
| 仅全量导出 | 无多选 | |
| 仅当前筛选结果 | 无独立勾选列 | |
| You decide | — | |

**User's choice:** 默认全量导出 + 列表多选「导出选中」
**Notes:** —

### 导出 JSON 里端点 ID？

| Option | Description | Selected |
|--------|-------------|----------|
| 保留原 UUID | 往返/迁移稳定 | |
| 剥离 ID，导入新建 | 分享友好 | |
| 可选保留 ID / 匿名化 | 灵活 | ✓ |
| You decide | — | |

**User's choice:** 导出可选「保留 ID / 匿名化」
**Notes:** —

### 该开关默认值？

| Option | Description | Selected |
|--------|-------------|----------|
| 默认保留 ID | 备份 / H2→PG | ✓ |
| 默认匿名化 | 分享 | |
| 分按钮：备份 vs 分享 | 无单一默认开关 | |
| You decide | — | |

**User's choice:** 默认保留 ID
**Notes:** —

---

## 合并冲突处理规则

### 合并时冲突默认动作？

| Option | Description | Selected |
|--------|-------------|----------|
| 覆盖现有 | 用导入内容更新 | ✓ |
| 跳过冲突 | 只新增无冲突项 | |
| 一律新建（新 UUID） | 可能 path+method 重复 | |
| You decide | — | |

**User's choice:** 覆盖现有
**Notes:** —

### 冲突对齐键？

| Option | Description | Selected |
|--------|-------------|----------|
| ID 优先，其次 path+method | — | ✓ |
| 仅 path+method | ID 仅展示 | |
| 仅 ID | 同 path 不同 ID 可并存 | |
| You decide | — | |

**User's choice:** ID 优先，其次 path+method
**Notes:** —

### 预览能否逐条改动作？

| Option | Description | Selected |
|--------|-------------|----------|
| 可以：覆盖/跳过/新建 | 默认全覆盖 | ✓ |
| 不可以 | 整次统一策略 | |
| 仅批量切换 | 无逐行 | |
| You decide | — | |

**User's choice:** 可逐条改
**Notes:** —

### 合并时全局 settings？

| Option | Description | Selected |
|--------|-------------|----------|
| 始终覆盖（勾选默认开） | — | ✓ |
| 始终保留本地 | — | |
| 预览单独一行可选 | — | |
| You decide | — | |

**User's choice:** 始终覆盖；「导入全局设置」勾选默认开
**Notes:** —

---

## 全量替换安全护栏

### 确认门槛？

| Option | Description | Selected |
|--------|-------------|----------|
| 二次确认 Modal | — | |
| 输入确认词「替换」 | — | ✓ |
| 必须先本地备份导出 | — | |
| You decide | — | |

**User's choice:** 输入确认词「替换」
**Notes:** —

### 失败时事务？

| Option | Description | Selected |
|--------|-------------|----------|
| 整批事务回滚 | — | ✓ |
| 尽力写入 | 可能半套配置 | |
| You decide | — | |

**User's choice:** 整批事务回滚
**Notes:** —

### 替换是否动 settings？

| Option | Description | Selected |
|--------|-------------|----------|
| 是，与端点一起 | — | |
| 否，只动端点 | — | |
| 跟随「导入全局设置」勾选 | — | ✓ |
| You decide | — | |

**User's choice:** 跟随「导入全局设置」勾选
**Notes:** —

### 替换前自动备份下载？

| Option | Description | Selected |
|--------|-------------|----------|
| 是，默认勾选可取消 | — | ✓ |
| 否 | 用户自行导出 | |
| 强制自动备份 | 失败则中止 | |
| You decide | — | |

**User's choice:** 默认勾选可取消
**Notes:** —

---

## 导入预览与 UI 入口

### 按钮/入口位置？

| Option | Description | Selected |
|--------|-------------|----------|
| 端点列表工具栏 | — | |
| 独立「配置迁移」页 | 导航新入口 | ✓ |
| 列表工具栏 + Modal 向导 | — | |
| You decide | — | |

**User's choice:** 独立「配置迁移」页
**Notes:** —

### 导入内容提交方式？

| Option | Description | Selected |
|--------|-------------|----------|
| 仅上传 .json | — | |
| 上传 + 粘贴 JSON | Tab 切换 | ✓ |
| 仅粘贴 | — | |
| You decide | — | |

**User's choice:** 上传文件 + 粘贴 JSON
**Notes:** —

### 冲突预览列？

| Option | Description | Selected |
|--------|-------------|----------|
| 精简 | method、path、冲突类型、动作 | ✓ |
| 对比 | + 本地 vs 导入简述 | |
| 可展开详情 | + config diff | |
| You decide | — | |

**User's choice:** 精简列
**Notes:** —

### 导入成功反馈？

| Option | Description | Selected |
|--------|-------------|----------|
| 页内成功摘要 | 计数；留在迁移页 | ✓ |
| 摘要 + 自动跳转列表 | — | |
| 仅 toast | — | |
| You decide | — | |

**User's choice:** 页内成功摘要，不自动跳转
**Notes:** —

---

## Claude's Discretion

- schemaVersion 字段名与初始版本号
- admin API 路径与 preview/commit 契约细节
- 多选导出状态存放位置（列表页 vs 迁移页选择器）
- ProblemDetail 错误字段粒度与 JSON 体积上限
- 配置迁移页 Menu 图标与排序

## Deferred Ideas

- OpenAPI 批量导入 → Phase 12
- WireMock/Mockoon 原生格式互导
- 调用日志随包导入导出
