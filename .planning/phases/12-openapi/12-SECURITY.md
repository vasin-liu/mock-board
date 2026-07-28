---
phase: 12
slug: openapi
status: verified
threats_open: 0
asvs_level: 1
created: 2026-07-28
---

# Phase 12 — Security

> Per-phase security contract: threat register, accepted risks, and audit trail.
> Aggregated from 12-01…12-08 PLAN `<threat_model>` blocks. ASVS L1 verification 2026-07-28 (State B — no prior SECURITY.md). `register_authored_at_plan_time: true`.

---

## Trust Boundaries

| Boundary | Description | Data Crossing |
|----------|-------------|----------------|
| Admin client → POST `/api/openapi/preview` | Untrusted OAS document (JSON/YAML, remote `$ref`, huge payload) | `OpenApiPreviewRequest.content` |
| Admin client → POST `/api/openapi/import` | Untrusted document + selections → DB + LIVE mock plane | `OpenApiImportRequest` |
| Document → `OpenApiDocumentGate` | Version sniff, maxBytes, SSRF-safe parse | UTF-8 bytes → `OpenAPI` model |
| Gate → `OpenAPIParser.readContents` | No remote fetch | ParseOptions + empty remote allowlist |
| Mapper → MockConfig drafts | Schema examples become STATIC bodies only | No GraalJS / Handlebars on import |
| Import applier → DB | Selected ops create/overwrite endpoints | `@Transactional` validate-all-then-write |
| Import service → `RouteRegistry` | Post-commit LIVE behavior | `rebuild()` after applier returns |
| Admin SPA `/openapi` | Deep-link + upload/paste UX | Client parse for UX; server re-parses |
| Browser → SpaFallback `/openapi` | SPA deep-link | forward to `index.html` |
| E2E / LiveIT → admin + mock planes | Test-only full-stack path | Mini petstore fixtures |

---

## Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation | Status |
|-----------|----------|-----------|----------|-------------|------------|--------|
| T-12-01 | Tampering | pom.xml swagger-parser | high | mitigate | Pin `swagger-parser:2.1.45`; no swagger-inflector | closed |
| T-12-02 | Information Disclosure | external `$ref` | high | mitigate | `readContents` only; fail unresolved external refs (plans 12-02/12-04) | closed |
| T-12-03 | Denial of Service | oversized fixtures | low | accept | Fixtures small; maxBytes in gate | closed |
| T-12-10 | Denial of Service | OpenApiDocumentGate maxBytes | high | mitigate | UTF-8 length vs `ImexProperties.maxBytes` before parse (D-20); residual late-gate → AR-12-07 | closed |
| T-12-11 | Information Disclosure | remote `$ref` resolution | high | mitigate | `readContents`; `setSafelyResolveURL(true)`; empty allowlist; unit tests | closed |
| T-12-12 | Elevation of Privilege | Swagger2 auto-upgrade | medium | mitigate | Explicit sniff reject `swagger` key before parser (D-19) | closed |
| T-12-13 | Denial of Service | YAML alias bombs | medium | mitigate | maxBytes + parser defaults; prefer SafeConstructor hardening (IN-01 advisory) | closed |
| T-12-20 | Denial of Service | SchemaExampleGenerator recursion | medium | mitigate | Max depth 8 + cycle→null; unit tests | closed |
| T-12-21 | Tampering | generated bodyMode | high | mitigate | Force `BodyMode.STATIC` only (D-11); never script/template on import | closed |
| T-12-22 | Spoofing | servers URL prefix | medium | mitigate | Ignore `servers`; paths from paths map (D-07) | closed |
| T-12-30 | Denial of Service | preview endpoint | high | mitigate | Gate maxBytes before parse; shared with T-12-10 | closed |
| T-12-31 | Information Disclosure | SSRF via `$ref` | high | mitigate | Same as T-12-11; preview path uses DocumentGate | closed |
| T-12-32 | Tampering | accidental write in preview | high | mitigate | `preview()` never calls repository save; ApiTest asserts no insert | closed |
| T-12-40 | Tampering | partial batch write | high | mitigate | Dedicated `@Transactional` applier; rollback on validation failure (D-16) | closed |
| T-12-41 | Tampering | rebuild inside tx | high | mitigate | `routeRegistry.rebuild()` only after applier returns (D-21) | closed |
| T-12-42 | Tampering | bodyMode script via OAS | high | mitigate | Mapper STATIC-only; branches re-validated before save | closed |
| T-12-43 | Denial of Service | oversized import | high | mitigate | Re-run DocumentGate maxBytes on import content | closed |
| T-12-50 | Information Disclosure | openapi.ts error bodies | low | accept | Display server ProblemDetail only | closed |
| T-12-51 | Spoofing | missing SpaFallback | medium | mitigate | `SpaFallbackConfig` forwards `/openapi` like `/migration` | closed |
| T-12-60 | Tampering | client-edited drafts as SoT | medium | mitigate | Pass-through content; server re-parses on import (D-02) | closed |
| T-12-61 | Information Disclosure | error Alert detail | low | accept | Display server ProblemDetail only | closed |
| T-12-70 | Information Disclosure | E2E fixtures in repo | low | accept | Mini petstore only; no secrets | closed |
| T-12-71 | Denial of Service | E2E oversized upload | low | accept | Journey uses small paste | closed |
| T-12-SC | Tampering | npm/pip/cargo installs | high | accept | No new package-manager installs beyond pinned swagger-parser (T-12-01) | closed |

