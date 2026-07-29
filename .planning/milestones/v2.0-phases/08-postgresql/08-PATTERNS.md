# Phase 8: PostgreSQL 生产数据库 - Pattern Map

**Mapped:** 2026-07-02
**Phase:** 08-postgresql
**Source documents:** 08-CONTEXT.md, 08-RESEARCH.md
**Files analyzed:** 9 create/modify targets
**Analogs found:** 8 / 9 (docker-compose has no in-repo analog; compose spec + Dockerfile only)

---

## File Inventory

| File | Action | Role | Requirement IDs | Closest Analog | Match Quality |
|------|--------|------|-----------------|----------------|---------------|
| `src/main/resources/application-postgres.yml` | **CREATE** | config | DATA-04, DATA-06 | `application.yml` | exact |
| `src/test/java/com/mockboard/MigrationPostgresIT.java` | **EXTEND** | test (integration) | DATA-05 | self | exact |
| `src/test/java/com/mockboard/PostgresSmokeIT.java` | **CREATE** | test (integration) | DATA-04, DATA-05, DATA-06 | `dispatch/BranchDispatchIT.java` | exact |
| `docker-compose.yml` | **CREATE** | deploy orchestration | DATA-06, D-12 | `Dockerfile` (runtime env only) | partial |
| `docs/DEPLOY.md` | **CREATE** | documentation | DATA-06, DATA-07 | `.planning/milestones/v1.0-phases/01-persistence-foundation/01-05-SUMMARY.md` (verify notes) | role-match |
| `scripts/start-dev.ps1` | **EXTEND** | dev tooling | D-03 | self | exact |
| `Dockerfile` | **EXTEND** | container image | D-13 | self | exact |
| `README.md` | **EXTEND** (link only) | documentation index | D-14 | self | exact |
| `src/main/java/com/mockboard/repository/MockEndpointRepository.java` | **UNCHANGED** | repository seam | DATA-04 | self | exact (reference) |

**Out of scope (no file changes):** `pom.xml` (deps already present), `V1–V3` Flyway scripts (single-set principle), business/admin code.

---

## Pattern Map

### `src/main/resources/application-postgres.yml` (config)

**Role:** Spring profile `postgres` datasource + Flyway placeholder override.
**Analog:** `src/main/resources/application.yml`

**H2 baseline — datasource + Flyway placeholders** (lines 25–46):

```yaml
spring:
  threads:
    virtual:
      enabled: true
  datasource:
    url: jdbc:h2:file:${MOCKBOARD_DATA_DIR:./data}/mockboard;MODE=PostgreSQL;DB_CLOSE_ON_EXIT=FALSE;INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON
    driver-class-name: org.h2.Driver
    username: sa
    password: ""
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    enabled: true
    locations: classpath:db/migration
    placeholders:
      jsonFormat: "FORMAT JSON"
```

**Actuator exposure (unchanged under PG)** (lines 51–55):

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info
```

**Apply to `application-postgres.yml`:**
- Override **only** `spring.datasource.*`, `spring.flyway.placeholders.jsonFormat`, and optionally `spring.datasource.hikari.maximum-pool-size`
- Use `${SPRING_DATASOURCE_URL:...}` / `USERNAME` / `PASSWORD` env placeholders (D-15/D-16)
- Set `driver-class-name: org.postgresql.Driver`; **no** H2 `INIT` clause in URL
- Set `spring.flyway.placeholders.jsonFormat: ""` (v1 Pitfall 2/4 — PG rejects `FORMAT JSON`)
- Do **not** duplicate `mock.*`, `server.*`, `management.*` unless PG-specific tuning needed; profile merges with base `application.yml`

**Target shape (from RESEARCH):**

```yaml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/mockboard}
    username: ${SPRING_DATASOURCE_USERNAME:mockboard}
    password: ${SPRING_DATASOURCE_PASSWORD:mockboard}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: ${SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE:10}
  flyway:
    placeholders:
      jsonFormat: ""
