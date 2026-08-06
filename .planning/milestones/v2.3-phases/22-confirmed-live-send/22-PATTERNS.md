# Phase 22: Confirmed Live Send - Pattern Map

**Mapped:** 2026-08-05
**Files analyzed:** 11
**Analogs found:** 10 / 11

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `src/main/java/com/mockboard/admin/TryMatchController.java` | controller | request-response | same file (`POST /try-match`) | exact |
| `src/main/java/com/mockboard/admin/TryMatchLiveSender.java` | service | request-response (outbound HTTP) | `TryMatchService` + `ScriptRenderService` `@Value` + RestClient IT idiom | role-match (partial) |
| `src/main/java/com/mockboard/admin/dto/TryMatchLiveRequest.java` | model | request-response | `dto/TryMatchRequest.java` | exact |
| `src/main/java/com/mockboard/admin/dto/TryMatchLiveResponse.java` | model | request-response | `dto/TryMatchResponse.java` | exact |
| `src/main/resources/application.yml` | config | — | `mock.try-match` block in same file | exact |
| `mock-board-ui/src/api/tryMatch.ts` | utility | request-response | same file `postTryMatch` | exact |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | component | request-response | same file + `ConfigMigrationPage.tsx` Modal | exact / role-match |
| `mock-board-ui/src/components/EndpointDrawer.tsx` | component | — (prop wiring) | same file `formDirtyRef` + `TryMatchPanel` mount | exact |
| `src/test/java/com/mockboard/admin/TryMatchApiTest.java` (extend) *or* `TryMatchLiveApiTest.java` | test | request-response | `TryMatchApiTest.java` | exact |
| `src/test/java/com/mockboard/admin/TryMatchLiveSenderTest.java` | test | transform / unit | `TryMatchServiceTest.java` | role-match |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | test | — | same file Vitest + RTL | exact |

**Leave untouched (LIVE-04):** `TryMatchService.evaluate` — no dispatch, no `RequestLogWriter`, no live flag. `GlobalExceptionHandler` — reuse as-is for `IllegalArgumentException` → 400 ProblemDetail. `MockDispatchFilter` — live must *traverse* via loopback; do not special-case panel traffic.

## Pattern Assignments

### `TryMatchController.java` (controller, request-response)

**Analog:** `src/main/java/com/mockboard/admin/TryMatchController.java`

**Imports pattern** (lines 1–10):
```java
import com.mockboard.admin.dto.TryMatchRequest;
import com.mockboard.admin.dto.TryMatchResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
```

**Core mapping pattern** (lines 18–32) — add a sibling method; keep evaluate route unchanged:
```java
@RestController
@RequestMapping("/api/endpoints")
@Tag(name = "Mock endpoints", description = "Configure mock HTTP endpoints and response branches")
public class TryMatchController {

    private final TryMatchService tryMatchService;

    public TryMatchController(TryMatchService tryMatchService) {
        this.tryMatchService = tryMatchService;
    }

    @PostMapping("/try-match")
    public TryMatchResponse tryMatch(@Valid @RequestBody TryMatchRequest request) {
        return tryMatchService.evaluate(request);
    }
}
```

**Phase 22 delta:** inject `TryMatchLiveSender` (or delegate via a thin service method that does **not** live inside `evaluate`). Add:
```java
@PostMapping("/try-match/live")
public TryMatchLiveResponse tryMatchLive(@Valid @RequestBody TryMatchLiveRequest request) {
    return tryMatchLiveSender.send(request);
}
```
Do **not** add `live`/`execute` boolean to `TryMatchRequest` (D-01 / Pitfall 1).

---

### `TryMatchLiveRequest.java` / `TryMatchLiveResponse.java` (model, request-response)

**Analog (request):** `src/main/java/com/mockboard/admin/dto/TryMatchRequest.java`

**Record + nested Sample reuse** (lines 16–30):
```java
public record TryMatchRequest(
        @Valid @NotNull Sample sample,
        @NotBlank String scope,
        @Valid Draft draft,
        UUID endpointId) {

    public record Sample(
            @NotBlank String method,
            @NotBlank String path,
            Map<String, List<String>> query,
            Map<String, String> headers,
            String body) {}
```

**Copy for live:** reuse `TryMatchRequest.Sample` (or identical nested record). Live body = `confirm` + `sample` + optional `timeoutMs` only — **no** `scope`/`draft`/`endpointId` fields that invite draft misuse. Prefer explicit `Boolean.TRUE.equals(confirm)` check in sender (false must 400; `@NotNull` alone is insufficient).

**Analog (response):** `src/main/java/com/mockboard/admin/dto/TryMatchResponse.java`

