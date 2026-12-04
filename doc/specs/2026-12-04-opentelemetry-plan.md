# OpenTelemetry によるトレースとメトリクス 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `spring-boot-starter-opentelemetry` でトレースとメトリクスを OTLP で送れるようにし、既定では送らず、環境変数かプロファイル `otel-local` で有効にする。手元では `grafana/otel-lgtm` を Compose の profile で必要な時だけ起動して見る。

**Architecture:** 依存の追加と `application.properties` の既定（送信しない）だけでアプリ側は完結する。`application-otel-local.properties` が送信を有効にし、送り先を Compose のサービス `lgtm` に向ける。試験は、既定で送る部品が作られないことと、トレースが有効な時に `RestClient` の呼び出しへ `traceparent` が付くことを確かめる。

**Tech Stack:** Spring Boot 4.2（`spring-boot-starter-opentelemetry`、Micrometer Tracing 1.8.0、OpenTelemetry 1.68.0、`micrometer-registry-otlp`）、Docker Compose、`grafana/otel-lgtm`

**Spec:** `doc/specs/2026-12-04-opentelemetry-design.md`

## Global Constraints

- プロパティ（configuration metadata で確認済み）：
  - `management.tracing.export.otlp.enabled`（既定 true）
  - `management.opentelemetry.tracing.export.otlp.endpoint`
  - `management.otlp.metrics.export.enabled`（既定 true）
  - `management.otlp.metrics.export.url`
  - `management.tracing.sampling.probability`（既定 0.1）
- `application.properties`：トレースとメトリクスの送信を `false` にする。
- `application-otel-local.properties`：
  - 送信を `true` にする
  - トレースの送り先は `http://lgtm:4318/v1/traces`、メトリクスの送り先は `http://lgtm:4318/v1/metrics`
  - サンプリングは `1.0`
- Compose：サービス `lgtm`、profile `observability`、イメージは digest で固定する。Grafana の 3000 番をホストへ公開する。
- Gradle は `npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>`（以下 `GW`）。各タスクのコミット前に `GW spotlessApply generateDocs check` を通す。
- `.devcontainer/` の変更後は `npx -y @devcontainers/cli up --workspace-folder . --remove-existing-container` で作り直す。

## Review Focus

1. 既定の設定で起動したアプリが、送信の失敗（`localhost:4318` への接続エラー）をログに出さないこと（Task 1 Step 4）。
2. 試験の実行中に外へ送らないこと（Task 1 の試験、および `check` のログに OTLP の接続エラーが無いこと）。
3. Dev Container の通常の起動で `lgtm` が立ち上がらないこと（Task 2 Step 3）。
4. zipcloud の呼び出しが、`GET /addresses/{zipcode}` のトレースの子のスパンとして繋がること（Task 2 Step 4）。

---

### Task 1: 依存、既定の設定、試験

**Files:**
- Modify: `build.gradle.kts`（`implementation("org.springframework.boot:spring-boot-starter-opentelemetry")`。試験用の starter が要れば追加）
- Modify: `src/main/resources/application.properties`
- Create: `src/main/resources/application-otel-local.properties`
- Test: `src/integrationTest/java/org/kajip/app/TelemetryExportTests.java`（`@IntegrationTest`、`@SpringBootTest`）
- Test: `src/test/java/org/kajip/app/address/client/ZipcloudTracePropagationTests.java`（`@UnitTest`）

- [ ] **Step 1: 失敗する試験を書く**

`TelemetryExportTests`：
```java
@Test void tracesAreNotExportedByDefault()
// 起動したコンテキストの Environment で management.tracing.export.otlp.enabled が "false"
@Test void metricsAreNotExportedByDefault()
// 同じく management.otlp.metrics.export.enabled が "false"
```
`ZipcloudTracePropagationTests`：
- トレースを有効にした最小のコンテキスト（`ZipcloudClientConfiguration` と、Spring Boot の RestClient とトレースの自動設定）で `RestClient.Builder` を得て、`MockRestServiceServer` を当てる。
- `ZipcloudClient.search` を、観測（`Observation`）の中で呼ぶ。
- 要求に `traceparent` ヘッダがあることを確かめる。