```

---

### `src/test/java/com/mockboard/MigrationPostgresIT.java` (test — extend)

**Role:** Assert V1–V3 Flyway on real PostgreSQL + jsonb round-trip.
**Analog:** self (v1 `01-05`); schema assertions reference `V1__init.sql`, `V2__phase3_schema.sql`, `V3__request_log.sql`

**Existing Testcontainers + placeholder pattern** (lines 25–40):

```java
@SpringBootTest
@Testcontainers
class MigrationPostgresIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void pgFlywayPlaceholders(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
    }
```

**Existing seed + JSON round-trip** (lines 45–61):

```java
@Test
void flywayMigratesAndJsonRoundTripsOnRealPostgres() {
    assertThat(repository.count()).isGreaterThanOrEqualTo(1);
    assertThat(repository.findByMethodAndPath("GET", "/hello")).isPresent();
    // ... save + reload MockConfig via repository
}
```

**V1 DDL targets** (`V1__init.sql` lines 5–19):

```sql
CREATE TABLE mock_endpoint ( ... config JSONB NOT NULL ... );
CREATE UNIQUE INDEX idx_mock_endpoint_method_path ON mock_endpoint (method, path);
```

**V2 DDL targets** (`V2__phase3_schema.sql` lines 3–12):

```sql
DROP INDEX IF EXISTS idx_mock_endpoint_method_path;
CREATE TABLE IF NOT EXISTS global_settings ( ... );
```

**V3 DDL targets** (`V3__request_log.sql` lines 2–28):

```sql
CREATE TABLE request_log ( ... attribution JSONB );
CREATE INDEX idx_request_log_timestamp ON request_log (timestamp DESC);
```

**Apply — extend with `JdbcTemplate` helpers:**
- `tableExists("mock_endpoint" | "global_settings" | "request_log")` → true
- `indexExists("idx_request_log_timestamp")` → true
- `indexExists("idx_mock_endpoint_method_path")` → **false** (dropped in V2)
- Rename or add test method `flywayAppliesV1ThroughV3OnRealPostgres()`; keep existing JSON round-trip
- Keep `@SpringBootTest` (no `RANDOM_PORT` — migration-only, no HTTP)
- Keep `postgres:16-alpine` (D-11)

---

### `src/test/java/com/mockboard/PostgresSmokeIT.java` (test — create)

**Role:** End-to-end chimney on real PG: admin POST → mock plane GET → 200.
**Analog:** `dispatch/BranchDispatchIT.java` + `MigrationPostgresIT` container setup

**Dual-port IT + `mock.port` registration** (`BranchDispatchIT` lines 30–50):

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BranchDispatchIT {

    private static int mockPort;

    @DynamicPropertySource
    static void registerMockPort(DynamicPropertyRegistry registry) {
        mockPort = findFreePort();
        registry.add("mock.port", () -> mockPort);
    }

    @Value("${local.server.port}")
    int serverPort;

    private RestClient adminClient() {
        return RestClient.create("http://localhost:" + serverPort);
    }

    private RestClient mockClient() {
        return RestClient.create("http://localhost:" + mockPort);
    }
```

**Admin create + mock hit pattern** (`BranchDispatchIT` lines 490–498, 89–93):

```java
CreateMockEndpointRequest request = new CreateMockEndpointRequest(method, path, config, 5, true);
MockEndpointCreateResponse created =
    adminClient().post().uri("/api/endpoints").body(request).retrieve()
        .body(MockEndpointCreateResponse.class);

mockClient().get().uri(path)
    .exchange((req, res) -> new Hit(res.getStatusCode(), res.bodyTo(String.class)));
```

**PG container from `MigrationPostgresIT`** — combine:

```java
@Container
@ServiceConnection
static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

@DynamicPropertySource
static void pgOverrides(DynamicPropertyRegistry registry) {
    registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
    registry.add("mock.port", () -> mockPort);  // findFreePort() same as BranchDispatchIT
}
```

