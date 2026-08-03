# Requirements: mock-board v2.2 Matching Studio

**Defined:** 2026-07-30  
**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。  
**Research:** `.planning/research/SUMMARY.md` (v2.2)

## v2.2 Requirements

### Drawer IA (STUDIO)

- [x] **STUDIO-01**: User can scan Matching / Responses / Faults (and branch list) in a reorganized EndpointDrawer without hunting through a single long scroll for primary matching controls
- [x] **STUDIO-02**: Matching tab preserves v2.1 MatchingRuleFields behaviors (compact Q/H, body path asserts, help/tooltips, legacy convert) with existing Vitest gates still green
- [x] **STUDIO-03**: EndpointDrawer includes a dedicated Try-match area/panel shell integrated into the Matching Studio layout (ready for dry-run wiring)

### Try-match (TRY)

- [x] **TRY-01**: User can paste a sample request (method, path, query, headers, body as applicable) and run evaluate-only try-match against the endpoint under edit
- [x] **TRY-02**: Try-match prefers unsaved drawer draft config when present; otherwise uses last-saved endpoint config
- [x] **TRY-03**: Try-match result shows predicted hit branch (or miss/default as applicable) plus attribution vocabulary consistent with call logs
- [x] **TRY-04**: User can seed try-match from a recent call-log entry (at least method + path); UI warns when body/query/headers are unavailable for full replay
- [x] **TRY-05**: Try-match never sends to the mock plane, never writes call logs, and does not execute fault delays/timeouts as side effects of the dry-run

### OR assert groups (OR)

- [x] **OR-01**: Engine evaluates `JSON_ASSERT` as OR across assert groups and AND within each group; flat `asserts[]` remains a single AND group
- [x] **OR-02**: Admin create/update accepts assert groups, validates each group’s asserts (path/op/value rules as v2.1), and returns ProblemDetail pointers into the failing group/index
- [x] **OR-03**: User can edit assert groups in Body MatchingRuleFields (add/remove groups and rows) with Chinese summaries and help copy that states 组内且、组间或
- [x] **OR-04**: Call-log attribution summarizes OR groups without implying Query/Header lists became OR
- [x] **OR-05**: IMEX round-trips assert groups on schemaVersion 1; documentation states older/unknown shapes must fail loud (not silently strip); automated round-trip coverage exists

## Future Requirements

Deferred beyond v2.2.

### Matching / editor

- **MATCH-F04**: Multipart / non-JSON body matching expansion
- **MATCH-F05**: OpenAPI import emits `JSON_ASSERT` drafts from schema
- **MATCH-F06**: Panel live「真发」to mock plane / WireMock-style Test Requester
- **MATCH-F07**: Full boolean AST / nested OR-AND beyond group list
- **MATCH-F08**: Near-miss distance ranking / “why not this branch” deep debug

### Carried tech debt

- **OPS-F01**: Podman local image build
- **IMEX-F01**: Multi-sibling MERGE UX
- **TRY-F01**: Optional request snapshot on call logs for one-click full replay (body/query/headers)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Panel live send to mock plane | Shared-server side effects; locked out of v2.2 |
| Multipart / non-JSON expansion | MATCH-F04 Future |
| OAS → JSON_ASSERT drafts | MATCH-F05 Future |
| Query/Header lists becoming OR | Keep AND; only body assert groups OR |
| AUTH / PROXY / STATE / NOTIF | Separate product tracks |
| Embedding WireMock/MockServer | Engine ownership constraint |
| New npm/Maven deps for try-match | Research: reuse admin API + Ant Design |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| STUDIO-01 | Phase 17 | Complete |
| STUDIO-02 | Phase 17 | Complete |
| STUDIO-03 | Phase 17 | Complete |
| TRY-01 | Phase 18 | Complete |
| TRY-02 | Phase 18 | Complete |
| TRY-03 | Phase 18 | Complete |
| TRY-04 | Phase 18 | Complete |
| TRY-05 | Phase 18 | Complete |
| OR-01 | Phase 19 | Complete |
| OR-02 | Phase 19 | Complete |
| OR-03 | Phase 19 | Complete |
| OR-04 | Phase 19 | Complete |
| OR-05 | Phase 19 | Complete |

**Coverage:** 13/13 requirements mapped ✓ (Phases 17–19)

Shipped archives: [v1.0](milestones/v1.0-REQUIREMENTS.md) · [v2.0](milestones/v2.0-REQUIREMENTS.md) · [v2.1](milestones/v2.1-REQUIREMENTS.md)

---
*Requirements mapped: 2026-07-30 — v2.2 roadmap Phases 17–19*
