# mock-board(第三方接口模拟与响应服务)

## What This Is

mock-board 是一个面向开发团队和 QA 的第三方接口模拟与响应服务。使用者通过可视化 UI 配置接口:根据请求的参数 / Header / Body 进行条件匹配,返回不同的复杂响应(支持模板与脚本两种方式生成动态数据),并可注入延迟、超时、错误码等故障。配置持久化到数据库供团队共享,保存后即时生效,无需重启。它用于前后端并行联调、模拟难调用/收费的第三方接口、构造测试用例,以及稳定可控的演示。

## Core Value

打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误,保存后立刻就能被调通。这条「配置即生效」的 REST/HTTP 链路必须做到流畅可靠,其它一切都围绕它展开。

## Requirements

### Validated

<!-- Shipped and confirmed valuable. -->

- 模板化动态响应:引用请求变量(path/query/header/body)与 `{{urlParam}}` —— Validated in Phase 5 (DYN-01)
- 模板内置函数与 Faker 假数据 —— Validated in Phase 5 (DYN-02)

### Active

<!-- Current scope. Building toward these. -->

- [ ] 可视化 UI 新建 / 编辑 / 删除 Mock 接口(method + path)
- [ ] 多维度请求条件匹配:path、query 参数、Header、Body(含优先级)
- [ ] 一个接口下配置多个响应分支,按匹配命中返回对应响应
- [ ] 脚本化动态响应:嵌入脚本引擎(Groovy/JS)编写复杂返回逻辑
- [ ] 故障注入:可配置延迟、超时、自定义错误码与异常响应
- [ ] 配置持久化到数据库(团队共享),保存后即时生效、无需重启
- [ ] UI 可查看调用日志 / 请求记录,便于调试

### Out of Scope

<!-- Explicit boundaries. Includes reasoning to prevent re-adding. -->

- WebSocket / 消息队列(Kafka/MQ) / SOAP 协议 —— v1 先把 REST/HTTP 做透,多协议留待后续迭代
- 认证 / 加密 / 签名校验(API Key、JWT、OAuth2、HMAC、AES/RSA/国密、自定义校验)—— 重要但属后续阶段,v1 不做
- Webhook 主动回调(Mock 异步回调配置的 URL)—— v2 再做,v1 先把同步请求/响应跑通
- 直接嵌入 MockServer/WireMock 作为底层库 —— 会让其数据模型反向约束 UI/DB/脚本/多协议设计,故选择自研引擎、借鉴其设计

## Context

- 技术环境:Java 生态,目标 JDK 21(LTS)、Spring Boot 4.x。后端 Spring Boot + 现代前端框架(React/Vue);自研 Mock 匹配/响应引擎。
- 设计借鉴:WireMock 的请求匹配模型(method/path/query/header/body 多维度 + 优先级)、Mockoon 的模板与 Faker 思路。借鉴设计而非嵌入其库,以保持对 UI、DB、脚本、协议扩展的完全掌控。
- 存储:v1 用 H2(文件模式,免安装),通过抽象层预留切换到 PostgreSQL 的能力。
- 部署:部署到服务器,团队浏览器访问、共享同一套配置。
- 使用人群:开发团队(多人配置共享)与 QA;v1 不要求面向完全不懂技术的人。

## Constraints

- **Tech stack**: JDK 21 + Spring Boot 4.x —— 用户指定;Boot 4.x 基线 JDK 17+,JDK 21 为 LTS,匹配良好(确切小版本在研究阶段以官方源核对)
- **Tech stack**: 自研 Mock 引擎,借鉴 WireMock/Mockoon —— 保持对 UI/DB/脚本/多协议演进的掌控权
- **Storage**: v1 用 H2,需做存储抽象 —— 便于后续切换 PostgreSQL,避免锁死
- **Deployment**: 服务器部署 + DB 共享配置 —— 满足团队多人协作
- **Scope**: v1 仅 REST/HTTP —— 控制范围,先把核心链路做透

## Key Decisions

<!-- Decisions that constrain future work. Add throughout project lifecycle. -->

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| 自研 Mock 引擎,借鉴 WireMock/Mockoon,不嵌入其库 | 避免第三方数据模型约束 UI/DB/脚本/多协议演进 | — Pending |
| v1 聚焦 REST/HTTP,多协议/认证加密/Webhook 后置 | 收敛范围,先把「配置即生效」核心链路做透 | — Pending |
| 模板 + 脚本双轨动态响应 | 简单场景用模板降门槛,复杂场景用脚本保灵活 | — Pending |
| v1 用 H2 + 存储抽象,预留 PostgreSQL | 起步免安装,后续可平滑切换 | — Pending |
| JDK 21 + Spring Boot 4.x | 用户指定,LTS + 现代框架 | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-06-30 after Phase 5 completion*
