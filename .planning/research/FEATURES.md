# Feature Research

**Domain:** Self-hosted API mocking & response service (REST/HTTP), team-shared, UI-driven
**Researched:** 2026-06-19
**Confidence:** HIGH

> Scope note: This maps the v1 REST/HTTP feature landscape only. Multi-protocol (WS/MQ/SOAP), auth/crypto simulation, and webhook callbacks are explicitly out of v1 scope (see PROJECT.md) and appear under Future Consideration.

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist. Missing these = product feels incomplete. Every serious competitor (WireMock, Mockoon, MockServer, Beeceptor) ships these. [Confidence: HIGH]

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| CRUD on mock endpoints via UI (method + path) | Core interaction; without it there is no product | MEDIUM | UI form → persisted entity → live route registration. Foundation for everything else |
| Path matching incl. path params + regex | Every tool supports `/users/:id` and regex paths | MEDIUM | Mockoon: regex paths; WireMock: `urlPathPattern`. Need exact, prefix, regex, and templated segments |
| Method matching (GET/POST/PUT/PATCH/DELETE…) | Basic HTTP semantics | LOW | Trivial dimension of the matcher |
| Query / header / body matching | WireMock & Mockoon both match on all of these; users build "different response per request shape" on this | HIGH | Body matching needs equals, contains, JSONPath, regex. This is the heart of the matching engine |
| Match priority / specificity ordering | WireMock has explicit `priority`; specific stub must beat broad fallback | MEDIUM | Deterministic ordering is critical — ambiguous matches are the #1 source of "why did I get the wrong response" bugs |
| Custom response status code | Cannot mock error/edge cases otherwise | LOW | Direct field on response |
| Custom response headers | Content-Type, CORS, auth echo, etc. | LOW | Key-value list; allow templated values |
| Static response body (JSON/text/XML/HTML) | The minimum useful output | LOW | Editor with content-type awareness |
| Configurable response delay | WireMock `withFixedDelay`, Mockoon latency — universal | LOW | Per-response latency; needed for the Core Value ("inject delay") |
| Default / fallback response (no match → 404 or catch-all) | Predictable behavior when nothing matches | LOW | Low-priority catch-all stub pattern |
| Request log / call history viewer | Mockoon "record/logs of all entering requests"; MockServer/WireMock verification — debugging is impossible without it | MEDIUM | Already an Active requirement; table-stakes for a debugging tool |
| Import / export config (JSON) | Backup, sharing, version control; every tool has it | MEDIUM | Define a stable JSON schema for endpoints early; underpins team sharing |
| CORS handling / preflight support | Browser-based callers fail without it | LOW | Auto-OPTIONS handler or per-endpoint CORS toggle |

### Differentiators (Competitive Advantage)

Features that set the product apart. These align directly with the project Core Value and the "self-hosted + team-shared + UI" positioning. [Confidence: HIGH unless noted]

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| Multiple response branches per endpoint w/ rule-based routing | "One endpoint, many responses by request shape" — Mockoon's response rules. Central to Core Value | HIGH | Depends on the matcher; this is where matching + responses converge. The signature feature |
| Template-based dynamic responses (request vars + built-in funcs) | Mockoon/WireMock use Handlebars to echo request data, format dates, gen IDs | MEDIUM | `${request.xxx}` style. Lower barrier than scripting for common cases |
| Faker / random fake-data generation in templates | Mockoon bundles Faker.js; realistic mock payloads without hand-writing them | MEDIUM | Pick a Java faker (e.g. Datafaker) + seed support for reproducibility |
| **Embedded scripting engine (Groovy/JS) for responses** | True differentiator vs Mockoon (templating only); handles logic templates can't express | HIGH | JSR-223 / GraalJS / Groovy. **Sandboxing is mandatory** — see anti-features. Project's dual-track (template + script) is a deliberate edge |
| Live reload — save = instantly active, no restart | Self-hosted tools often need restart; instant apply is a strong UX win and a stated Core Value | MEDIUM | Dynamic route (re)registration on config change; the engine must rebuild matchers in-place |
| DB-persisted config + team sharing | Most OSS tools are file/desktop-local (Mockoon desktop, WireMock JSON files); shared server-side DB config is the positioning wedge vs WireMock Cloud/Mockoon Cloud (paid) | MEDIUM | H2 now, Postgres later via storage abstraction (per PROJECT.md) |
| Fault injection beyond delay (timeout, error codes, malformed/empty response, connection reset) | WireMock fault simulation; resilience testing is a top mocking use case | MEDIUM | Extends the LOW-complexity delay; model as a fault config on the response branch |
| Stateful mocks (scenarios / data buckets) | WireMock scenarios (state machine), Mockoon data buckets — enables multi-step flows (create→read) | HIGH | Powerful but heavy. Strong v1.x candidate, not MVP. Needs a state store + UI |
| Request inspection w/ matched-rule attribution ("why did this match?") | Goes beyond plain logging — shows which branch matched and why; huge debugging value | MEDIUM | Layer onto the request log; record matcher decision trace |
| Proxy / record-and-playback (capture real API → generate mock) | WireMock & Hoverfly core feature; bootstraps mocks from real traffic | HIGH | Defer past v1 — pulls in outbound HTTP, recording, and stub-synthesis complexity |
| OpenAPI import (generate endpoints from spec) | Prism/Microcks/Mockoon support it; design-first teams expect it | HIGH | Strong adoption driver but large surface; v1.x/v2 |

