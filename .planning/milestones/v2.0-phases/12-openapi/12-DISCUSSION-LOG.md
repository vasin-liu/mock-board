# Phase 12: OpenAPI 批量导入 - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-07-24
**Phase:** 12-OpenAPI 批量导入
**Areas discussed:** UI 入口与导入流程, 草稿生成策略, 与已有端点冲突, 跳过提示与解析失败

---

## UI 入口与导入流程

| Option | Description | Selected |
|--------|-------------|----------|
| 独立侧栏页「OpenAPI 导入」 | 与配置迁移并列 | ✓ |
| 挂在配置迁移页 Tab | 少菜单项，职责混杂 | |
| 端点列表工具栏入口 | 最短路径，流程挤 | |

**User's choice:** 独立侧栏页
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 两阶段：解析预览 → 勾选提交 | 对齐 IMEX | ✓ |
| 单次提交 | 少往返 | |
| 你来定 | | |

**User's choice:** 两阶段
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 上传文件 + 粘贴 Tab | .json/.yaml/.yml | ✓ |
| 仅上传文件 | | |
| 仅粘贴 | | |

**User's choice:** 上传 + 粘贴
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 留在 OpenAPI 页看成功摘要 | 对齐迁移页 | ✓ |
| 自动跳端点列表 | | |
| 摘要 +「查看端点」按钮 | | |

**User's choice:** 留页看摘要
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 默认全选 | | ✓ |
| 默认全不选 | | |
| 默认只勾 2xx 有响应 | | |

**User's choice:** 默认全选
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 按 tags 分组 | 无 tag→未分组 | ✓ |
| 扁平按 path | | |
| path 前缀树 | | |

**User's choice:** tags 分组
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 忽略 servers，path 原样 | | ✓ |
| 可选应用 server path 前缀 | | |
| 强制填 Mock 前缀 | | |

**User's choice:** 忽略 servers
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| method+path+operationId+状态码摘要 | | ✓ |
| 再加 summary 列 | | |
| 仅 method+path | | |

**User's choice:** method/path/operationId/状态码摘要
**Notes:** —

---

## 草稿生成策略

| Option | Description | Selected |
|--------|-------------|----------|
| 每 status 一分支，2xx 优先 200 为 default | | ✓ |
| 只生成一个成功分支 | | |
| 全部 status，default 裁量 | | |

**User's choice:** 每 status 一分支
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| example/examples 优先，否则 schema 占位 | | ✓ |
| 只用 example，无则空 | | |
| 总是 schema 生成 | | |

**User's choice:** example 优先
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 一律 static | | ✓ |
| 一律 template | | |
| example→static；schema→template | | |

**User's choice:** 一律 static
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| `{param}` 原样，不加匹配规则 | | ✓ |
| 另加 required query/header 规则 | | |
| 你来定 | | |

**User's choice:** `{param}` 原样
**Notes:** —

---

## 与已有端点冲突

| Option | Description | Selected |
|--------|-------------|----------|
| 默认跳过，预览可改覆盖 | | ✓ |
| 默认覆盖，可改跳过 | | |
| 一律跳过，不允许覆盖 | | |

**User's choice:** 默认跳过可改覆盖
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 同行「已存在」+ 跳过/覆盖下拉 | | ✓ |
| 冲突行取消勾选=跳过，勾选=覆盖 | | |
| 单独冲突 Tab | | |

**User's choice:** 同行下拉
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 整包替换 config，保留 UUID | | ✓ |
| 删旧建新 UUID | | |
| 只覆盖 responses | | |

**User's choice:** 整包替换保留 UUID
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 整批事务回滚 | | ✓ |
| 尽力写入记摘要 | | |
| 你来定 | | |

**User's choice:** 整批回滚
**Notes:** —

---

## 跳过提示与解析失败

| Option | Description | Selected |
|--------|-------------|----------|
| 顶部汇总 Alert + 可展开逐条 | | ✓ |
| 仅汇总计数 | | |
| skipped 嵌在 operations 表 | | |

**User's choice:** Alert + 逐条
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 整份拒收 ProblemDetail，不进预览 | | ✓ |
| 尽力解析部分进预览 | | |
| 你来定 | | |

**User's choice:** 整份拒收
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 仅 OpenAPI 3.0/3.1；Swagger 2 拒收 | | ✓ |
| 3.x + 尽力 Swagger 2 | | |
| 只 3.0，拒收 3.1 | | |

**User's choice:** 仅 3.0/3.1
**Notes:** —

| Option | Description | Selected |
|--------|-------------|----------|
| 复用 mock.imex.max-bytes（10 MiB） | | ✓ |
| 独立 mock.openapi.max-bytes | | |
| 你来定 | | |

**User's choice:** 复用 IMEX max-bytes
**Notes:** —

---

## Claude's Discretion

- API 路径与 preview 会话是否落盘
- schema→占位 JSON 精确规则
- 无 responses 时的兜底
- Menu 图标/排序与路由 path
- YAML 库选型

## Deferred Ideas

- OpenAPI 导出（已 out of scope）
- Swagger 2.0 导入
- 应用 servers path 前缀
