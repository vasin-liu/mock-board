# Requirements: mock-board

**Status:** Awaiting next milestone  
**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。

## Active Requirements

_(None — define via `/gsd-new-milestone`)_

## Future Requirements

Deferred — tracked but not in an active roadmap.

### Matching / editor

- **MATCH-F01**: Request try-match / dry-run panel against live or sample request
- **MATCH-F02**: Full EndpointDrawer information-architecture redesign
- **MATCH-F03**: OR across assert groups / richer boolean trees
- **MATCH-F04**: Multipart / non-JSON body matching expansion beyond current behavior
- **MATCH-F05**: OpenAPI import emits `JSON_ASSERT` drafts from schema

### Carried tech debt

- **OPS-F01**: Podman local image build (compose stub + missing gzip) — deferred from v2.0
- **IMEX-F01**: Multi-sibling MERGE UX — deferred from v2.0

## Out of Scope

| Feature | Reason |
|---------|--------|
| WebSocket / 消息队列 / SOAP | Still REST/HTTP-focused |
| AUTH / PROXY / STATE / NOTIF | Separate product tracks |
| Embedding WireMock/MockServer | Engine ownership constraint unchanged |

## Traceability

_(Empty until next milestone requirements are defined)_

Shipped archives: [v1.0](milestones/v1.0-REQUIREMENTS.md) · [v2.0](milestones/v2.0-REQUIREMENTS.md) · [v2.1](milestones/v2.1-REQUIREMENTS.md)

---
*Stub after v2.1 archive — 2026-07-30*