### Anti-Features (Commonly Requested, Often Problematic)

Features that seem good but create problems. [Confidence: HIGH]

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| Unsandboxed scripting (full filesystem/network/JVM access) | "Let me do anything in my mock script" | Severe RCE risk on a shared, server-deployed service; one user's script compromises the team's host | Sandbox the engine (GraalJS with restricted host access, no file/net), timeouts, resource caps, allow-list of helpers |
| Embedding WireMock/MockServer as the runtime library | "Reuse a mature engine, ship faster" | Their data model would reverse-constrain your UI/DB/script/multi-protocol design — explicitly rejected in PROJECT.md Key Decisions | Build a custom engine, *borrow* the matching model & priority concepts |
| Multi-protocol in v1 (WebSocket/MQ/SOAP/gRPC) | "One tool for everything" | Each protocol multiplies matcher/response/transport complexity before the REST core is proven | Nail REST/HTTP first (Out of Scope per PROJECT.md); design the engine with an extension seam |
| Auth/crypto/signature simulation in v1 (JWT, OAuth2, HMAC, AES/RSA) | "Realistic secured-API mocks" | Large, security-sensitive surface that distracts from the core "config → callable" loop | Defer to a later phase (Out of Scope); treat auth headers as plain match dimensions meanwhile |
| Full visual no-code logic builder / flow designer | "Non-technical users want drag-drop logic" | Massive UI investment; v1 audience is devs+QA who accept template/script | Template helpers for the 80% case, scripting for the 20%; skip the flow builder |
| Real-time multi-user collaborative editing (live cursors, CRDT) | "Google-Docs-style co-editing of mocks" | Heavy infra for marginal value; teams rarely edit the same endpoint simultaneously | DB persistence + simple optimistic locking / last-write-wins with change history |
| Per-request arbitrary outbound calls from mock logic | "Let my mock call other services" | Turns the mock server into an SSRF vector and an availability dependency | Keep mocks self-contained; if proxying is needed, do it as a controlled, explicit proxy feature later |
| Unbounded in-memory request log | "Keep all history forever" | Memory growth / OOM on a long-running shared server | Bounded ring buffer or DB-backed log with retention/rotation |

## Feature Dependencies

```
Endpoint CRUD + persistence (DB)
    └──requires──> Storage abstraction (H2 now, Postgres later)

Request Matching Engine (path/method/query/header/body + priority)
    └──requires──> Endpoint CRUD + persistence

Multiple response branches (rule-based routing)
    └──requires──> Request Matching Engine

Static response (status/headers/body)
    └──requires──> Multiple response branches

Fault injection (delay/timeout/error/reset)
    └──enhances──> Static response

Template responses (request vars + Faker)
    └──requires──> Static response (body pipeline)
    └──requires──> Request context model (parsed path/query/header/body)

Scripting engine (Groovy/JS)
    └──requires──> Request context model
    └──requires──> Sandbox + timeout/resource limits   [HARD dependency — do not ship without]

Live reload (no restart)
    └──requires──> Dynamic route registration
    └──requires──> Endpoint CRUD + persistence

Request log / inspection
    └──requires──> Matching Engine (to record matched-branch attribution)

Team sharing
    └──requires──> DB-persisted config
    └──enhances──> Live reload (others see changes without restart)

Import/Export (JSON)
    └──requires──> Stable config schema  (define alongside Endpoint CRUD)

Stateful mocks (scenarios/data buckets)
    └──requires──> Matching Engine + persistence + a state store

OpenAPI import ──enhances──> Endpoint CRUD (bulk-creates endpoints)
Proxy/record  ──enhances──> Endpoint CRUD (auto-generates stubs)

Unsandboxed scripting ──conflicts──> Team-shared server deployment (security)
Embedding WireMock   ──conflicts──> Custom UI/DB/script/multi-protocol control
```

