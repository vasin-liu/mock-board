# Phase 25: Call-log Near-Miss - Pattern Map

**Mapped:** 2026-08-12
**Files analyzed:** 14 create/modify (+ 4 read-only SoT / verify)
**Analogs found:** 14 / 14

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `mock-board-ui/src/components/NearMissSection.tsx` | component | transform | `TryMatchPanel.tsx` private `NearMissSection` + `failedBodyLine` | exact (extract) |
| `mock-board-ui/src/components/NearMissSection.test.tsx` | test | — | `TryMatchPanel.test.tsx` near-miss isomorphic cases | exact (move) |
| `mock-board-ui/src/components/TryMatchPanel.tsx` | component | request-response | same file import + mount at L1004–1006 | exact (thin) |
| `mock-board-ui/src/components/TryMatchPanel.test.tsx` | test | request-response | same file smoke after extract | exact |
| `mock-board-ui/src/components/CallLogsPage.tsx` | component | request-response | same file `LogExpandPanel` `getLog` lazy expand + Phase 20 seed `Alert` | role-match |
| `mock-board-ui/src/components/CallLogsPage.test.tsx` | test | request-response | same file Phase 20 expand + `getLog` mock matrix | exact (extend) |
| `mock-board-ui/src/api/logs.ts` | model | request-response | same file `getLog` + `tryMatch.ts` `NearMissCandidate` | exact (sibling) |
| `src/main/java/.../RequestLogController.java` | controller | request-response | same file `GET /{id}` + `TryMatch` diagnose ownership | exact (add route) |
| `src/main/java/.../RequestLogNearMissService.java` | service | transform | `TryMatchService.diagnoseNearMisses` + `endpointTable` | exact (second call site) |
| `src/main/java/.../dto/LogNearMissResponse.java` | model | request-response | `NearMissCandidate` + `RequestLogResponse.warnings` | role-match |
| `src/main/java/.../SnapshotBodyReconstructor.java` (or package-private helper) | utility | transform | `RequestSnapshotCapture.buildMultipartSummary` (inverse) + `TryMatchService.toBodySnapshot` | exact (inverse) |
| `src/test/java/.../RequestLogNearMissServiceTest.java` | test | transform | `TryMatchServiceTest` Phase 21 near-miss cases | role-match |
| `src/main/java/.../TryMatchService.java` | service | — | same file javadoc “Sole call site” | exact (doc only) |
| `src/test/java/.../TryMatchServiceTest.java` | test | — | KEEP green regression | verify-only |

**Read-only SoT (do not change ranking / schema / hot path):**

| File | Why frozen |
|------|------------|
| `NearMissDiagnostics.java` | Ranking SoT — call `analyze` only |
| `BranchSelector` / `MockDispatchFilter` | D-06 / Pitfall 4 |
| `RequestLog.java` / Flyway | No near-miss columns (LOGN-F01) |
| `RequestSnapshotCapture.java` | Summary shape is the reconstructor contract |

---

## Pattern Assignments

### 1. `NearMissSection.tsx` (component, transform) — LOGN-01

**Analog:** `TryMatchPanel.tsx` private `NearMissSection` + `failedBodyLine` (lines 276–353)

**Extract verbatim presentation** — hide `distance`; Chinese title; server summaries only:

```276:353:mock-board-ui/src/components/TryMatchPanel.tsx
function failedBodyLine(entry: FailedAssertDetail, index: number): string {
  if (entry.summary?.trim()) return entry.summary
  const parts = [entry.path, entry.op, entry.expected, entry.actual].filter(
    (p): p is string => Boolean(p?.trim()),
  )
  return parts.length > 0 ? parts.join(' ') : `body-${index}`
}

/** Tertiary near-miss List — server summaries only; hide distance (D-07/D-09). */
function NearMissSection({ nearMisses }: { nearMisses: NearMissCandidate[] }) {
  if (nearMisses.length === 0) return null

  return (
    <div data-testid="try-match-near-misses" style={{ marginTop: 16 }}>
      <Typography.Text strong style={{ display: 'block', marginBottom: 8 }}>
        接近命中的分支
      </Typography.Text>
      <List
        size="small"
        split
        dataSource={nearMisses}
        renderItem={(item) => {
          // branchName|#branchListIndex + failedQuery/Header/Body …
        }}
      />
    </div>
  )
}
```

