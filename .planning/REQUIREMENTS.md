# Requirements: mock-board

**Defined:** 2026-07-01
**Milestone:** v2.0 Production Power & Extensibility
**Core Value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误，保存后立即可调通。

## v2.0 Requirements

本里程碑范围。每条映射到路线图阶段（Phase 8+）。在 v1.0 REST/HTTP MVP 之上扩展。

### Scripting（脚本化动态响应）

- [x] **DYN-03**: 用户可为响应分支选择「脚本」模式，用 JavaScript 编写返回逻辑（状态码、header、body）
- [x] **DYN-04**: 脚本在 GraalJS 沙箱中执行——默认禁止主机/文件系统/网络访问，并设执行超时与资源上限
- [x] **DYN-05**: 脚本可访问与 Handlebars 等价的请求上下文（method、path、query、header、body、匹配元数据）
- [x] **DYN-06**: 脚本执行失败时返回可诊断的错误响应，且错误记入调用日志（不拖垮 mock 平面）
- [x] **DYN-07**: UI 提供 Monaco JS 编辑器（语法高亮、基础校验）及脚本与模板模式的清晰切换

### Import / Export（配置导入导出）

- [x] **IMEX-01**: 用户可导出全部或选定 Mock 配置为版本化 JSON 文件（含端点、匹配规则、分支、故障配置）
- [x] **IMEX-02**: 用户可从 JSON 文件导入配置，支持「合并」与「全量替换」两种策略
- [x] **IMEX-03**: 导入前展示冲突预览（同名 path+method、ID 冲突），用户确认后执行
- [x] **IMEX-04**: 导入/导出经 admin API 完成，导出文件格式有 schema 版本字段便于向前兼容
- [x] **IMEX-05**: 导入导出操作在 UI 有明确成功/失败反馈及可恢复的校验错误信息

### PostgreSQL（生产数据库）

- [x] **DATA-04**: 应用可通过配置切换 H2 与 PostgreSQL，无需改代码
- [x] **DATA-05**: 全部 Flyway 迁移在 PostgreSQL 上通过（含 Testcontainers 集成测试）
- [x] **DATA-06**: 提供 PostgreSQL 连接与健康检查文档及示例配置（`application-postgres.yml` 或等价）
- [x] **DATA-07**: H2 仍可作为本地开发默认；切换 PG 后现有 v1 配置数据可迁移或重新导入

### Extended Faults（扩展故障注入）

- [x] **FAULT-04**: 用户可配置「超时」故障——在指定延迟后关闭连接或返回网关超时类响应
- [x] **FAULT-05**: 用户可配置「连接重置」类故障——模拟 RST/异常断开
- [x] **FAULT-06**: 用户可配置「畸形响应」——如截断 body、错误 Content-Length、无效 JSON 等预设畸形模式
- [x] **FAULT-07**: 扩展故障与现有延迟/错误码故障一样异步调度，不阻塞 mock 平面线程
- [x] **FAULT-08**: UI 在分支故障配置中可选择故障类型并预览行为说明

### OpenAPI Import（OpenAPI 批量生成）

- [x] **OAS-01**: 用户可上传或粘贴 OpenAPI 3.x JSON/YAML，系统解析并批量生成 Mock 端点草稿
- [x] **OAS-02**: 生成结果包含 method、path、示例响应状态码及基于 schema 的示例 body（静态或模板）
- [x] **OAS-03**: 导入前用户可勾选要生成的 path/operation，避免一次导入过多端点
- [x] **OAS-04**: 生成端点写入数据库后即时生效；与手动创建的端点无差别可编辑
- [x] **OAS-05**: 不支持的 OpenAPI 特性（callbacks、webhooks、非 HTTP）明确跳过并提示

## Future Requirements

已记录、不在 v2.0 路线图。

### Engine & Integrations

- **STATE-01**: 有状态 Mock（scenarios / data buckets，多步流程）
- **PROXY-01**: 代理 / 录制回放（捕获真实接口生成 Mock）
- **AUTH-01**: 管理面认证与多租户隔离
- **NOTIF-01**: Webhook 主动回调

## Out of Scope

| Feature | Reason |
|---------|--------|
| WebSocket / 消息队列 / SOAP | v2.0 仍聚焦 REST/HTTP；多协议后续里程碑 |
| 管理面认证 / RBAC | 团队共享仍依赖部署层；v2.0 不加登录 |
| 未沙箱脚本 | 等同 RCE；DYN-04 为硬前置 |
| 实时多人协同编辑 | 用持久化 + 导入导出替代 |
| OpenAPI 导出（仅 import） | v2.0 做 import；export 可经 IMEX JSON 覆盖 |
| gRPC / GraphQL | 未选择 |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| DATA-04 | Phase 8 | Complete |
| DATA-05 | Phase 8 | Complete |
| DATA-06 | Phase 8 | Complete |
| DATA-07 | Phase 8 | Complete |
| DYN-03 | Phase 9 | Complete |
| DYN-04 | Phase 9 | Complete |
| DYN-05 | Phase 9 | Complete |
| DYN-06 | Phase 9 | Complete |
| DYN-07 | Phase 9 | Complete |
| FAULT-04 | Phase 10 | Complete |
| FAULT-05 | Phase 10 | Complete |
| FAULT-06 | Phase 10 | Complete |
| FAULT-07 | Phase 10 | Complete |
| FAULT-08 | Phase 10 | Complete |
| IMEX-01 | Phase 11 | Complete |
| IMEX-02 | Phase 11 | Complete |
| IMEX-03 | Phase 11 | Complete |
| IMEX-04 | Phase 11 | Complete |
| IMEX-05 | Phase 11 | Complete |
| OAS-01 | Phase 12 | Complete |
| OAS-02 | Phase 12 | Complete |
| OAS-03 | Phase 12 | Complete |
| OAS-04 | Phase 12 | Complete |
| OAS-05 | Phase 12 | Complete |

**Coverage:**

- v2.0 requirements: 24 total
- Mapped to phases: 24
- Unmapped: 0 ✓

---
*Requirements defined: 2026-07-01*
*Last updated: 2026-07-01 — milestone v2.0 scoping*