### Dependency Notes

- **Matching Engine requires Endpoint CRUD + persistence:** matchers operate over stored endpoint definitions; the data model must exist first.
- **Multiple response branches requires the Matching Engine:** branch selection *is* a matching decision; routing reuses the same condition evaluator.
- **Template & Scripting both require a Request Context model:** a normalized, parsed view of the request (path params, query, headers, parsed body) must be built before either can reference `${request.*}`.
- **Scripting HARD-requires a sandbox:** on a shared, server-deployed service, unsandboxed scripts are RCE. The sandbox is not optional polish — it gates whether the feature can ship at all.
- **Live reload requires dynamic route registration:** the engine must register/unregister/rebuild routes at runtime rather than at boot; this shapes the engine's internal architecture from day one.
- **Team sharing requires DB persistence and enhances Live reload:** shared DB config is what makes one user's save visible to teammates; live reload makes that propagation feel instant.
- **Stateful mocks conflict with simplicity:** they need a mutable state store and added UI; correct to defer past MVP.
- **Unsandboxed scripting conflicts with team-shared deployment:** the very deployment model (shared server) is what makes loose scripting dangerous.

## MVP Definition

Aligned to Core Value: *open UI → create endpoint with matching + multiple responses + delay/error → instantly callable.*

### Launch With (v1)

Minimum viable product — what's needed to validate the concept.

- [ ] Endpoint CRUD via UI (method + path) — no product without it
- [ ] DB persistence with storage abstraction (H2) — enables team sharing + survives restart
- [ ] Matching engine: path (+params/regex), method, query, header, body, with **priority ordering** — the core differentiating capability
- [ ] Multiple response branches per endpoint, selected by match — the signature Core-Value feature
- [ ] Response status + headers + body (static) — minimum useful output
- [ ] Fault injection: configurable delay + custom error/status codes — explicitly named in Core Value
- [ ] Live reload (save = instantly callable, no restart) — explicitly named in Core Value
- [ ] Request/call log viewer — debugging is part of the core loop; already an Active requirement
- [ ] Template-based dynamic responses (request vars + built-in funcs + Faker) — low-barrier dynamic data; differentiator that's reachable in v1

### Add After Validation (v1.x)

Features to add once core is working.

- [ ] Embedded scripting engine (Groovy/JS) **with sandbox** — trigger: users hit template expressiveness limits; only after sandbox design is solid
- [ ] Extended fault injection (timeout, connection reset, malformed/empty body) — trigger: resilience-testing requests
- [ ] Matched-rule attribution in request inspector ("why this branch?") — trigger: users confused by ambiguous matches
- [ ] Import/Export config JSON — trigger: backup/version-control/sharing-across-instances demand
- [ ] Stateful mocks (scenarios / data buckets) — trigger: multi-step flow (create→read) use cases
- [ ] Postgres backend via the existing storage abstraction — trigger: scale/concurrency beyond H2

### Future Consideration (v2+)

Features to defer until product-market fit is established.

- [ ] OpenAPI import/export — large surface; defer until core engine is stable
- [ ] Proxy / record-and-playback — pulls in outbound HTTP + stub synthesis; defer
- [ ] Multi-protocol (WebSocket / MQ / SOAP / gRPC) — Out of Scope per PROJECT.md
- [ ] Auth / crypto / signature simulation — Out of Scope per PROJECT.md
- [ ] Webhook / async callbacks — Out of Scope per PROJECT.md

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Endpoint CRUD via UI | HIGH | MEDIUM | P1 |
| DB persistence + storage abstraction | HIGH | MEDIUM | P1 |
| Matching engine (multi-dimension + priority) | HIGH | HIGH | P1 |
| Multiple response branches (routing) | HIGH | HIGH | P1 |
| Static response (status/headers/body) | HIGH | LOW | P1 |
| Delay + error/status fault injection | HIGH | LOW | P1 |
| Live reload (no restart) | HIGH | MEDIUM | P1 |
| Request/call log viewer | HIGH | MEDIUM | P1 |
| Template responses + Faker | HIGH | MEDIUM | P1/P2 |
| Scripting engine (sandboxed) | MEDIUM | HIGH | P2 |
| Extended fault injection (timeout/reset/malformed) | MEDIUM | MEDIUM | P2 |
| Matched-rule attribution inspector | MEDIUM | MEDIUM | P2 |
| Import/Export JSON | MEDIUM | MEDIUM | P2 |
| Stateful mocks (scenarios/data buckets) | MEDIUM | HIGH | P2 |
| Postgres backend | MEDIUM | LOW | P2 |
| OpenAPI import/export | MEDIUM | HIGH | P3 |
| Proxy / record-playback | MEDIUM | HIGH | P3 |
| Multi-protocol | LOW (v1) | HIGH | P3 |
| Auth/crypto simulation | LOW (v1) | HIGH | P3 |
| Webhook callbacks | LOW (v1) | MEDIUM | P3 |