**Wire type SoT** (`tryMatch.ts` lines 49–58):

```49:58:mock-board-ui/src/api/tryMatch.ts
/** Panel near-miss candidate from evaluate (D-08). distance is sort-only — hide in UI. */
export type NearMissCandidate = {
  endpointId: string
  branchId: string
  branchName?: string | null
  branchListIndex: number
  distance: number
  failedQuery: string[]
  failedHeader: string[]
  failedBody: FailedAssertDetail[]
}
```

**Phase 25 delta vs analog:**

| Aspect | Analog today | Shared module |
|--------|--------------|---------------|
| Path | Private in `TryMatchPanel.tsx` | `components/NearMissSection.tsx` |
| Props | `{ nearMisses }` only | + optional `data-testid` default `try-match-near-misses` |
| Call Logs | N/A | Pass `data-testid="log-near-misses"` |
| Markup | List + title | **Identical** — no fork (Pitfall 7) |

**Copy for planner:** Move helpers with the section. Import `NearMissCandidate` / `FailedAssertDetail` from `api/tryMatch` (or re-export). Empty → `null` (no Empty chrome).

---

### 2. `NearMissSection.test.tsx` (test) — D-03 / D-13

**Analog:** `TryMatchPanel.test.tsx` isomorphic cases (≈ L506–586)

**Cases to own in shared test:**

| Case | Expect |
|------|--------|
| Fixture candidates | `接近命中的分支` + branch label under root testid |
| Empty / omitted | Section absent |
| Distance | Not visible in DOM |

**TryMatchPanel.test keeps:** evaluate → section smoke under `try-match-near-misses` (Phase 24 “no extract” assertion at ~L880 becomes “still mounts after extract”).

**CallLogsPage.test owns:** expand → `log-near-misses` + honesty matrix (not isomorphic List chrome).

---

### 3. `TryMatchPanel.tsx` (component) — thin import

**Analog:** same file mount site (lines 1004–1006)

```1004:1006:mock-board-ui/src/components/TryMatchPanel.tsx
          {result.nearMisses && result.nearMisses.length > 0 ? (
            <NearMissSection nearMisses={result.nearMisses} />
          ) : null}
```

**Apply:** Delete private `NearMissSection` / `failedBodyLine`; `import { NearMissSection } from './NearMissSection'`. Default testid preserves Phase 21 contract — no prop required at call site.

**Do not change:** Seed warning Alert (`try-match-log-seed-warning` / `日志填充不完整`) — that remains Phase 20 log-seed UX, separate from CallLogs honesty.

---

### 4. `RequestLogNearMissService.java` (service, transform) — LOGN-02

**Primary analog:** `TryMatchService.diagnoseNearMisses` (lines 140–158) — sole call site today:

```140:158:src/main/java/com/mockboard/admin/TryMatchService.java
    /**
     * Panel-only near-miss ranking (D-01/D-02/D-04). Sole call site for {@link NearMissDiagnostics}.
     *
     * <p>Live Stage-1 miss → empty endpoint list. Live hit → Stage-1 selected endpoint only.
     * Draft/endpoint → scoped table endpoints (diagnose even on path miss).
     */
    private List<NearMissCandidate> diagnoseNearMisses(
            ScopedTable scoped,
            MatchRequest matchRequest,
            String winnerBranchId,
            IndexedEndpoint stage1Endpoint) {
        List<IndexedEndpoint> endpoints = nearMissEndpoints(scoped, winnerBranchId, stage1Endpoint);
        return NearMissDiagnostics.analyze(
                endpoints,
                matchRequest,
                winnerBranchId,
                objectMapper,
                nearMissLimit,
                scoped.draftConfig());
    }
```

**K budget inject analog** (lines 50–64):

