# 設計：OpenTelemetry によるトレースとメトリクス

**状態：実装済み（`feat/opentelemetry`）。実装で変えた点は「実装後の記録」に記す。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が提案し、利用者が会話で了承した事項、「（設計者判断・未確認）」は本書で初めて示す事項である。

## 目的

このテンプレートから作るアプリが、トレースとメトリクスを OpenTelemetry で送り出せるようにする。（利用者）送り先は AWS とする。（利用者）

## 前提

- Spring Boot 4.2 の BOM に `spring-boot-starter-opentelemetry` がある（手元の BOM で確認。OpenTelemetry 1.68.0、Micrometer Tracing 1.8.0）。
- AWS では、アプリが OTLP で送り、ADOT Collector（AWS が配布する OpenTelemetry Collector）が受けて、トレースを X-Ray に、メトリクスを CloudWatch に流すのが一般的である（設計者の知識による。AWS の資料では未確認）。
- デプロイ先の構成（ECS、EKS、EC2 など）は決まっていない。
- 以前、Docker の VM（colima、4GB）のメモリ不足でビルドが落ちたことがある。

## 目標

- Spring Boot 標準の starter（`spring-boot-starter-opentelemetry`）で、トレースとメトリクスを OTLP で送れるようにする。（利用者、案 A）
- 送るかどうかと送り先は、環境変数で指定する。デプロイ先では、そこに置く Collector を送り先にする。
- 手元の Dev Container で、トレースとメトリクスを画面で見られるようにする。受け手は `grafana/otel-lgtm` とし、Compose の profile で、見たい時だけ起動する。（利用者、案 A）
- AWS で受ける形は文書で説明する。（利用者、案 1）

## 目標としないこと

- AWS 側の Collector の設定ファイル（試験で確かめられないため）（利用者、案 1）
- ログの送信（Spring Boot 4.2 はログを OpenTelemetry に流す仕組みを標準では持たない）（設計者判断・未確認）
- JDBC の計装（Spring Boot 本体の対象外で、別のプロジェクトが要る）（設計者判断・未確認）
- メトリクスやトレースの独自の計測点の追加（設計者判断・未確認）

## 失敗とみなすこと

- 受け手を起動していない手元や CI で、アプリが送信に失敗し続けてログを汚す。
- 試験の実行中に、外へ送信する。
- 受け手のコンテナが Dev Container と一緒に常に起動し、メモリを圧迫する。
- 見本として真似した時に、送り先を設定し忘れても気づけない（送信を有効にしたのに送り先が無い、など）。

## 方式

### 選んだ方式

- Spring Boot 標準の starter を使う。（利用者、案 A）
- テンプレートには、アプリ側の作りと手元での確認までを含める。AWS 側は文書のみとする。（利用者、案 1）
- 手元の受け手は `grafana/otel-lgtm` とし、必要な時だけ起動する。（利用者、案 A）

### 検討した方式

| 論点 | 方式 | 利点 | 欠点 |
|---|---|---|---|
| 計装の方法 | A. Spring Boot 標準の starter（採用） | 版を Spring Boot が管理する。Actuator と自然に繋がる | 計装は Spring が対応する範囲に限られる |
| | B. OpenTelemetry の Java エージェント | コードを変えずに幅広く自動で計装できる | jar の版を自前で管理する。試験で確かめにくい |
| | C. OpenTelemetry コミュニティの starter | 依存の追加だけで自動計装できる | 版を Spring Boot が管理しない。A と重なる |
| AWS 側の範囲 | 1. アプリ側と手元での確認まで（採用） | すべて手元で確かめられる | AWS 側の設定は別に用意する |
| | 2. ADOT Collector の設定も含める | AWS への道筋が残る | 試験で確かめられない |
| 手元の受け手 | A. otel-lgtm を必要な時だけ起動（採用） | 1 つの画面で見られる。普段はメモリを使わない | 起動の手間 |
| | B. otel-lgtm を常に起動 | 手間がない | メモリを圧迫する |
| | C. Collector のログのみ | 軽い | トレースの繋がりを目で追えない |

## 設計

### 送信の既定（設計者判断・未確認）

- `application.properties` では、トレースとメトリクスの送信をどちらも無効にする。受け手の無い手元、CI、試験で、送信の失敗を出さないためである。
- デプロイ先では、環境変数で送信を有効にし、送り先を指定する。

