# Pitfalls Research

**Domain:** Matching Debug Depth — confirmed live send + panel near-miss + request snapshot (v2.3 on shipped Matching Studio)
**Researched:** 2026-08-04
**Confidence:** HIGH (grounded in shipped `TryMatchService` match-only path, Phase 18 security contract, `RequestLog` no-body storage, dual-port dispatch; WireMock near-miss / Mockoon logging patterns used as contrast only)

> **Milestone scope only:** v2.3 Matching Debug Depth (MATCH-F06, MATCH-F08, TRY-F01). Not a rehash of v2.2 dual-matcher / OR-group / IMEX pitfalls except where live send, near-miss ranking, or snapshots reopen them.
>
> **Delivery waves (prevention owners — align roadmap phases to these):**
> **W1** Confirmed live send (default dry-run; explicit confirm → mock plane) · **W2** Panel near-miss diagnostics (failed-assert / almost-hit summary; no log-detail near-miss) · **W3** Optional request snapshot on call logs (truncate + seed consistency)
>
> **Contrast with v2.2:** v2.2 locked *evaluate-only* and *honest incomplete log seed*. v2.3 deliberately reopens both under guardrails. The rewrite risk is not “build Matching Studio again” — it is **blurring the dry-run / live boundary**, **forking match semantics for ranking**, and **persisting secrets without truncation/seed contracts**.

## Critical Pitfalls

### Pitfall 1: Live send shares the dry-run button / API without a hard side-effect boundary

**What goes wrong:**
「真发」is bolted onto `POST /api/endpoints/try-match` (or the same primary CTA) with a boolean flag. Default flips under pressure, a retry double-submits, or a client bug sets `live=true`. Shared-team mock plane gets delay/timeout/RST/malformed faults, GraalJS/Handlebars execution, and call-log noise. Teammates debugging real traffic see phantom hits; DelayScheduler saturates; trust in Matching Studio collapses.

**Why it happens:**
Phase 18 deliberately omitted `RequestLogWriter` / `DelayScheduler` / `MockDispatchFilter` from `TryMatchService`. The fastest “reuse” is to call the mock dispatcher from admin or add `execute=true`. UX reuses one green「运行」button; confirmation is a checkbox remembered in localStorage. Dry-run harness literature repeatedly shows: scattered conditionals fail — side effects must cross one enforced boundary.

**How to avoid:**
- Keep **evaluate-only** as the default path and primary CTA (locked copy lineage: 试匹配（不发真实请求）). Live send is a **secondary** control with **explicit confirm modal** listing side effects: 写调用日志、可触发延迟/超时/RST/畸形、执行模板/脚本.
- Prefer a **separate admin endpoint** (e.g. `POST /api/endpoints/try-match/live`) or a required `mode: "LIVE"` enum that cannot default via omitted JSON. Never “live if flag missing.”
- Live path must go through the **real mock-plane entry** (HTTP to mock port **or** shared dispatch core used by `MockDispatchFilter`) so faults/logs/render match production — but **admin dry-run must never call that path**.
- Server-side: reject live without confirm token / `confirmSideEffects: true` in body; no sticky “always live” server default.
- Tests: dry-run IT still asserts **zero** `request_log` writes and no DelayScheduler interaction; live IT asserts log row + optional fault; UI Vitest asserts confirm gate before live API call.

**Warning signs:**
Single CTA labeled「发送」; `TryMatchService` gains `RequestLogWriter` for “convenience”; confirm is client-only with no server field; Playwright/Vitest only covers dry-run; copy still says「不发真实请求」while live is one click away.

**Phase to address:** **W1** (contract + UX + ITs in the same phase). Do not ship near-miss chrome that looks like “send” before this boundary exists.

---

### Pitfall 2: Live send targets draft config on the live registry (or sibling-route scoring)