```50:64:src/main/java/com/mockboard/admin/TryMatchService.java
    private final int nearMissLimit;

    public TryMatchService(
            RouteRegistry routeRegistry,
            ObjectMapper objectMapper,
            @Value("${mock.matching.request-body-max-bytes:1048576}") int maxBytes,
            @Value("${mock.matching.multipart-max-parts:32}") int maxParts,
            @Value("${mock.matching.multipart-max-part-bytes:65536}") int maxPartBytes,
            @Value("${mock.try-match.near-miss-limit:5}") int nearMissLimit) {
```

**Endpoint table filter analog** — log diagnose scopes like try-match `endpoint` scope (lines 218–234):

```218:234:src/main/java/com/mockboard/admin/TryMatchService.java
    private ScopedTable endpointTable(TryMatchRequest request) {
        UUID endpointId = request.endpointId();
        if (endpointId == null) {
            throw new IllegalArgumentException("试匹配 endpoint 范围缺少 endpointId");
        }
        RoutingTable current = routeRegistry.current();
        List<IndexedEndpoint> filtered =
                current.endpoints().stream()
                        .filter(ep -> endpointId.equals(ep.endpointId()))
                        .toList();
        // …
        return new ScopedTable("endpoint", table, endpointId, null);
    }
```

**Analyze SoT** (do not fork):

```46:58:src/main/java/com/mockboard/engine/matching/NearMissDiagnostics.java
    public static List<NearMissCandidate> analyze(
            List<IndexedEndpoint> endpoints,
            MatchRequest request,
            String winnerBranchId,
            ObjectMapper objectMapper,
            int limit,
            MockConfig draftConfigForNames) {
        if (endpoints == null || endpoints.isEmpty() || limit <= 0) {
            return List.of();
        }
```

**Service steps (mirror RESEARCH Pattern 2):**

1. `RequestLogRepository.findById` — 404 via same `EntityNotFoundException` as `RequestLogService.get` (L59–63).
2. Build `MatchRequest` from row method/path + snapshot query/headers + reconstructed body.
3. Filter `routeRegistry.current()` by `log.endpointId` (null → empty `nearMisses` + honesty).
4. `winnerBranchId = log.getBranchId()` — exclude only; **never** `BranchSelector`.
5. `NearMissDiagnostics.analyze(..., nearMissLimit, null /* or config for names */)`.
6. Return DTO; **no** `repository.save`.

**Javadoc delta on TryMatchService:** Update “Sole call site” → Phase 25 adds admin log diagnose as second call site by design.

---

### 5. `SnapshotBodyReconstructor` (utility, transform) — D-08

**Primary analog (inverse):** `RequestSnapshotCapture.buildMultipartSummary` (lines 89–133)

```89:133:src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java
    /**
     * Compact JSON: kind/overflow/parts with name, file flag, filename, optional text —
     * never embeds file-part payloads even if {@code textValue} is non-null (D-17).
     */
    private static MultipartSummary buildMultipartSummary(BodySnapshot body) {
        // …
        root.put("kind", "multipart");
        root.put("overflow", body.multipartOverflow());
        // overflowReason, parts[{name,file,filename?,text?,valueTruncated?}]
        String json = JSON.writeValueAsString(root);
        return new MultipartSummary(json, honesty);
    }
```

**Multipart detection on capture path** (lines 57–87) — reconstructor must detect `kind=multipart` **before** string body:

```57:87:src/main/java/com/mockboard/dispatch/RequestSnapshotCapture.java
        if (body != null && isMultipartSnapshot(body)) {
            MultipartSummary summary = buildMultipartSummary(body);
            bodyText = summary.json();
            truncated = summary.honestyTruncated();
            // …
        } else if (body != null && body.decodedText() != null) {
            // plain text path
        }
```

**Part view ctor SoT:**

```70:75:src/main/java/com/mockboard/dispatch/RequestBodyReader.java
        public record MultipartPartView(
                String name,
                boolean file,
                String submittedFilename,
                String textValue,
                boolean valueTruncated) {}
```