| 用途 | プロパティ | 環境変数 | 既定 |
|---|---|---|---|
| トレースの送信 | `management.tracing.export.otlp.enabled` | `MANAGEMENT_TRACING_EXPORT_OTLP_ENABLED` | `false` |
| トレースの送り先 | `management.opentelemetry.tracing.export.otlp.endpoint` | `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | なし |
| メトリクスの送信 | `management.otlp.metrics.export.enabled` | `MANAGEMENT_OTLP_METRICS_EXPORT_ENABLED` | `false` |
| メトリクスの送り先 | `management.otlp.metrics.export.url` | `MANAGEMENT_OTLP_METRICS_EXPORT_URL` | なし |
| サンプリングの確率 | `management.tracing.sampling.probability` | `MANAGEMENT_TRACING_SAMPLING_PROBABILITY` | Spring Boot の既定（0.1） |

- プロパティの名前は、資料の要約から拾ったものを含む。実装の時に、jar に同梱の configuration metadata で確かめる。
- ログとトレースの紐づけ（ログに `[traceId-spanId]` を付ける）は、Spring Boot の既定で有効になる。そのまま使う。

### 手元での確認（設計者判断・未確認）

- `.devcontainer/compose.yaml` に、`grafana/otel-lgtm` のサービス `lgtm` を足す。Compose の profile `observability` に入れ、Dev Container の起動では立ち上がらないようにする。イメージは digest で固定する。
- 手元で送るための Spring のプロファイル `otel-local`（`application-otel-local.properties`）を設ける。送信を有効にし、送り先を `lgtm` にし、サンプリングを 1.0（すべての要求）にする。
- 手順は次のとおり。
  1. ホストで `docker compose -f .devcontainer/compose.yaml --profile observability up -d lgtm`
  2. Dev Container の中で `SPRING_PROFILES_ACTIVE=otel-local ./gradlew bootRun`
  3. ブラウザで Grafana（3000 番）を開く
  4. 終わったら `lgtm` を止める
- `.devcontainer/` を変えるため、Dev Container を `--remove-existing-container` で作り直して確かめる。

### 試験（設計者判断・未確認）

- `@SpringBootTest` では、データを送る部品は自動では作られない（Spring Boot の資料による）。
- エンドポイント試験が同じ JVM の中で起動するアプリは `SpringApplication` で起動するため、`application.properties` の既定（送信しない）が効く。
- 試験として次を確かめる。
  - 既定の設定では、トレースとメトリクスを送る部品が作られない。
  - トレースが有効なとき、HTTP の要求ごとにスパンが作られ、`RestClient` で外へ出る呼び出しに `traceparent` ヘッダが付く（zipcloud は呼ばず、偽のサーバーで確かめる）。
- 確かめ方の細部（試験用の starter の要否、`@AutoConfigureTracing` を使うか）は実装に委ねる。

### 文書

- README に「観測（OpenTelemetry）」の節を設ける。手元で見る手順と、AWS で受ける形を書く。AWS で受ける形とは、ADOT Collector をデプロイ先に置き、アプリの送り先をそこに向けることを指す。
- `doc/parameters.md`：上の環境変数
- `doc/directory-structure.md`：`application-otel-local.properties` を追加した場合

## 成功の基準

1. `generateDocs` と `check` が成功する。
2. 既定の設定でアプリを起動しても、送信の失敗がログに出ない。
3. `lgtm` を起動し、`otel-local` でアプリを動かすと、Grafana で次が見られる。
   - `GET /greetings` のトレース
   - `GET /addresses/1000001` のトレースで、zipcloud の呼び出しが子のスパンとして繋がっている
   - JVM や HTTP のメトリクス
4. ログに trace ID が出る。
5. Dev Container の通常の起動では `lgtm` が立ち上がらない。
6. `scripts/smoke-test.sh` が成功する。

## 実装後の記録

- プロパティの名前は、jar に同梱の configuration metadata で確かめた。`management.otlp.metrics.export.enabled` は既定が `true` のため、明示的に `false` にすることが必須である。
- `otel-local` では、手元で早く見られるよう、メトリクスの送信間隔を 10 秒にした（既定は 1 分）。
- `traceparent` の伝播の試験は IT に置いた。スライスの試験（`@RestClientTest`）では何もしない tracer が使われ、伝播を確かめられないため。
- `lgtm` は Dev Container と同じ Compose のプロジェクト名（`-p spring-boot-template_devcontainer`）で起動しないと、別のネットワークに立ち、アプリから見えない。手順に明記した。
- 手元で確かめた結果：
  - Tempo に `/greetings`、`/addresses/{zipcode}` のトレースが届き、zipcloud の呼び出しが子のスパンとして繋がった。
  - Prometheus に HTTP と JVM のメトリクスが届いた。
  - 既定の設定でも、要求の処理中のログに trace ID が付いた。
  - 既定の設定で 75 秒動かして、送信の失敗のログが無かった。
  - `lgtm` は約 580MB のメモリを使った。

## 実装者に委ねること

- プロパティの正確な名前の確かめ（configuration metadata による）
- `otel-lgtm` のイメージの版と、公開するポート
- 試験の作り（上の 2 点を確かめる方法）