**Apply:**
- Class name `PostgresSmokeIT` (`*IT` → Failsafe)
- One test: `createEndpointOnPostgresAndDispatch()` with unique path `"/pg-smoke-" + UUID`
- Minimal config: single default branch, static body `"ok"` (simpler than branch tests)
- Optional: assert `GET /actuator/health` contains `"UP"` (DATA-06) via `adminClient()` on `local.server.port`
- Use `CreateMockEndpointRequest` + `MockEndpointCreateResponse` from `com.mockboard.admin.dto`

---

### `docker-compose.yml` (deploy — create)

**Role:** Team reference: `app` + `postgres`, named volume, health-gated startup.
**Analog:** `Dockerfile` (ports 8080/8081, jar entrypoint); no existing compose file

**Dockerfile runtime baseline** (lines 9–16):

```dockerfile
FROM ghcr.io/graalvm/jdk-community:21
WORKDIR /app
COPY --from=build /build/target/mock-board-*.jar app.jar
ENV MOCKBOARD_DATA_DIR=/data
VOLUME /data
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

**Apply:**
- `postgres` service: `postgres:16-alpine`, `POSTGRES_DB/USER/PASSWORD=mockboard`
- Named volume `mockboard_pg_data` (D-12) — not bind mount
- `healthcheck` with `pg_isready`; `app.depends_on.postgres.condition: service_healthy`
- `app.build: .` (not jar mount — RESEARCH discretion)
- `app.environment`: `SPRING_PROFILES_ACTIVE=postgres`, `SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/mockboard`, username/password
- `ports`: `8080:8080`, `8081:8081`; optional `5432:5432` for local `-Postgres` dev
- Do **not** set `MOCKBOARD_DATA_DIR` on app when using PG profile

---

### `docs/DEPLOY.md` (documentation — create)

**Role:** H2 vs PG deployment, env table, health check, SSL note, IMEX pointer.
**Analog:** v1 `01-05-SUMMARY.md` (Podman/Testcontainers env); structure from RESEARCH §Code Examples

**Health check pattern** (`HealthCheckTest.java` lines 29–38):

```java
ResponseEntity<String> response = client.get()
    .uri("http://localhost:" + port + "/actuator/health")
    .retrieve()
    .toEntity(String.class);
assertThat(response.getBody()).contains("\"status\":\"UP\"");
```

**Repository seam (no code change)** (`MockEndpointRepository.java` lines 10–13):

```java
/**
 * Storage seam (DATA-02): all persistence flows through this Spring Data JPA repository, keeping
 * the rest of the app dialect-agnostic so "H2 now, PostgreSQL later" requires no call-site changes.
 */
```

**Apply — DEPLOY.md sections:**
1. **H2 default (local dev)** — no profile; `./data/` + `MOCKBOARD_DATA_DIR`; `scripts/start-dev.ps1`
2. **PostgreSQL (production)** — `SPRING_PROFILES_ACTIVE=postgres` + env table:

   | Variable | Purpose | Example |
   |----------|---------|---------|
   | `SPRING_PROFILES_ACTIVE` | Activate PG profile | `postgres` |
   | `SPRING_DATASOURCE_URL` | JDBC URL | `jdbc:postgresql://host:5432/mockboard` |
   | `SPRING_DATASOURCE_USERNAME` | DB user | `mockboard` |
   | `SPRING_DATASOURCE_PASSWORD` | DB password | *(secret)* |

3. **docker compose** — `docker compose up` / `podman compose up`
4. **Health check** — `curl http://localhost:8080/actuator/health` (db UP when connected)
5. **SSL (doc only)** — `?sslmode=require` on JDBC URL (D-18)
6. **Starting fresh on PG (DATA-07)** — profile → health → rebuild endpoints in UI; H2 `./data/` untouched
7. **Phase 11 IMEX pointer** — bulk export/import deferred (D-07)
8. **Testcontainers dev env** — Podman: `DOCKER_HOST`, `TESTCONTAINERS_RYUK_DISABLED=true` (from v1 01-05)

---

### `scripts/start-dev.ps1` (dev tooling — extend)

**Role:** Optional `-Postgres` switch for local PG联调.
**Analog:** self