**Secondary analog:** `TryMatchService.toBodySnapshot` parts vs string (lines 263–288) — log reconstruct uses summary JSON instead of `Sample.parts`, but same 6-arg multipart vs 3-arg string split:

```263:288:src/main/java/com/mockboard/admin/TryMatchService.java
    /**
     * Parts-aware snapshot builder (D-06/D-07). Never MIME-parses {@code sample.body()}.
     * Non-empty named parts → 6-arg multipart snapshot; multipart CT with empty parts → empty
     * views; else legacy string 3-arg path.
     */
    private BodySnapshot toBodySnapshot(
            TryMatchRequest.Sample sample, Map<String, String> headers) {
        // parts → partsToSnapshot; else string BodySnapshot(raw, body, contentType)
    }
```

**Reconstruction matrix:**

| Stored `requestBodyText` | BodySnapshot |
|--------------------------|--------------|
| null / blank | `null` — body dim empty; Q/H still run |
| Non-JSON / no `kind=multipart` | 3-arg string snapshot + Content-Type from headers |
| `{"kind":"multipart",…}` | 6-arg: `decodedText=null`, map parts → `MultipartPartView` (`filename`→`submittedFilename`, file→`textValue=null`) |
| Parse fail / overflow / any `file:true` | Honesty multipart-opaque; best-effort views if parseable |

**Landmine:** Never feed multipart summary JSON string into CONTAINS / JSON_ASSERT as whole body.

---

### 6. `LogNearMissResponse.java` (model) — LOGN-03 wire

**Analog A — candidate record:**

```11:19:src/main/java/com/mockboard/admin/dto/NearMissCandidate.java
public record NearMissCandidate(
        UUID endpointId,
        String branchId,
        String branchName,
        int branchListIndex,
        double distance,
        List<String> failedQuery,
        List<String> failedHeader,
        List<FailedAssertDetail> failedBody) {
```

**Analog B — server-owned Chinese `warnings[]`:**

```44:128:src/main/java/com/mockboard/admin/dto/RequestLogResponse.java
    private static final String WARN_METHOD_PATH_ONLY =
            "调用日志仅保存方法与路径，未包含 Query / Header / Body。\n完整分支规则请手动粘贴后运行试匹配。";
    // WARN_QUERY_HEADERS, WARN_BODY_PARTIAL …

    private static List<String> warningsFor(SeedCompleteness completeness) {
        return switch (completeness) {
            case METHOD_PATH_ONLY -> List.of(WARN_METHOD_PATH_ONLY);
            case QUERY_HEADERS -> List.of(WARN_QUERY_HEADERS);
            case BODY_PARTIAL -> List.of(WARN_BODY_PARTIAL);
            case BODY_FULL -> List.of();
        };
    }
```

**Recommended thin wire (RESEARCH Option A / UI-SPEC):**

```java
public record LogNearMissResponse(
        List<NearMissCandidate> nearMisses,
        List<String> warnings) {}
```

Server builds Chinese strings for absent / truncated / multipart-opaque (UI-SPEC fallback copy). React only joins `warnings` for Alert — same as TryMatch seed `warningDescription` preferring server strings:

```189:197:mock-board-ui/src/components/TryMatchPanel.tsx
function warningDescription(
  completeness: SeedCompleteness | undefined,
  warnings: string[] | undefined,
): string {
  if (warnings?.length) {
    return warnings.join('\n')
  }
  return defaultWarningForCompleteness(completeness)
}
```

**Do not** add fields to `RequestLog` entity.

---

### 7. `RequestLogController.java` (controller) — diagnose route

**Analog:** existing detail GET (lines 44–47)

```44:47:src/main/java/com/mockboard/admin/RequestLogController.java
    @GetMapping("/{id}")
    public RequestLogResponse get(@PathVariable UUID id) {
        return service.get(id);
    }
```

**Phase 25 add:**

```java
@GetMapping("/{id}/near-miss")
public LogNearMissResponse nearMiss(@PathVariable UUID id) {
    return nearMissService.diagnose(id);
}
```

