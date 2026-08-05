# Requirements: mock-board v2.3 Matching Debug Depth

**Defined:** 2026-08-04
**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。

## v2.3 Requirements

Requirements for Matching Debug Depth. Each maps to roadmap phases 20–22.

### Request Snapshot

- [x] **SNAP-01**: Operator can enable optional request snapshot capture so call logs store method, path, query, headers, and body (body truncated at a configured cap, default ~64 KiB), with truncation metadata visible
- [x] **SNAP-02**: When snapshots are written, sensitive headers (at least Authorization and Cookie) are redacted at persist time
- [x] **SNAP-03**: From a call log that has a snapshot, operator can one-click seed Try Match with the stored request and sees warnings when the seed is truncated or otherwise incomplete
- [x] **SNAP-04**: Snapshot capture defaults to **off** on shared deployments (opt-in config); with default off, no request bodies are persisted

### Panel Near-Miss

- [x] **NEAR-01**: On Try Match evaluate (miss or when multiple candidates matter), the panel lists near-miss branches within a server-enforced candidate budget
- [x] **NEAR-02**: Each near-miss entry shows failed assert/rule summaries in Chinese-readable form, including OR-group (组内且 / 组间或) semantics where applicable
- [x] **NEAR-03**: Near-miss diagnostics appear only in the Try Match panel response — they are not persisted on call logs and not injected into mock-plane 404 bodies
- [x] **NEAR-04**: Near-miss ranking/diagnostics never change which branch wins live matching (`BranchSelector` / winner path unchanged)

### Confirmed Live Send

- [x] **LIVE-01**: Try Match remains evaluate-only by default; live send requires an explicit secondary confirmation that lists side effects (logs, faults/delays, scripts)
- [x] **LIVE-02**: Live send is rejected unless the server receives an explicit confirm flag; unsaved/dirty draft forms disable live send (live uses saved registry only; evaluate stays draft-first)
- [x] **LIVE-03**: Confirmed live send hits the local mock plane (loopback), writes call logs, and can trigger configured faults — result can be correlated with the evaluate branch id for parity checks
- [x] **LIVE-04**: Evaluate-only path continues to produce zero mock-plane traffic and zero new call-log writes (Phase 18 contract preserved)

## Future Requirements

Deferred beyond v2.3.

### Matching / Debug

- **MATCH-F04**: Multipart / non-JSON body matching expansion
- **MATCH-F05**: OpenAPI import emits `JSON_ASSERT` drafts from schema
- **MATCH-F07**: Full boolean AST / nested OR-AND beyond group list
- **MATCH-F08-LOG**: Near-miss in call-log detail / unmatched journal APIs
- **NEAR-F01**: Always-on near-miss in mock 404 response bodies

### Product / Ops

- **OPS-F01**: Podman local image build
- **IMEX-F01**: Multi-sibling MERGE UX
- **NOTIF-01**: Webhook proactive callbacks
- **AUTH-ADMIN**: Admin-plane login / authorization
- **PROXY / STATE / RECORD**: Proxy forward, state machine, record/replay tracks

## Out of Scope

| Feature | Reason |
|---------|--------|
| MATCH-F04 multipart / non-JSON | Explicitly deferred; not debug-depth |
| MATCH-F05 OAS → JSON_ASSERT | Explicitly deferred |
| MATCH-F07 full boolean AST | Too large; separate milestone |
| Log-detail near-miss | User scoped MATCH-F08 to panel only (B1) |
| Live-as-default / auto live | Shared-server safety; anti-feature |
| Draft live without save | Preview ≠ live; registry must be authoritative |
| Unbounded / default-on body journal | Secrets + DB growth |
| WireMock / MockServer embed | Engine ownership |
| WebSocket / MQ / SOAP | Still REST/HTTP |
| PROXY / STATE / Webhook / Record | New capability tracks — not v2.3 |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| SNAP-01 | Phase 20 | Complete |
| SNAP-02 | Phase 20 | Complete |
| SNAP-03 | Phase 20 | Complete |
| SNAP-04 | Phase 20 | Complete |
| NEAR-01 | Phase 21 | Complete |
| NEAR-02 | Phase 21 | Complete |
| NEAR-03 | Phase 21 | Complete |
| NEAR-04 | Phase 21 | Complete |
| LIVE-01 | Phase 22 | Complete |
| LIVE-02 | Phase 22 | Complete |
| LIVE-03 | Phase 22 | Complete |
| LIVE-04 | Phase 22 | Complete |

**Coverage:**

- v2.3 requirements: 12 total
- Mapped to phases: 12
- Unmapped: 0

---
*Requirements defined: 2026-08-04*
*Last updated: 2026-08-04 after v2.3 roadmap (Phases 20–22)*