**Compact null-safe collections** (lines 13–29):
```java
public record TryMatchResponse(
        boolean matched,
        String scopeUsed,
        // ...
        List<String> warnings,
        List<NearMissCandidate> nearMisses) {

    public TryMatchResponse {
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
        nearMisses = nearMisses != null ? List.copyOf(nearMisses) : List.of();
    }
}
```

**Copy for live response:** same compactor for `warnings`; fields: `status`, `contentType`, `bodyPreview`, `durationMs`, optional soft `requestLogId`, `warnings`. Do not overload evaluate response shape.

---

### `TryMatchLiveSender.java` (service, request-response)

**Analog A — confirm / IAE gate:** `TryMatchService.java` lines 59–77

```java
public TryMatchResponse evaluate(TryMatchRequest request) {
    if (request == null || request.sample() == null) {
        throw new IllegalArgumentException("试匹配样本缺少 method 或 path");
    }
    // ...
    if (body != null) {
        int bodyBytes = body.getBytes(StandardCharsets.UTF_8).length;
        if (bodyBytes > maxBytes) {
            throw new IllegalArgumentException(
                    "试匹配请求体超过大小限制（最大 " + maxBytes + " 字节）");
        }
    }
```

**Apply:** same Chinese `IllegalArgumentException` → `GlobalExceptionHandler` 400 path for missing/`false` confirm and draft rejection.

**Analog B — `@Value` knobs:** `TryMatchService` ctor (lines 48–57) + `application.yml` `mock.try-match`:

```java
public TryMatchService(
        RouteRegistry routeRegistry,
        ObjectMapper objectMapper,
        @Value("${mock.matching.request-body-max-bytes:1048576}") int maxBytes,
        @Value("${mock.try-match.near-miss-limit:5}") int nearMissLimit) {
```

```yaml
# application.yml lines 8–10
try-match:
  near-miss-limit: ${MOCK_TRY_MATCH_NEAR_MISS_LIMIT:5}
```

**Apply:** `@Value("${mock.port:8081}")` + `@Value("${mock.try-match.live-timeout-ms:5000}")`; clamp per-call `timeoutMs` to ≤ 30_000.

**Analog C — RestClient loopback (tests = production idiom):** `TryMatchApiTest.java` lines 67–78

```java
private final RestClient client = RestClient.create();

private RestClient mockClient() {
    return RestClient.create("http://localhost:" + mockPort);
}
```

**Apply for production sender (RESEARCH Pattern 2):** build with **fixed** host `127.0.0.1` (not client-supplied), `SimpleClientHttpRequestFactory` connect/read timeouts, base URL `http://127.0.0.1:{mockPort}` + sample path/query. Catch `ResourceAccessException` → admin 200 + `warnings` partial diagnostic (D-08), not opaque 500.

**No production `*Sender` class exists** — planner should invent `TryMatchLiveSender` as `@Service` following `TryMatchService` package/ctor DI style; do not embed WireMock or in-process fake dispatch (Anti-Pattern 2).

**Traversal target (do not modify):** `MockDispatchFilter` is port-gated on `mock.port` (class javadoc lines 51–56) — loopback ensures match → render/script → delay/fault → `RequestLogWriter`.

---

### `application.yml` (config)

**Analog:** same file `mock.try-match` block (lines 8–10)

```yaml
try-match:
  # D-04/NEAR-01: server-enforced near-miss candidate budget on evaluate (panel-only).
  near-miss-limit: ${MOCK_TRY_MATCH_NEAR_MISS_LIMIT:5}
```

**Phase 22 delta:** add `live-timeout-ms: ${MOCK_TRY_MATCH_LIVE_TIMEOUT_MS:5000}` under `mock.try-match` (default 5s; hard cap in code ≤30s). Keep `mock.port` as loopback target source.

---

### `tryMatch.ts` (utility, request-response)

**Analog:** `mock-board-ui/src/api/tryMatch.ts` — `postTryMatch` + `TryMatchApiError`

**Error + fetch pattern** (lines 71–116):
```typescript
export class TryMatchApiError extends Error {
  readonly status: number
  readonly detail?: string
  // ...
}

export async function postTryMatch(body: TryMatchRequestBody): Promise<TryMatchResponse> {
  let res: Response
  try {
    res = await fetch('/api/endpoints/try-match', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
  } catch {
    throw new TryMatchApiError(0, '试匹配请求失败，请稍后重试')
  }

  if (!res.ok) {
    const detail = await parseProblemDetail(res)
    throw new TryMatchApiError(res.status, detail)
  }

  return res.json() as Promise<TryMatchResponse>
}
```