**What goes wrong:**
User confirms live send while editing an **unsaved draft**. Implementation either (a) hits mock port with **saved** registry config → live behavior ≠ panel preview, or (b) temporarily mutates shared `RouteRegistry` so the whole team receives draft rules, or (c) uses full multi-endpoint `live` scoring so a sibling higher-priority route steals the request. Shared server becomes a footgun.

**Why it happens:**
Phase 18 drawer default is **draft-first ephemeral single-endpoint** table (`scope=draft`). Live HTTP to mock port can only see **saved** `RoutingTable`. Engineers “fix” the gap by writing draft into the global registry or by POSTing to mock URL without documenting saved-only semantics.

**How to avoid:**
- Product rule (freeze in CONTEXT): **Live send = saved registry only.** If Form dirty / create-mode without save, disable live CTA or force「先保存」; dry-run remains draft-capable.
- Label outcomes: dry-run may say「未保存草稿」; live must say「已保存配置 · mock 面」.
- Do **not** hot-patch `RouteRegistry` for panel experiments. Save → rebuild snapshot → then live send.
- Drawer must not default live to multi-route `scope=live` sibling overlay (Phase 18 D-05); if offered later, separate explicit mode with warning.
- Parity tests: after save, dry-run `branchId` ≡ live-send log `branchId` ≡ direct mock-port hit for same sample.

**Warning signs:**
Live enabled on dirty form; live API accepts draft payload and mutates global registry; docs claim “preview then send” without save step; create-mode live send invents ephemeral routes visible to others.

**Phase to address:** **W1**.

---

### Pitfall 3: Near-miss ranking forks match semantics (second scorer / always-on distance)

**What goes wrong:**
To show “差一点的分支,” implementers add a **distance / weighted scorer** on the hot path (WireMock-style `MatchResult.getDistance` baked into every match). Short-circuit boolean matching is replaced by “evaluate all criteria for ranking.” Winner selection drifts from `BranchSelector` + `BRANCH_ORDER`; try-match “near miss #1” is not the branch that would win if one assert were fixed; live traffic still uses boolean short-circuit. Users “fix” the wrong rule and break production configs.

