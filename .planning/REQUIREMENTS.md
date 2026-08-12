# Requirements: mock-board v2.4

**Defined:** 2026-08-09
**Core Value:** 打开 UI 就能新建一个接口——设置匹配规则、配置多个响应分支、注入延迟/错误，保存后立刻就能被调通。
**Milestone:** v2.4 Multipart Matching + Log Near-Miss

## v2.4 Requirements

### Multipart Matching (MPART)

- [x] **MPART-01**: User can configure multipart field rules on a branch (field name + present/equals/contains; file fields: present, optional filename)
- [x] **MPART-02**: Mock plane matches `multipart/form-data` requests by those field rules (no silent soft-miss from null body snapshot)
- [x] **MPART-03**: When a multipart field rule fails, user-facing diagnose text is in Chinese (usable by try-match / near-miss)
- [x] **MPART-04**: Engine enforces hard caps on part count and part/total bytes; full binary file equality is not required for match
- [x] **MPART-05**: IMEX round-trips multipart rules additively (schemaVersion 1); unknown body match types fail loud
- [x] **MPART-06**: Matching Studio lets user edit multipart field rules with Chinese summary/help

### Try-match (TRY)

- [x] **TRY-01**: Try-match evaluate path accepts multipart samples and uses the same match semantics as the live mock plane

### Call-log Near-Miss (LOGN)

- [x] **LOGN-01**: Call-log detail shows near-miss isomorphic with the try-match panel (shared UI component)
- [x] **LOGN-02**: Near-miss is recomputed on expand (not persisted on `request_log`) and never changes `BranchSelector` / live winners
- [x] **LOGN-03**: When snapshot is missing, truncated, or multipart-opaque, UI shows an honesty warning instead of implying a complete diagnosis

## Future Requirements

### Matching extensions

- **MATCH-F05**: OpenAPI → JSON_ASSERT drafts
- **MATCH-F07**: Full boolean AST / nested OR-AND across dimensions
- **MATCH-F04-EXT**: text / raw / XML non-JSON body match types (beyond multipart)

### Diagnostics

- **NEAR-F01**: Always-on near-miss in mock 404 response bodies
- **LOGN-F01**: Persist near-miss JSON on request_log (rejected for v2.4; revisit only with strong retention rationale)

### Ops / IMEX

- **OPS-F01**: Podman local image build
- **IMEX-F01**: Multi-sibling MERGE UX

## Out of Scope

| Feature | Reason |
|---------|--------|
| Full binary file content equality | Shared-server DoS / flaky fixtures; v2.4 matches presence/filename (+ text fields) |
| Persist near-miss on `request_log` | Schema bloat + stale ranking; recompute from snapshot instead |
| Near-miss in public mock 404 bodies | Leaks config; changes public contract (NEAR-F01) |
| MATCH-F05 / MATCH-F07 | Separate capability tracks |
| text/raw/XML body types | Explicitly deferred from F04 this milestone |
| Auth / proxy / record-replay | New capability tracks |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| MPART-01 | Phase 24 | Complete |
| MPART-02 | Phase 23 | Complete |
| MPART-03 | Phase 23 | Complete |
| MPART-04 | Phase 23 | Complete |
| MPART-05 | Phase 23 | Complete |
| MPART-06 | Phase 24 | Complete |
| TRY-01 | Phase 24 | Complete |
| LOGN-01 | Phase 25 | Complete |
| LOGN-02 | Phase 25 | Complete |
| LOGN-03 | Phase 25 | Complete |

**Coverage:**

- v2.4 requirements: 10 total
- Mapped to phases: 10
- Unmapped: 0

---
*Requirements defined: 2026-08-09*
*Last updated: 2026-08-09 after roadmap draft*