Inject `RequestLogNearMissService` (or extend `RequestLogService` — prefer **thin dedicated service** so CRUD stays clean). Prefer **GET** (read-only recompute; RESEARCH A1).

**404 pattern:** `RequestLogService.get` → `EntityNotFoundException("Request log not found: " + id)`.

---

### 8. `logs.ts` (model / client) — `getLogNearMiss`

**Analog:** `getLog` sibling (lines 116–123)

```116:123:mock-board-ui/src/api/logs.ts
/** Full snapshot detail for one log row (D-14). */
export async function getLog(id: string): Promise<RequestLogEntry> {
  const res = await fetch(`/api/logs/${id}`)
  if (!res.ok) {
    throw new Error(`getLog failed: ${res.status}`)
  }
  return res.json() as Promise<RequestLogEntry>
}
```

**Apply:**

```typescript
export type LogNearMissResponse = {
  nearMisses: NearMissCandidate[]
  warnings: string[]
}

export async function getLogNearMiss(id: string): Promise<LogNearMissResponse> {
  const res = await fetch(`/api/logs/${id}/near-miss`)
  if (!res.ok) {
    throw new Error(`getLogNearMiss failed: ${res.status}`)
  }
  return res.json() as Promise<LogNearMissResponse>
}
```

Reuse `NearMissCandidate` from `tryMatch.ts` (or shared type import) — same wire shape as evaluate.

---

### 9. `CallLogsPage.tsx` (component) — expand diagnose + honesty — LOGN-01/02/03

**Analog 1 — lazy expand fetch** (`LogExpandPanel` lines 93–119):

```93:119:mock-board-ui/src/components/CallLogsPage.tsx
  const snapshotPresent = record.requestSnapshotPresent === true

  const [snapshotDetail, setSnapshotDetail] = useState<RequestLogEntry | null>(null)
  const [snapshotLoading, setSnapshotLoading] = useState(snapshotPresent)
  const [snapshotError, setSnapshotError] = useState(false)

  useEffect(() => {
    if (!snapshotPresent) return
    let cancelled = false
    setSnapshotLoading(true)
    setSnapshotError(false)
    setSnapshotDetail(null)
    void getLog(record.id)
      .then((detail) => {
        if (cancelled) return
        setSnapshotDetail(detail)
        setSnapshotLoading(false)
      })
      // …
    return () => {
      cancelled = true
    }
  }, [record.id, snapshotPresent])
```

**Phase 25 delta vs snapshot fetch:**

| Snapshot `getLog` | Near-miss `getLogNearMiss` |
|-------------------|----------------------------|
| Only when `requestSnapshotPresent` | **Always** on expand (UI-SPEC) |
| Independent of near-miss | Parallel OK; do not block snapshot UI |
| Cancel on unmount / id change | Same cancel pattern |

**Analog 2 — honesty Alert tone** (Phase 20 seed warning in TryMatchPanel):

```835:846:mock-board-ui/src/components/TryMatchPanel.tsx
          {seedWarningVisible ? (
            <Alert
              type="warning"
              showIcon
              data-testid="try-match-log-seed-warning"
              message="日志填充不完整"
              description={
                <span style={{ whiteSpace: 'pre-line' }}>{seedWarningDescription}</span>
              }
              style={{ marginTop: 8, marginBottom: 0 }}
            />
          ) : null}
```

**CallLogs honesty (UI-SPEC locks):**

| Prop | Value |
|------|-------|
| `type` / `showIcon` | `warning` / true |
| `message` | `接近命中诊断不完整` |
| `data-testid` | `log-near-miss-honesty` |
| Show when | `warnings.length > 0` |
| Description | `warnings.join('\n')` + `whiteSpace: 'pre-line'` |
| Placement | After attribution / 兜底; **above** NearMissSection |
| List | `<NearMissSection nearMisses={…} data-testid="log-near-misses" />` |
| Loading | Spin + `加载接近命中…` |
| Config-drift | Secondary text `接近命中按当前接口配置重新计算；日志中的历史命中分支不变。` |

**Spacing:** Expand sections use `marginTop: 24` (snapshot block L159); near-miss block same rhythm; section internal `marginTop: 16` / title `marginBottom: 8` from shared component.