**Apply:** parallel `postTryMatchLive` → `POST /api/endpoints/try-match/live` with `{ confirm: true, sample, timeoutMs? }`. Reuse `TryMatchApiError` / `parseProblemDetail`. Never `fetch('http://localhost:8081/...')` (Pitfall 9).

---

### `TryMatchPanel.tsx` (component, request-response)

**Analog A — evaluate chrome (preserve):** same file props + primary CTA (lines 52–61, 395–538)

```typescript
export type TryMatchPanelProps = {
  getDraftConfig?: () => TryMatchDraft | null | undefined
  endpointId?: string
  isDraftPreferred?: boolean
  defaultMethod?: string
  defaultPath?: string
}

async function handleRun() {
  // draft-first postTryMatch — keep as-is
}

<Button
  type="primary"
  data-testid="try-match-run"
  loading={loading}
  disabled={!canRun}
  onClick={() => void handleRun()}
>
  运行试匹配
</Button>
```

**Phase 22 props delta:** add `formDirty?: boolean` (from drawer). Live enable = `endpointId && !formDirty && sampleReady && !loading && !liveLoading`.

**Analog B — danger Modal:** `ConfigMigrationPage.tsx` lines 704–719

```tsx
<Modal
  title="确认全量替换？"
  open={replaceModalOpen}
  onCancel={() => {
    setReplaceModalOpen(false)
    setConfirmWord('')
  }}
  okText="确认替换"
  cancelText="取消"
  okButtonProps={{
    danger: true,
    disabled: !confirmExact,
    loading: committing,
  }}
  onOk={() => void handleReplaceConfirm()}
  destroyOnHidden
>
```

**Apply (UI-SPEC):** controlled Modal `data-testid="try-match-live-modal"`; title `确认真发到 Mock 面`; `okText="确认真发"`; `okButtonProps={{ danger: true, loading: liveLoading }}`; secondary Button `danger` (not primary) `data-testid="try-match-live"`; open Modal only — API only on OK with `confirm: true`. In-flight: disable live CTA + Modal OK loading (Pitfall 7). Separate live result `data-testid="try-match-live-result"` below evaluate/near-miss — do not reuse `try-match-result` blue border.

**Tooltip for disabled reasons:** `CallLogsPage` / `EndpointTable` already import `Tooltip` from antd — wrap disabled live Button for dirty/create copy per UI-SPEC.

**Error formatting:** extend `formatTryMatchError` or parallel live formatter — prefer server `detail`; fallbacks from UI-SPEC (`真发被拒绝…` / `真发失败，请稍后重试`).

---

### `EndpointDrawer.tsx` (component, prop wiring)

**Analog:** same file dirty tracking + panel mount (lines 393–396, 1465–1471)

```typescript
const formDirtyRef = useRef(false)
const setFormDirty = (dirty: boolean) => {
  formDirtyRef.current = dirty
}

<TryMatchPanel
  getDraftConfig={getDraftConfig}
  endpointId={mode === 'edit' ? initialData?.id : undefined}
  isDraftPreferred
  defaultMethod={watchedMethod ?? initialData?.method}
  defaultPath={watchedPath ?? initialData?.path}
/>
```

**Gap (RESEARCH Pattern 3):** dirty is **ref-only** today — panel cannot react. Promote to `useState` (or mirror ref → state) and pass `formDirty={formDirty}`. Keep create-mode `endpointId` undefined. Do **not** pass draft into live API.

**Secondary Modal.confirm analog** (branch delete, lines 730–737) — `okButtonProps: { danger: true }` — prefer **controlled** `Modal` like ConfigMigration for live (side-effect list body), not `modal.confirm`, so Vitest can assert open state + bullets before API.

---

### `TryMatchApiTest.java` / live API IT (test, request-response)

**Analog:** `src/test/java/com/mockboard/admin/TryMatchApiTest.java`

**Bootstrap** (lines 37–79) — RestClient + RANDOM_PORT + free `mock.port` + mem H2:
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TryMatchApiTest {
    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
        // mem H2 MODE=PostgreSQL ...
    }

    private String tryMatchUri() {
        return "http://localhost:" + port + "/api/endpoints/try-match";
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }
```

**LIVE-04 regression to keep green** (lines 183–216):
```java
void tryMatch_doesNotWriteRequestLog() {
    long before = requestLogRepository.count();
    // POST try-match draft ...
    assertThat(requestLogRepository.count()).isEqualTo(before);
}
```

**400 ProblemDetail style** (lines 294–339): `accept(APPLICATION_PROBLEM_JSON)` + `exchange` + assert body contains Chinese detail.

**Parity seed** (lines 220–291): `dryRunBranchId_matchesMockPlaneHit` — extend with confirmed live → poll log `branchId` ≡ evaluate ≡ mock-port hit.

**Async log poll analog:** `RequestLogIT.waitForPersistedLog` (lines 776–789) — poll `RequestLogRepository` with sleep loop; prefer speeding flush via `@DynamicPropertySource` `mock.logs.flush-interval-ms=50` when asserting live wrote a row.

---

### `TryMatchLiveSenderTest.java` (test, unit)

**Analog:** `TryMatchServiceTest.java` lines 35–50

```java
@ExtendWith(MockitoExtension.class)
class TryMatchServiceTest {
    @Mock
    private RouteRegistry routeRegistry;