```java
@Test void zipcloudCallsCarryTheTraceContext()
// server.expect(requestTo(...)).andExpect(header("traceparent", matchesPattern("00-[0-9a-f]{32}-[0-9a-f]{16}-0[01]")))
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*ZipcloudTracePropagationTests'` と `GW integrationTest --tests '*TelemetryExportTests'`
Expected:
- 依存が無いため、コンパイルエラーか `traceparent` が無いことで失敗する。
- 既定の設定の試験は、プロパティが未設定（`null`）で失敗する。

- [ ] **Step 3: 実装する**

依存、`application.properties` の 2 行（理由を注釈で残す）、`application-otel-local.properties`（Global Constraints の値）。

- [ ] **Step 4: 既定で送らないことを確かめる**

Run: `scripts/smoke-test.sh`、および `GW check` のログで `4318` と `Failed to export` を検索する。
Expected: スモークテストが成功し、送信の失敗のログが無い。

- [ ] **Step 5: コミット**

`feat: add OpenTelemetry tracing and metrics, off by default`

---

### Task 2: 手元の受け手と文書

**Files:**
- Modify: `.devcontainer/compose.yaml`（サービス `lgtm`）
- Modify: `README.md`、`doc/parameters.md`、`doc/directory-structure.md`

- [ ] **Step 1: `lgtm` を足す**

`grafana/otel-lgtm` の最新の版を digest で固定する。`profiles: [observability]`、`ports: ["3000:3000"]`。OTLP（4318）は Compose のネットワーク内でのみ使うため公開しない。

- [ ] **Step 2: Dev Container を作り直す**

Run: `npx -y @devcontainers/cli up --workspace-folder . --remove-existing-container`

- [ ] **Step 3: 通常の起動で `lgtm` が立ち上がらないことを確かめる**

Run: `docker ps --format '{{.Names}}' | grep lgtm`
Expected: 何も出ない。

- [ ] **Step 4: 手元で見えることを確かめる**

1. `docker compose -f .devcontainer/compose.yaml --profile observability up -d lgtm`
2. Dev Container の中で `SPRING_PROFILES_ACTIVE=otel-local ./gradlew bootRun` を起動する。
3. `curl localhost:8080/greetings` と `curl localhost:8080/addresses/1000001` を 1 回ずつ実行する。
4. 1〜2 分待ってから、Grafana の API で確かめる（`admin`/`admin`）。
   - Tempo のデータソースで、サービス `spring-boot-template` のトレースが見つかる。
   - `/addresses/1000001` のトレースに、zipcloud への HTTP のスパンが子として含まれる。
   - Prometheus のデータソースで、`http_server_requests` などのメトリクスが見つかる。
5. アプリのログに `[<traceId>-<spanId>]` が出ていることを確かめる。
6. 確かめた後、`bootRun` と `lgtm` を止める（`docker compose ... --profile observability stop lgtm` と `rm -f lgtm`）。`down -v` は使わない。

- [ ] **Step 5: 文書を更新する**

- README に「観測（OpenTelemetry）」の節を設ける。内容は次のとおり。
  - 既定では送らないこと
  - デプロイ先では環境変数で送信を有効にし、送り先を指定すること
  - AWS ではデプロイ先に ADOT Collector を置き、その OTLP の受け口を送り先にすること（Collector から X-Ray と CloudWatch へ流す。AWS 側の設定はこのテンプレートの範囲外）
  - 手元で見る手順（Step 4 の 1〜3 とブラウザで `http://localhost:3000`）
  - JDBC とログの送信は対象外であること
- `doc/parameters.md`：Global Constraints の 5 つのプロパティを環境変数の形で、「アプリケーション」の任意の表に加える。
- `doc/directory-structure.md`：`application-otel-local.properties`

- [ ] **Step 6: コミット**

`feat: view traces and metrics locally with an on-demand otel-lgtm`
