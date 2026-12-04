# 環境変数とパラメータ

## アプリケーション

本番を含むすべての環境で必須。`application.properties` に既定値を持たないため、接続先 URL を指定しないと起動に失敗する。

| 環境変数 | 説明 | 例 |
|---|---|---|
| `SPRING_DATASOURCE_URL` | PostgreSQL の JDBC URL | `jdbc:postgresql://<ホスト>:5432/<データベース>` |
| `SPRING_DATASOURCE_USERNAME` | 接続ユーザー | - |
| `SPRING_DATASOURCE_PASSWORD` | 接続パスワード | - |

次は任意。`application.properties` に既定値を持つ。

| 環境変数 | 説明 | 既定値 |
|---|---|---|
| `ZIPCLOUD_BASE_URL` | zipcloud の接続先 | `https://zipcloud.ibsnet.co.jp` |
| `ZIPCLOUD_CONNECT_TIMEOUT` | zipcloud への接続のタイムアウト | `2s` |
| `ZIPCLOUD_READ_TIMEOUT` | zipcloud の応答を待つタイムアウト | `5s` |
| `MANAGEMENT_TRACING_EXPORT_OTLP_ENABLED` | トレースを OTLP で送るか | `false` |
| `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` | トレースの送り先（例：`http://<collector>:4318/v1/traces`） | なし |
| `MANAGEMENT_OTLP_METRICS_EXPORT_ENABLED` | メトリクスを OTLP で送るか | `false` |
| `MANAGEMENT_OTLP_METRICS_EXPORT_URL` | メトリクスの送り先（例：`http://<collector>:4318/v1/metrics`） | なし |
| `MANAGEMENT_TRACING_SAMPLING_PROBABILITY` | トレースを記録する要求の割合 | `0.1` |

そのほかの Spring Boot のプロパティも、同じ規則の環境変数で上書きできる。

## 開発環境

開発コンテナと PostgreSQL に `.devcontainer/compose.yaml` で設定する値。いずれもローカル開発専用で、本番では使わない。

| サービス | 環境変数 | 値 | 説明 |
|---|---|---|---|
| `app` | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://db:5432/app` | 開発用データベースの接続先 |
| `app` | `SPRING_DATASOURCE_USERNAME` | `app` | 接続ユーザー |
| `app` | `SPRING_DATASOURCE_PASSWORD` | `app` | 接続パスワード |
| `db` | `POSTGRES_USER` | `app` | PostgreSQL の管理ユーザー |
| `db` | `POSTGRES_PASSWORD` | `app` | 管理ユーザーのパスワード |
| `db` | `POSTGRES_DB` | `app` | 初回起動時に作るデータベース |

`POSTGRES_*` は DB の volume を初めて作るときにのみ反映される。変更後は [README](../README.md#データベース) の手順で初期化する。

## テスト

| 設定場所 | パラメータ | 値 | 説明 |
|---|---|---|---|
| `build.gradle.kts` の `Test` タスク | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://db:5432/app_test` | IT の接続先。ユーザーとパスワードは開発環境の値を使う |
| `build.gradle.kts` の `test` タスク | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://unit-tests-use-no-database.invalid/none` | UT が DB に繋がないための、解決できない接続先 |
| `build.gradle.kts` の `test` タスク | `ZIPCLOUD_BASE_URL` | `https://unit-tests-use-no-network.invalid` | UT が zipcloud に繋がないための、解決できない接続先 |
| `endpointTest` を実行するシェル | `ENDPOINT_TEST_BASE_URL` | 例：`https://staging.example.com` | エンドポイント試験の接続先。無ければ同じ JVM の中でアプリを起動する。`integrationTest` には渡らない |
| `build.gradle.kts` の `pitest`（`-Ppitest.full` の時のみ） | `-Dspring.datasource.url` | `jdbc:postgresql://db:5432/app_test` | IT を含む PIT の子の JVM の接続先。Dev Container の `SPRING_DATASOURCE_URL`（開発用の DB）を上書きする |
| `build.gradle.kts` の `pitest`（`-Ppitest.full` の時のみ） | `-Dzipcloud.base-url` | `https://pitest-uses-no-network.invalid` | PIT の試験が zipcloud に繋がないための、解決できない接続先 |
| `.tbls.yml` | `dsn` | `postgres://app:app@db:5432/app_test?sslmode=disable` | ER 図の生成元 |

## イメージのビルド

`.devcontainer/Dockerfile` のビルド引数。変更するときは、同じファイルの SHA-256 も合わせて更新する。

| ビルド引数 | 既定値 | 説明 |
|---|---|---|
| `TYPOS_VERSION` | `1.52.0` | typos のバージョン |
| `TBLS_VERSION` | `1.96.1` | tbls のバージョン |

## Agent

| 環境変数 | 説明 |
|---|---|
| `CLAUDE_PROJECT_DIR` | プロジェクトのルート。Claude Code が設定し、Stop hook が参照する |
| `AGENT_APP_ID` | GitHub App の ID。`.github/agent-app.env` で定義する |
| `AGENT_APP_INSTALLATION_ID` | GitHub App の Installation ID。`.github/agent-app.env` で定義する |
| `AGENT_APP_KEY` | GitHub App の秘密鍵のパス。既定値は `~/.config/claude-code-coding-agent/key.pem` |
| `GH_TOKEN` | `scripts/agent-github-token.sh` で発行した App のトークン。`gh` が参照する。`git push` では `gh auth git-credential` を指定したときのみ使われ、指定しないと人の認証情報で push し得る |