*Status: open · closed · open — below high threshold (non-blocking)*
*Severity: critical > high > medium > low — only open threats at or above `workflow.security_block_on` (high) count toward `threats_open`*
*Disposition: mitigate · accept · transfer*

### Mitigation evidence (ASVS L1)

| Threat | Evidence |
|--------|----------|
| T-12-01 | `pom.xml` `swagger-parser` `2.1.45`; no inflector dependency |
| T-12-02 / T-12-11 / T-12-31 | `OpenApiDocumentGate`: `readContents`, `setSafelyResolveURL(true)`, no `readLocation`; `OpenApiDocumentGateTest` |
| T-12-10 / T-12-30 / T-12-43 | `imexProperties.getMaxBytes()` → `CODE_PAYLOAD_TOO_LARGE`; shared `ImexProperties` default 10 MiB |
| T-12-12 | Sniff rejects `swagger` key; `rejectSwagger2` tests |
| T-12-20 | `SchemaExampleGenerator` `MAX_REF_DEPTH` / cycle stack; unit suite |
| T-12-21 / T-12-42 | `OpenApiOperationMapper` emits `BodyMode.STATIC` only |
| T-12-22 | Mapper ignores servers (D-07); path from OAS paths map |
| T-12-32 | `OpenApiImportService.preview` javadoc + no `save`; ApiTest no-insert |
| T-12-40 | `OpenApiImportTransactionApplier` `@Transactional` |
| T-12-41 | `OpenApiImportService.importOpenApi` → apply then `rebuild()` |
| T-12-51 | `SpaFallbackConfig` `/openapi` → `forward:/index.html` |
| T-12-60 | UI sends raw content; server gate+map on import |

### Unregistered flags (advisory — from 12-REVIEW.md)

| Flag | Maps to | Notes |
|------|---------|-------|
| WR-01 partial OVERWRITE on duplicate method+path | Correctness / multi-row LIVE | Not a declared STRIDE entry; siblings may stay stale. Track for product fix; not counted in `threats_open`. |
| WR-02 UI “数据库未更改” after post-commit rebuild failure | Integrity messaging | Rebuild is outside TX by design (T-12-41). Misleading copy; residual UX → track; mitigations for TX/rebuild order intact. |
| WR-03 late max-bytes | T-12-10 / T-12-30 / T-12-43 | Same class as Phase 11 WR-02 / AR-11-07: gate after Jackson deserialize. Primary PAYLOAD_TOO_LARGE present; early Content-Length bound deferred → AR-12-07. |
| IN-01 YAML `new Yaml().load` | T-12-13 | Prefer explicit SafeConstructor; maxBytes remains primary DoS bound. |
| IN-03 `$ref` message heuristic | T-12-11 | Defense-in-depth only; SSRF control is allowlist + readContents. |

---

## Accepted Risks Log

| Risk ID | Threat Ref | Rationale | Accepted By | Date |
|---------|------------|-----------|-------------|------|
| AR-12-01 | T-12-03 | Fixtures intentionally small; production bound is maxBytes | plan 12-01 | 2026-07-28 |
| AR-12-02 | T-12-50 / T-12-61 | Client shows sanitized ProblemDetail only | plans 12-06, 12-07 | 2026-07-28 |
| AR-12-03 | T-12-70 / T-12-71 | E2E uses mini petstore; no secrets / oversized uploads | plan 12-08 | 2026-07-28 |
| AR-12-04 | T-12-SC | No additional npm/pip/cargo beyond audited Maven pin | plans 12-01…12-08 | 2026-07-28 |
| AR-12-05 | T-12-13 residual | YAML sniff uses SnakeYAML defaults within maxBytes; SafeConstructor hardening deferred | gsd-secure-phase | 2026-07-28 |
| AR-12-06 | WR-01 / WR-02 | Advisory correctness/UX residuals; not blocking high STRIDE gaps | gsd-secure-phase | 2026-07-28 |
| AR-12-07 | T-12-10 / WR-03 | Post-deserialize maxBytes + 10 MiB default accepted for v2.0 (parity with AR-11-07); servlet/Content-Length early reject deferred | gsd-secure-phase | 2026-07-28 |

*Accepted risks do not resurface in future audit runs.*

---

## Security Audit Trail

| Audit Date | Threats Total | Closed | Open | Run By |
|------------|---------------|--------|------|--------|
| 2026-07-28 | 24 | 24 | 0 | gsd-secure-phase (ASVS L1, State B from PLAN threat_model; register_authored_at_plan_time=true; L1 short-circuit) |

---

## Sign-Off

- [x] All threats have a disposition (mitigate / accept / transfer)
- [x] Accepted risks documented in Accepted Risks Log
- [x] `threats_open: 0` confirmed
- [x] `status: verified` set in frontmatter

**Approval:** verified 2026-07-28