**Why it happens:**
WireMock near-miss is powered by continuous **distance** computed during matching — community issues (#1817, #1611) show this prevents early exit and hurts performance. mock-board’s engine is **boolean** (`QueryMatcher` / `HeaderMatcher` / `BodyMatcher` + `BranchScorer.BRANCH_ORDER`). Copying WireMock’s distance into Stage-2 selection is the semantic fork v2.2 Pitfall 1 warned about, reopened for diagnostics.

**How to avoid:**
- **Winner selection unchanged:** live dispatch and dry-run still use existing `matchContext` / `BranchSelector`. Near-miss is an **optional diagnostic projection** after (or beside) boolean match — never changes which branch wins.
- Prefer **explain-failure** over continuous distance: for non-winning enabled branches (cap N, e.g. top 3 by existing `BRANCH_ORDER` among “closest” failures), reuse matcher internals to return **which dimension failed** (query/header/body) and **failed assert / group summary** — same vocabulary as `AttributionBuilder` / OR group narratives.
- If a numeric “closeness” is needed for sorting the panel list only, derive it from **count of failed rule groups** (or first failing dimension) — document that it is **UI ranking, not engine score**. Do not store it on `RequestLog` in v2.3 (log-detail near-miss is out of scope).
- Compute near-miss **only on try-match / miss paths** (or when `includeNearMisses=true`), not on every mock-plane request.
- Golden tests: mutating one assert from fail→pass makes the previously listed near-miss become the boolean winner; ranking helper never overrides `BRANCH_ORDER` for hits.

**Warning signs:**
New `DistanceScorer` used inside `BranchSelector.select`; live latency rises with branch count; panel “推荐分支” differs from dry-run winner when all rules pass; PR cites WireMock near-miss API as drop-in.

**Phase to address:** **W2** (engine diagnostic API + panel). Spike semantics before UI polish. **W1** must not invent a live-send-only near-miss path.

---

### Pitfall 4: Near-miss “evaluate all branches / all asserts” tanks admin UX

**What goes wrong:**
On every try-match (including hits), the service evaluates every branch’s full query/header/`JSON_ASSERT` OR groups “for better diagnostics.” Large bodies + many REGEX/EQ asserts freeze the drawer; shared admin CPU spikes when several engineers debug. OR short-circuit (v2.2) is undone “just for the panel.”

**Why it happens:**
Diagnostics desire fights short-circuit. WireMock’s design evaluates broadly to populate distance; copying that onto mock-board’s try-match default is easy and wrong for a shared server.

**How to avoid:**
- Default try-match: boolean match + attribution for **winner / miss** only (today’s Phase 18 behavior).
- Near-miss: **budgeted** — max N candidate branches, stop per-branch at first failing dimension if only “why failed” is needed; for assert summaries, evaluate failing group details **on miss candidates only**.
- Cap sample body with existing `mock.matching.request-body-max-bytes`; reject oversize with ProblemDetail (already in `TryMatchService`).
- Debounce UI; do not recompute near-miss on every keystroke.
- Load test note: document expected cost (e.g. ≤ N extra body parses per try-match).

**Warning signs:**
Try-match p95 multi-second with 20 branches; `BodyMatcher` called in a nested loop without short-circuit; no `includeNearMisses` flag; Vitest only checks rendering of three fake rows.

**Phase to address:** **W2**.

---

### Pitfall 5: Request snapshot stores secrets/PII with no opt-in, redaction, or retention story

**What goes wrong:**
TRY-F01 adds `request_body` / headers / query columns and defaults **on**. Shared H2/PostgreSQL accumulates Authorization tokens, cookies, passwords in JSON bodies, phone numbers. Call-log UI and try-match seed become a credential dump for anyone with admin access. DB grows until disk/backup pain. Contradicts `RequestLog` javadoc (v1: bodies never stored; LAN debugging assumption) without an explicit new trust decision.

**Why it happens:**
“One-click full replay” pressures full fidelity. Mockoon warns full transaction logging fills disks; redacts sensitive **headers** in exported logs. Teams confuse “optional” with “always useful, default true.” Header-only redaction misses body passwords (common incident pattern).

**How to avoid:**
- **Opt-in at capture:** global and/or per-endpoint flag `storeRequestSnapshot` default **false**. UI copy warns: 可能含密钥与个人信息.
- **Hard body cap** (product target e.g. 64KB) + keep/extend `requestBodyTruncated` + size bytes; never “store unlimited then truncate in UI only.”
- **Header redaction allowlist/denylist** at write time (minimum: `Authorization`, `Proxy-Authorization`, `Cookie`, `Set-Cookie`, common API key headers) — redact before persist (Mockoon-style). Document that **bodies are not field-redacted** in v2.3 unless explicitly scoped — prefer truncate + opt-in over false security.
- **Retention:** reuse/extend log retention/purge job; snapshots must be deleted with parent rows; document backup exposure.
- Admin API: snapshot fields omitted from list endpoints by default; detail fetch only when stored.
- Security tests: with flag off, columns null; with flag on, Authorization value not persisted plaintext; truncated flag true when over cap.

**Warning signs:**
Flyway adds `CLOB body` with default-on capture; list logs returns full bodies; no truncated flag on seed; “we’ll redact later” in PR description.

**Phase to address:** **W3** (schema + writer + UI opt-in + seed). Do not enable capture as a silent side effect of **W1** live send (live send may write logs under existing policy; snapshot remains opt-in).

---

### Pitfall 6: Truncation / completeness flags diverge across live log, seed, and dry-run

**What goes wrong:**
Snapshot stores truncated body but try-match seed treats it as complete → replay misses the branch that live traffic hit (or the reverse). `requestBodyTruncated=true` today means “body was large at dispatch” **without** storing body; after TRY-F01 the same flag means “stored body was cut.” UI Alert from Phase 18 (`调用日志仅保存方法与路径…`) goes stale or lies. Users file “matching broken” bugs.

**Why it happens:**
Phase 18 D-08/D-09: honest **partial** seed (method/path only) + Chinese Alert. TRY-F01 changes the completeness matrix (none / headers+query / body truncated / body full) but UIs keep a single warning. Live send creates new log rows that may or may not include snapshots depending on flag timing.

**How to avoid:**
- Define a **seed completeness contract** (enum or structured warnings): e.g. `METHOD_PATH_ONLY` | `HEADERS_QUERY` | `BODY_PARTIAL` | `BODY_FULL`. Server emits `warnings[]` / `seedCompleteness` on log DTO; TryMatchPanel branches Alert copy — do not hardcode Phase 18 string forever.
- When `requestBodyTruncated`, **disable one-click “完整回放” confidence** or auto-check「结果可能与线上不一致」; still allow seed of available bytes with explicit warning.
- Same truncation constant for dispatch capture and try-match max bytes where feasible; document if caps differ (`request-body-max-bytes` vs snapshot 64KB).
- Live-send-created logs must set the same flags as external mock-port traffic (no special “panel” completeness).
- Tests: truncated snapshot → seed API returns warning; panel shows Alert; full snapshot → no incomplete Alert; flag-off → Phase 18 behavior preserved.

**Warning signs:**
Single boolean `hasBody`; replay always enabled; Alert text still claims “仅方法与路径” after snapshots ship; live-send logs missing truncated flag.

**Phase to address:** **W3** (contract); **W1** live-send logs must use existing writer flags correctly so W3 does not special-case panel rows.

---

## Moderate Pitfalls

### Pitfall 7: Confirm UX theater (client-only confirm / accidental double live)

**What goes wrong:**
Modal confirm not tied to server; Enter key / double-click fires two live requests (two log rows, double fault delay). Users think confirm “did nothing” and click again.

**How to avoid:**
- Server requires explicit live mode field; UI disables CTA while in-flight; confirm modal summarizes target URL/port, method/path, dirty-state block.
- Idempotency optional (request id) — at least debounce + disable.

**Warning signs:**
No in-flight guard; confirm state in React only.

**Phase to address:** **W1**.

---

### Pitfall 8: Near-miss shown in call-log detail “because we already computed it”

**What goes wrong:**
Scope creep: MATCH-F08 was narrowed to **panel only**. Persisting near-miss blobs on `request_log` or rendering them on CallLogsPage explodes storage and couples ranking to every request.

**How to avoid:**
- Hard out-of-scope gate in CONTEXT/REQUIREMENTS; try-match response field only; no Flyway for near-miss.
- If engineers want log near-miss later, separate milestone.

**Warning signs:**
Call log JSON column `near_misses`; CallLogsPage PR in same milestone.

**Phase to address:** Milestone scope lock; enforce in **W2**.

---

### Pitfall 9: Live send via browser cross-origin to mock port (CORS / wrong host)

**What goes wrong:**
SPA calls mock port directly from the browser; CORS fails, cookies leak, or users hit `localhost` mock while team server admin points elsewhere. “真发” appears broken; people bypass via curl and blame the product.

**How to avoid:**
- Prefer **admin-proxied live send** (server performs mock-plane dispatch or loopback HTTP to configured mock base URL) so the browser stays on admin origin.
- If browser-direct is chosen, document mock CORS and base URL from server config — do not hardcode ports in UI.
- Show resolved target base URL in confirm modal.

**Warning signs:**
UI `fetch('http://localhost:8081/...')`; no config-driven mock base; CORS tickets after release.

**Phase to address:** **W1**.

---

### Pitfall 10: Snapshot opt-in ignored on live-send path (“debug must store body”)

**What goes wrong:**
Live send always persists full body “so the panel can replay,” bypassing the global/endpoint opt-in. Quietly converts every confirmed send into a secret store.

**How to avoid:**
- One write path in `RequestLogWriter` / dispatch finalize — panel live and external clients identical policy.
- Live send response may return **ephemeral** body echo for that response only without persisting when snapshot off.

**Warning signs:**
`if (source == PANEL_LIVE) storeBody=true`; tests only cover external traffic flag.

**Phase to address:** **W3** (+ verify in **W1** that live send does not invent a second writer).

---

## Minor Pitfalls

### Pitfall 11: Copy / icon regression — dry-run looks like production send

**What goes wrong:**
Near-miss and live controls crowd the panel; primary button becomes「发送」; Phase 18 locked title regresses. Users on shared servers click live by habit.

**How to avoid:**
- Keep dry-run primary; live secondary/danger; title still communicates default non-side-effect mode (adjust only with explicit UX-SPEC).
- Vitest locks on title/testid and confirm modal presence.

**Phase to address:** **W1** (+ UI-SPEC).

---

### Pitfall 12: Near-miss attribution invents a parallel Chinese “原因” string in React

**What goes wrong:**
Panel formats failed asserts differently from `AttributionPayload` / OR `||`/`&&` narratives → try-match vs future log tooling disagree (v2.2 Pitfall 5 redux).

**How to avoid:**
- Server returns structured near-miss DTOs (branch id, failed dimensions, assert/group summaries) built beside `AttributionBuilder`; React only renders.

**Phase to address:** **W2**.

---

### Pitfall 13: H2 vs PostgreSQL CLOB / JSON column growth under snapshot default mistakes

**What goes wrong:**
Dev H2 fine with default-on snapshots; production PostgreSQL backups balloon; Flyway type mismatch (`CLOB` vs `TEXT`/`BYTEA`).

**How to avoid:**
- PostgreSQL-compatible types; default off; retention documented in deploy guide; Testcontainers IT for write+truncate.

**Phase to address:** **W3**.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Add `live=true` to existing try-match API without confirm field | One handler | Accidental live; dry-run tests lie | **Never** |
| WireMock distance inside `BranchSelector` | Familiar near-miss UX | Semantic fork + no short-circuit | **Never** for winner selection |
| Client-only confirm modal | Ships fast | Shared-server incidents | **Never** as sole control |
| Default-on request body persistence | Better replay demo | PII/secret store + DB growth | **Never** on shared team server |
| Truncate only in UI | Smaller JSON responses | DB still holds secrets; seed lies | **Never** |
| Browser-direct mock port fetch | “True” live | CORS/host confusion | Only with config + CORS plan; prefer admin proxy |
| Persist near-miss on every log row | Deep debug | Storage + scope creep | **Never** in v2.3 |
| Hot-patch registry for draft live | Draft≡live illusion | Team-wide wrong routes | **Never** |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| `TryMatchService` (match-only) | Inject writer/scheduler for live | Keep dry-run pure; separate live orchestration |
| `MockDispatchFilter` / DelayScheduler | Skip faults on panel live “to be safe” | Live means real side effects — warn, don’t half-mock |
| `RouteRegistry` snapshot | Mutate for unsaved draft live | Save → rebuild → live; dry-run stays draft-ephemeral |
| `RequestLog` / `RequestLogWriter` | Second write path for panel | One finalize/log path; identical flags |
| Try-match log seed | Assume Phase 18 Alert forever | Completeness enum + warnings[] from API |
| `AttributionBuilder` | React-only near-miss copy | Structured DTO from server |
| Dual ports (admin/mock) | Hardcode mock port in SPA | Config-driven base URL; prefer server-side live |
| WireMock Near Misses API | Copy distance into match hot path | Panel-only diagnostic; boolean winner unchanged |
| Mockoon full transaction log | Always store bodies | Opt-in + cap + header redaction |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Near-miss evaluates all branches/asserts always | Multi-second try-match | Budget N; miss-path only; keep short-circuit for win boolean | 10+ branches × heavy JSON_ASSERT |
| Live send triggers long DELAY/TIMEOUT from panel | Admin UI “hangs” waiting | Async-aware UX; show “已调度故障” from log; don’t block drawer on full delay | Fault branches with multi-second delay |
| Snapshot default on + large bodies | Disk / backup growth | Default off; 64KB cap; retention purge | Busy shared mock with big payloads |
| Recompute near-miss per keystroke | Admin CPU spike | Debounce; explicit Run | Several concurrent editors |
| Distance scoring on mock plane | Live latency ↑ | Never on dispatch hot path | High RPS mock traffic |

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| Accidental live on shared server | Faults + script exec + log pollution | Confirm + server mode field + dry-run default |
| Snapshot stores Authorization/Cookie | Credential leak to all admin users | Redact sensitive headers at write |
| Snapshot default on with bodies | PII/secret retention | Opt-in; warn; retention |
| Live send executes GraalJS without user realizing | Resource abuse / unexpected script I/O within sandbox | Confirm modal lists 脚本/模板执行 |
| Admin proxy live without authz change | Still team-trust model — OK | Do not expose unauthenticated live API |
| Returning snapshots on log list API | Bulk secret exfil | Detail-only; flag-gated |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| One button for dry-run and live | Accidental side effects | Primary dry-run; secondary live + modal |
| Near-miss looks like “recommended winner” | Users edit wrong branch | Label「未命中候选 / 失败摘要」; winner separate |
| Dirty draft + live enabled | Preview≠live surprise | Disable live until save |
| Stale “仅方法与路径” Alert after snapshots | Distrust or overtrust seed | Completeness-specific copy |
| No mention of faults in confirm | Shock when timeout fires | Enumerate side effects in modal |
| Near-miss wall of English ops | QA can’t scan | Reuse Chinese assert/group summaries |

## "Looks Done But Isn't" Checklist

- [ ] **Dry-run default:** Primary CTA still evaluate-only; zero log/fault on dry-run IT
- [ ] **Live confirm:** Server rejects live without explicit mode/confirm field; modal lists side effects
- [ ] **Dirty/live gate:** Unsaved draft cannot live-send; labels 草稿 vs 已保存
- [ ] **Live parity:** After save, dry-run branchId ≡ live-send log branchId ≡ mock-port hit
- [ ] **No registry hot-patch:** Live never mutates global routes for draft experiments
- [ ] **Near-miss non-semantic:** Winner selection tests unchanged; near-miss is diagnostic-only
- [ ] **Near-miss budget:** Cap N; not on mock-plane hot path; not persisted on call logs
- [ ] **Near-miss DTO:** Server-structured failures; no React-only reason builder
- [ ] **Snapshot opt-in:** Default false; UI warning; header redaction at write
- [ ] **Truncation:** Cap enforced at persist; `requestBodyTruncated` accurate; seed warnings[] updated
- [ ] **Seed consistency:** Completeness enum covers none/partial/full; Phase 18 Alert not left lying
- [ ] **One log writer:** Panel live and external traffic share policy
- [ ] **Scope held:** No call-log near-miss detail; no multipart/F07 AST; no default-on bodies

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Accidental live default shipped | HIGH | Feature-flag off live; force dry-run; purge noisy logs; patch confirm server-side |
| Distance scorer changed winners | HIGH | Revert selector; keep diagnostic-only API; add parity IT gate |
| Snapshots default-on with secrets | HIGH | Flip default off; purge/null body columns; rotate exposed tokens; redact headers |
| Truncation/seed lie | MEDIUM | Fix completeness contract + Alert copy; disable confident replay when truncated |
| Draft hot-patched registry | HIGH | Rebuild from DB; ban API; communicate incident |
| Near-miss persisted on logs | LOW–MEDIUM | Stop writing column; migrate drop; keep panel-only |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Dry-run/live side-effect boundary | **W1** | IT: dry-run no log/fault; live writes log; confirm required |
| Draft vs saved live semantics | **W1** | Dirty disables live; post-save parity IT |
| Confirm / double-submit / mock base URL | **W1** | Vitest modal + in-flight; config-driven target |
| Near-miss must not fork matcher | **W2** | BranchSelector winner unchanged; diagnostic golden tests |
| Near-miss cost / panel-only scope | **W2** | Budget tests; no RequestLog near-miss column |
| Snapshot PII / opt-in / redaction | **W3** | Default-off IT; header redaction IT; retention note |
| Truncation ↔ seed consistency | **W3** | warnings[] matrix; truncated replay Alert |
| Live send must not bypass snapshot policy | **W1** writer discipline + **W3** policy tests | Same flags for panel vs external |

**Suggested roadmap order:** **W1 Confirmed live send → W2 Panel near-miss → W3 Request snapshot.**

**Ordering rationale:**
- **W1 first** — highest shared-server blast radius; reopens the Phase 18 “no 真发” lock under explicit guards. Near-miss and snapshots are useless if users fear the panel.
- **W2 second** — extends evaluate-only (and live result display) with diagnostics; must land after live UX so “near miss” is not confused with send; must not wait on Flyway.
- **W3 last** — schema/retention/PII heaviest; improves seed for both dry-run and post-live debugging once completeness contract is designed against real live-send log rows.

**Research flags for later phase deep-dives:**
- **W1:** Exact live transport (admin loopback vs in-process dispatch core) — needs phase research; CORS if browser-direct.
- **W2:** Whether failure explanation reuses private matcher helpers vs duplicated rule checks — avoid drift.
- **W3:** Retention TTL and whether body field-level redaction is in or out (recommend out for v2.3 unless cheap key denylist).

## Sources

- `.planning/PROJECT.md` — v2.3 Matching Debug Depth goals; F06/F08/TRY-F01; out-of-scope log near-miss / F04/F05/F07
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-CONTEXT.md` — D-02 match-only; D-04 draft-first; D-08/D-09 honest partial seed; MATCH-F06/TRY-F01 deferred
- `.planning/milestones/v2.2-phases/18-try-match-dry-run/18-SECURITY.md` — T-18-01 spoofed live; T-18-03 no log on dry-run; body size cap
- Shipped code: `TryMatchService` (no writer/scheduler); `TryMatchPanel` incomplete-seed Alert; `RequestLog` (bodies never stored; `requestBodyTruncated` size-only); `BranchSelector` boolean short-circuit; `MockDispatchFilter` + `DelayScheduler`
- Prior v2.2 `.planning/research/PITFALLS.md` — dual matcher, dry-run side effects, incomplete replay (contrast: v2.3 reopens under guards)
- WireMock Verifying / Near misses — distance-ranked unmatched stubs; useful UX, costly if on hot path — [wiremock.org/docs/verifying](https://wiremock.org/docs/verifying/) (confidence: MEDIUM; pattern contrast)
- WireMock issues #1817 / #1611 — near-miss/distance evaluation prevents early exit (confidence: MEDIUM)
- Mockoon request logging — full transaction log disk warning; sensitive header redaction — [mockoon.com/docs/latest/logging-and-recording/requests-logging](https://mockoon.com/docs/latest/logging-and-recording/requests-logging/) (confidence: MEDIUM)
- Dry-run harness / side-effect boundary patterns — default dry-run, explicit opt-in to live (confidence: MEDIUM; cross-domain)
- PII/secret retention in request-body logs — opt-in, truncate, redact at write, short retention (confidence: MEDIUM)

---
*Pitfalls research for: mock-board Matching Debug Depth (v2.3)*
*Researched: 2026-08-04*