---

### 10. `CallLogsPage.test.tsx` (test) — expand matrix

**Analog:** Phase 20 snapshot expand suite (lines 283–370)

```309:364:mock-board-ui/src/components/CallLogsPage.test.tsx
    it('expand with requestSnapshotPresent fetches getLog and shows 已截断 Tag', async () => {
      // … click .ant-table-row-expand-icon
      await waitFor(() => {
        expect(logsApi.getLog).toHaveBeenCalledWith('log-snap-1')
      })
      expect(await screen.findByTestId('log-request-snapshot')).toBeInTheDocument()
      // …
    })

    it('absent snapshot omits 请求快照 section on expand', async () => {
      // …
      expect(logsApi.getLog).not.toHaveBeenCalled()
      expect(screen.queryByTestId('log-request-snapshot')).not.toBeInTheDocument()
    })
```

**Extend mock** (L13 pattern): add `getLogNearMiss: vi.fn()` beside `getLog`.

**New cases (D-13 / UI-SPEC):**

| Case | Assert |
|------|--------|
| Expand always | `getLogNearMiss(id)` called even when snapshot absent |
| Candidates | `log-near-misses` + title `接近命中的分支` |
| Honesty | `log-near-miss-honesty` + Chinese body for absent / truncated / multipart-opaque |
| Empty + warnings | Alert alone; no empty List chrome |
| Empty + no warnings | Neither Alert nor section |
| Distance | Not visible |

---

### 11. `RequestLogNearMissServiceTest.java` (test) — backend proofs

**Analog:** `TryMatchServiceTest` Phase 21 near-miss block (~L309–397, multipart ~L454+)

**Required proofs:**

| Proof | How |
|-------|-----|
| Returns `nearMisses` capped at K | Same K assert as evaluate |
| No persist / no near-miss columns | No `save`; entity fields unchanged |
| No `BranchSelector` | Mockito verify zero interactions / no import |
| Multipart summary → parts | Summary JSON fixture; failedBody not quoting raw `kind`/`overflow` as CONTAINS text |
| Honesty warnings | Absent / truncated / multipart-opaque strings non-empty |
| Regression | Keep `TryMatchServiceTest` near-miss green |

---

## Cross-Cutting Pattern Summary

```text
EXPECTED ANALOG → PHASE 25 USE
────────────────────────────────────────────────────────────
TryMatchPanel NearMissSection     → shared NearMissSection.tsx
TryMatchService diagnoseNearMisses → RequestLogNearMissService
CallLogsPage expand + getLog       → getLogNearMiss on every expand
Phase 20 seed warnings Alert       → log-near-miss-honesty Alert
RequestSnapshotCapture summary     → SnapshotBodyReconstructor (inverse)
```

### Anti-pattern checklist (from RESEARCH)

| Do not | Why |
|--------|-----|
| Duplicate List markup in CallLogs | Pitfall 7 / LOGN-01 |
| Persist near-miss JSON / Flyway | LOGN-F01 / D-04 |
| Call `BranchSelector` or hot-path diagnose | Pitfall 4 / D-06 |
| Client-side ranking | D-05 |
| Treat multipart summary as string body | D-08 |
| Silent empty panel when snapshot off | Pitfall 5 |
| New Maven/npm deps | D-13 |

### Recommended build order

1. Extract `NearMissSection` + shared Vitest (Pitfall 7 first)
2. `SnapshotBodyReconstructor` + `LogNearMissResponse` + service + GET route + BE tests
3. `getLogNearMiss` + CallLogs expand wire + honesty Alert
4. Honesty matrix Vitest + TryMatch smoke regression

---

## Metadata

**Sources:** `25-CONTEXT.md`, `25-RESEARCH.md`, `25-UI-SPEC.md`; code verified 2026-08-12  
**Confidence:** HIGH on extract / diagnose / expand / Alert / multipart inverse seams  
**Out of scope for this artifact:** PLAN.md, product code

---

## PATTERN MAPPING COMPLETE
