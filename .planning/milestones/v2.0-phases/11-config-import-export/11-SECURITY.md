---
phase: 11
slug: config-import-export
status: verified
threats_open: 0
asvs_level: 1
created: 2026-07-24
---

# Phase 11 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Aggregated from 11-01…11-09 PLAN `<threat_model>` blocks. ASVS L1 verification 2026-07-24 (State B — no prior SECURITY.md).

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|----------------|
| Admin client → POST `/api/import-export/export` | Untrusted endpointIds / anonymize flags | ExportRequest → ConfigPackageDocument (+ scripts/UUIDs) |
| Admin client → POST `/api/import-export/preview` | Untrusted package JSON (script bodies, huge payloads) | PreviewRequest.document |
| Admin client → POST `/api/import-export/import` | Untrusted bulk write to DB + LIVE mock plane | ImportRequest (strategy, resolutions, document) |
| Config → `ImexProperties.maxBytes` | Operator-tunable DoS bound | `mock.imex.max-bytes` (default 10 MiB) |
| Admin client → ProblemDetail | Error surface must not leak stacks | ImportValidationException → RFC 7807 |
| Import transaction → RouteRegistry | Post-commit LIVE behavior | `rebuild()` after successful apply |
| REPLACE Modal → REPLACE import | Accidental wipe risk | Confirm word「替换」+ optional backup |
| Browser file/paste → client JSON parse | UX-only parse; server remains authority | Local state → preview/import API |
| Blob download → operator disk | Exported packages may contain scripts | Content-Disposition attachment JSON |
| E2E browser → admin + mock planes | Test-only full-stack path | Playwright fixtures |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-11-01 | Tampering | unsupported-schema.json fixture | low | accept | Fixture only; production reject in preview/import (T-11-07) | closed |
| T-11-02 | Tampering | ConfigPackageDocument / MockConfig | medium | mitigate | `@JsonIgnoreProperties(ignoreUnknown=false)`; schemaVersion gate; Bean Validation; `BranchConfigValidator` on import | closed |
| T-11-03 | Denial of Service | ImexProperties.maxBytes | high | mitigate | Default 10 MiB (`application.yml` / `ImexProperties`); `PAYLOAD_TOO_LARGE` via `ImportValidationException` on preview + import | closed |
| T-11-03b | Denial of Service | preview size gate | high | mitigate | `enforceMaxBytes` before schema/branch validate on preview; residual early-reject gap accepted (AR-11-07 / WR-02) | closed |
| T-11-04 | Information Disclosure | GlobalExceptionHandler | low | mitigate | ProblemDetail mapping without stack traces; `server.error.include-stacktrace=never` | closed |
| T-11-05 | Information Disclosure | export anonymize=false | medium | accept | Default preserve IDs for H2→PG (D-03); anonymize option for share; no auth in v2.0 | closed |
| T-11-06 | Spoofing | open admin export | medium | accept | Same as other `/api`; AUTH deferred; deployment-layer auth | closed |
| T-11-06b | Spoofing | open admin UI | medium | accept | No RBAC in v2.0; same as other admin pages | closed |
| T-11-07 | Tampering | schemaVersion / unknown keys | medium | mitigate | Accept only `schemaVersion==1`; reject unknown top-level keys; `ImportValidationException` | closed |
| T-11-08 | Elevation of Privilege | imported script in preview | medium | mitigate | Preview validates structure only (no GraalJS/Handlebars exec); sandbox remains on mock dispatch | closed |
| T-11-09 | Tampering | REPLACE wipe | high | mitigate | Explicit `strategy=REPLACE`; transactional all-or-nothing; UI confirm + backup (T-11-09b) | closed |
| T-11-09b | Tampering | REPLACE Modal | high | mitigate | Exact confirm word「替换」(D-09); optional backup download (D-12); danger Alert | closed |
| T-11-10 | Tampering | malicious script/headers in package | high | mitigate | `BranchConfigValidator` (+ header CRLF checks) on import validate-all; GraalJS sandbox on execution | closed |
| T-11-11 | Denial of Service | large import | high | mitigate | `enforceMaxBytes` before apply writes | closed |
| T-11-12 | Repudiation | bulk import | low | accept | No audit log in v2.0 IMEX scope | closed |
| T-11-13 | Tampering | accidental log wipe | medium | mitigate | REPLACE uses `endpointRepository.deleteAllInBatch()` only; ApiTest asserts `request_log` retained | closed |
| T-11-14 | Tampering | client-side JSON parse | medium | mitigate | Client parse for UX only; server remains authority for schema/validation | closed |
| T-11-15 | Tampering | client-only guards | medium | mitigate | Server still validates package; UI guards are defense-in-depth | closed |
| T-11-16 | Tampering | E2E fixtures | low | accept | Test-only data; production mitigations in 11-02…11-06 | closed |
| T-11-SC | Tampering | npm/pip/cargo installs | high | accept | No new package-manager deps in Phase 11 plans | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`*
*Disposition: mitigate (implementation required) · accept (documented risk) · transfer (third-party)*

### Mitigation evidence (ASVS L1)

| Threat | Evidence |
|--------|----------|
| T-11-02 / T-11-07 | `ConfigPackageDocument.java` (`ignoreUnknown=false`, `CURRENT_SCHEMA_VERSION=1`); `enforceSchemaVersion` in `ImportExportService` / `ImportTransactionApplier`; `ImportExportApiTest` unsupported-schema |
| T-11-03 / T-11-03b / T-11-11 | `ImexProperties.maxBytes` default 10_485_760; `application.yml` `mock.imex.max-bytes`; `enforceMaxBytes` → `CODE_PAYLOAD_TOO_LARGE`; handler test maps ProblemDetail |
| T-11-04 | `GlobalExceptionHandler.handleImportValidation`; `server.error.include-stacktrace=never` |
| T-11-08 | `previewPackage` → size/schema/`lightValidateEndpoints` only; no script engine calls |
| T-11-09 | `ImportRequest.strategy` required; `applyReplace` only on `REPLACE`; `@Transactional` applier; rebuild after commit |
| T-11-09b | `ConfigMigrationPage.tsx` confirmWord === `替换`; backup checkbox; danger Modal/Alert |
| T-11-10 | `validateAllEndpoints` → `branchConfigValidator.validate`; `BranchConfigValidator` CRLF on header names |
| T-11-13 | `applyReplace` → `endpointRepository.deleteAllInBatch()`; `ImportExportApiTest` log count/id retained after REPLACE |
| T-11-14 / T-11-15 | UI calls `/preview` + `/import`; server re-validates document |

### Unregistered flags (advisory — from 11-REVIEW.md)

| Flag | Maps to | Notes |
|------|---------|-------|
| WR-01 sticky `newForImport` | ID preserve / MERGE integrity | `@PostLoad` clears flag; no `@PostPersist` — in-batch MERGE OVERWRITE can re-`persist`. Correctness bug, not a declared STRIDE gap. Track for fix; not counted in `threats_open`. |
| WR-02 late max-bytes | T-11-03 / T-11-03b | Size gate runs after Jackson deserialize (re-serialize check). Primary PAYLOAD_TOO_LARGE control present; early Content-Length/container bound deferred → AR-11-07. |
| WR-03 REPLACE UI Shows | T-11-09b residual UX | Confirm word + wipe Alert present; conflict Selects still shown though REPLACE ignores resolutions. UX confusion; declared wipe mitigations intact. |

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-11-01 | T-11-01 | Fixture documents unsupported schema for tests only | plan 11-01 | 2026-07-24 |
| AR-11-02 | T-11-05 | Default ID preserve needed for H2→PG migration; anonymize available for share | plan 11-04 | 2026-07-24 |
| AR-11-03 | T-11-06 / T-11-06b | Admin plane unauthenticated in v2.0 product scope; deploy-layer protection | plans 11-04, 11-07 | 2026-07-24 |
| AR-11-04 | T-11-12 | Bulk import audit logging out of IMEX v2.0 scope | plan 11-06 | 2026-07-24 |
| AR-11-05 | T-11-16 | E2E fixture packages are test-only | plan 11-09 | 2026-07-24 |
| AR-11-06 | T-11-SC | No new npm/Maven coordinates introduced in Phase 11 | plans 11-01…11-09 | 2026-07-24 |
| AR-11-07 | T-11-03b / WR-02 | Post-deserialize `enforceMaxBytes` + 10 MiB default bound accepted for v2.0; servlet/Content-Length early reject deferred as defense-in-depth hardening | gsd-secure-phase | 2026-07-24 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-07-24 | 20 | 20 | 0 | gsd-secure-phase (ASVS L1, State B from PLAN threat_model; register_authored_at_plan_time=true) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-07-24
