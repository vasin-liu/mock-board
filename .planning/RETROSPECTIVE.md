# Project Retrospective

*A living document updated after each milestone. Lessons feed forward into future planning.*

## Milestone: v1.0 — MVP

**Shipped:** 2026-07-01
**Phases:** 7 | **Plans:** 39 | **Commits:** 138

### What Was Built

- Spring Boot 4.1 + JDK 21 双端口骨架，JPA/H2/Flyway 持久化与 PostgreSQL Testcontainers 验证
- UI 端到端闭环：新建接口 → mock 调用 → 静态响应，保存即生效
- 多维匹配引擎（method/path/query/header/body）+ 确定性优先级与兜底
- 多响应分支、完整编辑删除、状态码/header/体按分支返回
- Handlebars 模板 + Faker 动态响应与 Monaco 模板编辑器
- 异步故障注入（延迟/错误）不阻塞服务线程
- 调用日志、命中归因、过滤分页与 E2E 旅程

### What Worked

- 垂直切片 + 波次计划：每阶段交付可观察能力，始终可运行
- 不可变 RoutingTable 快照：并发安全且易于测试
- RED 优先集成测试（PlaneIsolationIT、LiveReloadIT）锁定核心契约
- Vitest + Playwright 双轨前端验证

### What Was Inefficient

- Phase 1/4 未跑 formal VERIFICATION.md，milestone close 需 override
- REQUIREMENTS.md 勾选与 traceability 表漂移，归档时需手工校正
- MILESTONES.md 自动抽取 accomplishments 含 plan 级噪音

### Patterns Established

- 管理面 / mock 面物理隔离（D-04）
- 两阶段匹配：endpoint 路由 + branch 选择（D-12）
- 异步 bulkhead 延迟调度（Phase 6）
- 有界异步日志写入（Phase 7）

### Key Lessons

1. 核心链路测试（create → call → assert）应在 Phase 2 即固化，后续阶段只加厚
2. 验证报告应与 execute-phase 同步关闭，避免 milestone 审计缺口
3. 需求 checkbox 应在 phase SUMMARY 完成时同步更新

### Cost Observations

- Timeline: 2026-06-19 → 2026-07-01（12 天）
- ~39 plans, ~45 min/plan average (inline sequential)

### Known Gaps (override closeout)

- No v1.0-MILESTONE-AUDIT.md run before close
- Phase 1, Phase 4: implementation complete, VERIFICATION.md missing

---

## Cross-Milestone Trends

### Process Evolution

| Milestone | Sessions | Phases | Key Change |
|-----------|----------|--------|------------|
| v1.0 | — | 7 | GSD wave-based execute; yolo mode milestone close |

### Cumulative Quality

| Milestone | Backend IT | Frontend E2E | Notes |
|-----------|------------|----------------|-------|
| v1.0 | RequestLogIT, BranchDispatchIT, LiveReloadIT, … | Playwright journeys per phase | Nyquist validation on Phases 5–7 |

### Top Lessons (Verified Across Milestones)

1. Immutable snapshot + atomic swap is the right concurrency model for live config reload
2. Dual-port isolation prevents admin/mock routing accidents