**JDK + port bootstrap** (lines 8–33, 32–33):

```powershell
$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
# ... JDK 21 selection ...
$ServerPort = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { "18080" }
$MockPort = if ($env:MOCK_PORT) { $env:MOCK_PORT } else { "18081" }
```

**Backend spawn env block** (lines 77–88):

```powershell
Start-Process pwsh -ArgumentList @(
  "-NoExit", "-Command", @"
Set-Location '$RepoRoot'
`$env:SERVER_PORT='$ServerPort'
`$env:MOCK_PORT='$MockPort'
$mvnCmd
"@
)
```

**Apply:**
- Add param `[switch]$Postgres` at script top
- When `-Postgres`: set `$env:SPRING_PROFILES_ACTIVE = 'postgres'` in backend child process
- Before backend start: if compose file exists, run `docker compose up postgres -d` (or `podman compose`)
- Default datasource env aligned with compose: `jdbc:postgresql://localhost:5432/mockboard`, user/pass `mockboard`
- Keep dev ports 18080/18081 unchanged (D-03 + STATE.md)
- H2 path: no `-Postgres` → zero behavior change (D-02)

---

### `Dockerfile` (container — extend)

**Role:** Dual-mode — H2 `/data` default; compose overrides via env/profile.
**Analog:** self

**Current single-mode H2 image** (full file):

```dockerfile
ENV MOCKBOARD_DATA_DIR=/data
VOLUME /data
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

**Apply:**
- Keep H2 default unchanged (no profile in image)
- Add comment block documenting PG mode: compose sets `SPRING_PROFILES_ACTIVE=postgres` + `SPRING_DATASOURCE_*`; `/data` volume unused in PG mode
- Optional: `ENV SPRING_PROFILES_ACTIVE=""` documentation only — do not bake PG credentials into image
- No second stage or alternate ENTRYPOINT required (D-13)

---

### `README.md` (documentation — extend)

**Role:** Link to `docs/DEPLOY.md` (D-14).
**Analog:** self (currently one-line title)

**Apply:** Add "Deployment" section with link to `docs/DEPLOY.md`; note H2 default vs `postgres` profile.

---

## Integration Points

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         Spring Boot Application                          │
├─────────────────────────────────────────────────────────────────────────┤
│  application.yml (H2 default)                                            │
│       │                                                                  │
│       ├── no profile ──▶ H2 file ./data/mockboard (MOCKBOARD_DATA_DIR) │
│       │                                                                  │
│       └── profile=postgres ──▶ application-postgres.yml merge            │
│                │                                                         │
│                ▼                                                         │
│         SPRING_DATASOURCE_* ──▶ PostgreSQL (compose / cloud / TC)        │
│                │                                                         │
│                ▼                                                         │
│         Flyway V1–V3 (jsonFormat="" on PG)                               │
│                │                                                         │
│                ▼                                                         │
│         MockEndpointRepository (unchanged call sites)                    │
└─────────────────────────────────────────────────────────────────────────┘

External wiring:
  start-dev.ps1 -Postgres  ──▶ SPRING_PROFILES_ACTIVE + compose postgres service
  docker-compose.yml       ──▶ app env overrides + postgres:16-alpine volume
  mvn verify               ──▶ MigrationPostgresIT + PostgresSmokeIT (Testcontainers)
```

| Integration | From | To | Mechanism |
|-------------|------|-----|-----------|
| Profile activation | CLI / compose / script | `application-postgres.yml` | `SPRING_PROFILES_ACTIVE=postgres` |
| Datasource | Env vars | HikariCP | `SPRING_DATASOURCE_URL/USERNAME/PASSWORD` |
| Flyway portability | Profile YAML + IT override | `V1__init.sql` `${jsonFormat}` | H2: `"FORMAT JSON"`; PG: `""` |
| Health probe | Load balancer / ops | DB state | `/actuator/health` → `DataSourceHealthIndicator` |
| Dev PG instance | `start-dev.ps1 -Postgres` | localhost:5432 | `docker compose up postgres -d` |
| Storage seam | All admin/dispatch code | DB | `MockEndpointRepository` — no Phase 8 Java changes |