**Priority key:**
- P1: Must have for launch
- P2: Should have, add when possible
- P3: Nice to have, future consideration

## Competitor Feature Analysis

| Feature | WireMock (OSS) | Mockoon | Our Approach |
|---------|----------------|---------|--------------|
| Request matching | URL/regex/JSONPath/XPath, headers, query, cookies, form & path params, AND/OR, body equality | Path (regex), method, headers, query, body via response rules | Multi-dimension (path/method/query/header/body) + explicit priority; borrow WireMock's model, expose in UI |
| Response priority | Explicit `priority` integer; specific beats broad fallback | Rule order + fallback | First-class priority/specificity ordering, deterministic; shown in UI |
| Dynamic responses | Handlebars response templating (transformer-enabled) | Handlebars + Faker.js v9 + custom/request/response helpers | **Dual-track**: templates+Faker (low barrier) AND sandboxed scripting (full logic) — our edge |
| Stateful behavior | Scenarios (state machine, per-process; shared only in Cloud) | Data buckets (persisting key-value, `setData`) | Defer to v1.x; DB-backed state store (shared by default, unlike WireMock OSS) |
| Fault injection | Fixed delay, timeouts, error codes, bad/empty response, connection reset | Latency, custom status | Delay + error in MVP; timeout/reset/malformed in v1.x |
| Live reload | JSON file reload / admin API | Auto on save (desktop) | Save in UI → instant route rebuild, no restart — core promise |
| Persistence & sharing | JSON files; shared state is Cloud (paid) | Desktop-local files; sync is Cloud (paid) | **Server DB config shared by team out-of-the-box** — positioning wedge vs both |
| Request logging/inspection | Request journal + verification API | Logs of all entering/forwarded requests | Log viewer + matched-branch attribution (debugging-first) |
| Record/proxy | Record-and-playback proxying | Proxy forwarding + recording | Out of v1 scope; v2 consideration |
| OpenAPI / spec import | Cloud native import | Import/export OpenAPI | v1.x/v2; not MVP |
| Deployment model | JAR / Docker / WAR / K8s | Desktop app + CLI + Cloud | Self-hosted server (Spring Boot, JDK 21), browser-accessed, team-shared |

*Also referenced: MockServer (expectation DSL + verification + proxy), Hoverfly (Go capture/replay + middleware), Prism (OpenAPI-first mock + validation), Microcks (contract-driven, multi-protocol), Beeceptor (instant cloud endpoints + rules), Postman mock servers (hosted mocks from collections, sharing).*

## Sources

- WireMock docs — Overview, Advanced Stubbing, Response Templating, Stateful Behaviour, Service Virtualization (wiremock.org/docs, docs.wiremock.io) [HIGH]
- Mockoon docs — Templating overview, Faker.js helpers, Data buckets, GitHub README (mockoon.com/docs, github.com/mockoon/mockoon) [HIGH]
- MockServer — feature overviews via comparison articles & libhunt (mock-server.com positioning) [MEDIUM]
- Hoverfly / Prism / Microcks / Beeceptor / Postman — comparison analyses: ASOasis API Mocking Tools Compared (2026-04), DEV.to service-virtualization selection, theaiops Top-10 tools, Grokipedia "Comparison of API simulation tools" [MEDIUM]
- Project constraints & Core Value — `.planning/PROJECT.md` (mock-board) [HIGH]

---
*Feature research for: Self-hosted REST/HTTP API mocking & response service*
*Researched: 2026-06-19*
