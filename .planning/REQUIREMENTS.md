# Requirements: mock-board

**Defined:** 2026-06-19
**Core Value:** 打开 UI 就能新建一个接口——设匹配规则 + 多响应分支 + 延迟/错误,保存后立即可调通。

## v1 Requirements

初始发布范围。每条映射到路线图阶段。v1 仅 REST/HTTP。

### Endpoint Management（端点管理）

- [ ] **EP-01**: 用户可通过 UI 新建 Mock 接口（指定 HTTP method + path）
- [x] **EP-02**: 用户可通过 UI 编辑已有 Mock 接口
- [x] **EP-03**: 用户可删除 Mock 接口
- [ ] **EP-04**: 用户可在列表中浏览并搜索所有 Mock 接口

### Request Matching（请求匹配）

- [x] **MATCH-01**: 支持按 HTTP method 匹配
- [x] **MATCH-02**: 支持按 path 匹配（精确、路径参数如 `/users/{id}`、正则）
- [x] **MATCH-03**: 支持按 query 参数匹配
- [x] **MATCH-04**: 支持按 header 匹配
- [x] **MATCH-05**: 支持按 body 匹配（JSON 语义 / JSONPath、包含、正则）
- [x] **MATCH-06**: 支持显式优先级与确定性命中排序，消除歧义
- [x] **MATCH-07**: 无匹配时返回可配置的默认/兜底响应

### Response Configuration（响应配置）

- [x] **RESP-01**: 一个接口下可配置多个响应分支，按匹配命中返回对应分支
- [x] **RESP-02**: 可配置响应状态码
- [x] **RESP-03**: 可配置响应 header
- [ ] **RESP-04**: 可配置静态响应体（JSON / text / XML / HTML）

### Dynamic Responses（动态响应）

- [x] **DYN-01**: 模板化响应可引用请求变量（path/query/header/body）
- [x] **DYN-02**: 模板支持内置函数与假数据（Faker）生成

### Fault Injection（故障注入）

- [x] **FAULT-01**: 可为响应配置固定延迟
- [x] **FAULT-02**: 可注入自定义错误码/异常响应
- [x] **FAULT-03**: 延迟实现不阻塞服务线程（异步，避免线程池/载体饥饿）

### Persistence & Sharing（持久化与共享）

- [ ] **DATA-01**: Mock 配置持久化到数据库（H2），重启后仍存在
- [ ] **DATA-02**: 存储经抽象层（JPA/Repository + Flyway），预留切换 PostgreSQL
- [x] **DATA-03**: 团队成员通过浏览器访问、共享同一套配置

### Live Reload（即时生效）

- [ ] **LIVE-01**: 保存配置后立即生效，无需重启
- [x] **LIVE-02**: 配置变更在并发请求下安全切换（不会读到半更新状态）

### Observability（可观测）

- [x] **LOG-01**: UI 可查看调用日志/请求记录
- [x] **LOG-02**: 日志展示本次命中的响应分支及原因（"为何命中"）
- [x] **LOG-03**: 日志异步写入且有容量上限/保留策略（不拖垮服务）

## v2 Requirements

已记录、暂缓，不在当前路线图。

### Engine Enhancements

- **DYN-03**（v1.x）: 脚本化响应——内嵌脚本引擎（JS）编写复杂返回逻辑
- **DYN-04**（v1.x）: 脚本在沙箱中执行——默认禁止主机访问 + 超时/资源限制（DYN-03 的硬前置，不达标不上线）
- **FAULT-04**: 扩展故障——超时、连接重置、畸形/空响应体
- **STATE-01**: 有状态 Mock（scenarios / data buckets，多步流程如先建后查）
- **IMEX-01**: 配置 JSON 导入/导出（备份、跨实例共享、纳入版本控制）
- **DATA-04**: 正式切换 PostgreSQL 后端（经现有抽象层）

### Integrations

- **OAS-01**: 从 OpenAPI 规范批量生成端点
- **PROXY-01**: 代理 / 录制回放（捕获真实接口生成 Mock）

## Out of Scope

显式排除，防止范围蔓延。

| Feature | Reason |
|---------|--------|
| 多协议（WebSocket / 消息队列 / SOAP） | v1 先把 REST/HTTP 做透，多协议后续迭代 |
| 认证/加密/签名校验（API Key、JWT、OAuth2、HMAC、AES/RSA/国密、自定义校验） | 重要但属后续阶段；v1 把认证 header 当作普通匹配维度即可 |
| Webhook 主动回调 | v2 再做，v1 先把同步请求/响应跑通 |
| 直接嵌入 MockServer/WireMock 作为底层库 | 其数据模型会反向约束 UI/DB/脚本/多协议设计（PROJECT.md 关键决策） |
| 未沙箱的脚本（完整文件/网络/JVM 访问） | 共享服务器上等同 RCE；必须沙箱化 |
| 完整可视化无代码逻辑编排器 | UI 投入巨大；v1 受众为开发/QA，模板+脚本已够 |
| 实时多人协同编辑（光标/CRDT） | 基建重、价值低；用持久化 + 乐观锁/变更记录替代 |
| gRPC / GraphQL | 用户未选择 |

## Traceability

阶段对需求的覆盖，路线图创建时填充。

| Requirement | Phase | Status |
|-------------|-------|--------|
| DATA-01 | Phase 1 | Pending |
| DATA-02 | Phase 1 | Pending |
| DATA-03 | Phase 1 | Complete |
| EP-01 | Phase 2 | Pending |
| EP-04 | Phase 2 | Pending |
| RESP-04 | Phase 2 | Pending |
| LIVE-01 | Phase 2 | Pending |
| MATCH-01 | Phase 3 | Complete |
| MATCH-02 | Phase 3 | Complete |
| MATCH-03 | Phase 3 | Complete |
| MATCH-04 | Phase 3 | Complete |
| MATCH-05 | Phase 3 | Complete |
| MATCH-06 | Phase 3 | Complete |
| MATCH-07 | Phase 3 | Complete |
| LIVE-02 | Phase 3 | Complete |
| EP-02 | Phase 4 | Complete |
| EP-03 | Phase 4 | Complete |
| RESP-01 | Phase 4 | Complete |
| RESP-02 | Phase 4 | Complete |
| RESP-03 | Phase 4 | Complete |
| DYN-01 | Phase 5 | Complete |
| DYN-02 | Phase 5 | Complete |
| FAULT-01 | Phase 6 | Complete |
| FAULT-02 | Phase 6 | Complete |
| FAULT-03 | Phase 6 | Complete |
| LOG-01 | Phase 7 | Complete |
| LOG-02 | Phase 7 | Complete |
| LOG-03 | Phase 7 | Complete |

**Coverage:**

- v1 requirements: 28 total
- Mapped to phases: 28 ✓
- Unmapped: 0 ✓

---
*Requirements defined: 2026-06-19*
*Last updated: 2026-06-19 after initial definition*