**Pitfall guards (from v1 + RESEARCH):**
- PG URL must not include H2 `INIT=CREATE DOMAIN`
- `application-postgres.yml` must set `jsonFormat: ""` for production, not only in IT
- Compose `depends_on` + postgres `healthcheck` before app start
- Actuator stays `health,info` only

---

## Test Patterns

### Framework split

| Pattern | Surefire (`*Test`) | Failsafe (`*IT`) |
|---------|-------------------|------------------|
| Config | `pom.xml` `<include>**/*Test.java</include>` | `<include>**/*IT.java</include>` |
| DB | H2 in-memory/file (default) | Testcontainers `postgres:16-alpine` |
| Gate | `./build.ps1 -q test` | `./build.ps1 verify` |

**CI** (`.github/workflows/ci.yml`):

```yaml
- name: Verify (unit tests + Testcontainers PG integration tests)
  run: ./mvnw -B verify
```

### Phase 8 test matrix

| Req | Behavior | Test class | Command |
|-----|----------|------------|---------|
| DATA-04 | PG profile boots + admin/mock work | `PostgresSmokeIT` | `./build.ps1 -q -Dit.test=PostgresSmokeIT verify` |
| DATA-04 | No profile → H2 default | `HealthCheckTest` (existing) | `./build.ps1 -q test` |
| DATA-05 | V1–V3 schema on real PG | `MigrationPostgresIT` (extended) | `./build.ps1 -q -Dit.test=MigrationPostgresIT verify` |
| DATA-05 | PG admin + dispatch chimney | `PostgresSmokeIT` | same as DATA-04 smoke |
| DATA-06 | Actuator health UP on PG | `PostgresSmokeIT` (optional assertion) + DEPLOY.md curl | verify + manual |
| DATA-07 | H2 default unchanged | existing Surefire suite | `./build.ps1 -q test` |
| DATA-07 | Empty PG + Flyway seed | `MigrationPostgresIT` `count() >= 1` | verify |

### Testcontainers pattern (shared by both PG ITs)

```java
@Container
@ServiceConnection
static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

@DynamicPropertySource
static void pgFlywayPlaceholders(DynamicPropertyRegistry registry) {
    registry.add("spring.flyway.placeholders.jsonFormat", () -> "");
    // PostgresSmokeIT only: registry.add("mock.port", () -> findFreePort());
}
```

- `@ServiceConnection` injects datasource — **do not** duplicate JDBC URL in `@DynamicPropertySource`
- `jsonFormat` override: belt-and-suspenders with `application-postgres.yml` (matches v1 `MigrationPostgresIT`)
- Windows/Podman: `DOCKER_HOST`, `TESTCONTAINERS_RYUK_DISABLED=true`, `podman machine start` (v1 01-05)

### Schema assertion helpers (new in `MigrationPostgresIT`)

Query `information_schema.tables` / `pg_indexes` (or `DatabaseMetaData`) via autowired `JdbcTemplate`:

```java
private boolean tableExists(String name) {
    Integer count = jdbc.queryForObject(
        "SELECT COUNT(*) FROM information_schema.tables WHERE table_name = ?",
        Integer.class, name);
    return count != null && count > 0;
}
```

### Smoke IT minimal request body

Reuse `BranchDispatchIT` single-branch static body:

```java
MockConfig config = new MockConfig("pg smoke", null, "ok", "text/plain", null, null, null);
CreateMockEndpointRequest request = new CreateMockEndpointRequest("GET", path, config, 5, true);
```

### What stays on H2 only

Per CONTEXT deferred: all other `*IT` classes (`BranchDispatchIT`, `RequestLogIT`, `FaultDispatchIT`, etc.) continue default H2 — no `@Testcontainers` migration.

---

## PATTERN MAPPING COMPLETE

**Output:** `.planning/phases/08-postgresql/08-PATTERNS.md`