    private TryMatchService service;

    @BeforeEach
    void setUp() {
        service = new TryMatchService(routeRegistry, objectMapper, MAX_BYTES, NEAR_MISS_LIMIT_K);
    }
```

**Apply:** unit-test confirm gate / draft reject / timeout clamp / loopback host fixed (assert base URL host == `127.0.0.1`) without full Tomcat when possible; HTTP side effects stay in `TryMatchApiTest`.

---

### `TryMatchPanel.test.tsx` (test)

**Analog:** same file — Vitest hoist mock + ConfigProvider render (lines 8–47)

```typescript
const postTryMatch = vi.hoisted(() => vi.fn())

vi.mock('../api/tryMatch', () => ({
  postTryMatch,
  TryMatchApiError: class TryMatchApiError extends Error { /* ... */ },
}))

function renderPanel(props: TryMatchPanelProps = {}) {
  return render(
    <ConfigProvider theme={{ token: { motion: false } }} wave={{ disabled: true }}>
      <TryMatchPanel {...props} />
    </ConfigProvider>,
  )
}
```

**Apply:** hoist `postTryMatchLive`; assert locked title/primary CTA unchanged; click live → Modal + three side-effect strings; **no** live fetch until OK; Cancel → no API; `formDirty` / missing `endpointId` → live disabled; in-flight double-submit guard. Run: `npx vitest run src/components/TryMatchPanel.test.tsx --maxWorkers=1 --pool=threads`.

## Shared Patterns

### ProblemDetail / validation errors
**Source:** `src/main/java/com/mockboard/admin/GlobalExceptionHandler.java` lines 25–44  
**Apply to:** confirm missing/false, draft rejected, bad sample on live API
```java
@ExceptionHandler(IllegalArgumentException.class)
public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
    // ...
    detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
    detail.setTitle("Bad Request");
    return detail;
}
```
Prefer distinctive Chinese `detail` strings; keep title `Bad Request` (RESEARCH discretion).

### Dual-plane ports
**Source:** `DualConnectorConfig.java` / `application.yml` `mock.port` / `MockDispatchFilterConfig` `@Value("${mock.port:8081}")`  
**Apply to:** `TryMatchLiveSender` loopback target only; admin API stays on `server.port`.

### Snapshot / log writer policy
**Source:** existing `MockDispatchFilter` + `RequestLogWriter` path (Phase 20)  
**Apply to:** live must not special-case snapshot-on; body preview is ephemeral in live API response only (Pitfall 10).

### Zero new dependencies
**Source:** CONTEXT D-12 / RESEARCH STACK  
**Apply to:** all files — Spring `RestClient`, antd `Modal`/`Button`/`Tooltip`/`Alert` only.

### Automated testing gate
**Source:** `.cursor/rules/automated-testing.mdc`  
**Apply to:** live API + Modal/dirty/in-flight UI in the same change; prefer surefire `TryMatchApiTest` RestClient RANDOM_PORT (project idiom) over inventing MockMvc-only coverage.

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `TryMatchLiveSender.java` (production RestClient + timeout factory) | service | outbound HTTP | No main-source RestClient caller yet; only ITs use RestClient. Compose from `TryMatchService` DI/`IllegalArgumentException` style + Spring `SimpleClientHttpRequestFactory` (RESEARCH) + IT loopback URL construction. |

## Metadata

**Analog search scope:** `src/main/java/com/mockboard/admin/**`, `src/main/java/com/mockboard/dispatch/**`, `src/main/java/com/mockboard/config/**`, `src/main/resources/application.yml`, `src/test/java/com/mockboard/admin/**`, `mock-board-ui/src/api/tryMatch.ts`, `mock-board-ui/src/components/{TryMatchPanel,EndpointDrawer,ConfigMigrationPage}*`
**Files scanned:** ~25 primary + greps across RestClient/Modal/Tooltip/`mock.` `@Value`
**Pattern extraction date:** 2026-08-05
