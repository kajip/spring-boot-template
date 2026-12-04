# 設計：UT と IT を対象にした PIT の定期実行

**状態：実装済み（`ci/scheduled-full-pitest`）。ワークフローの手動実行による確認はマージ後に行う。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が提案し、利用者が会話で了承した事項、「（設計者判断・未確認）」は本書で初めて示す事項である。

## 目的

PR ごとの PIT（UT のみ）とは別に、UT と IT の両方を対象にした PIT を定期的に流し、試験全体の質を確かめる。（利用者）

## 前提

- `check` の PIT は UT のみを対象とする（`build.gradle.kts` の `testSourceSets`）。IT は変異のたびに Spring と PostgreSQL の起動を繰り返し遅いため、PR ごとには流さない。（利用者）
- Gradle の PIT プラグインは `pitest` タスク 1 つにだけ設定を流し込む。
- PIT が試験に使う子の JVM は、Dev Container の環境変数 `SPRING_DATASOURCE_URL`（開発用の DB `app`）を引き継ぐ。

## 目標

- `./gradlew pitest -Ppitest.full` で、UT と IT を対象に PIT を流す。（利用者、案 A）
- GitHub Actions のワークフローで、これを定期的に流す。
- ミューテーションスコアが閾値を下回ればワークフローを失敗にし、GitHub の通常の通知で知る。レポートは artifact として保存する。（利用者、案 A）

## 目標としないこと（設計者判断）

- Issue の自動起票（利用者は通知のみを選んだ）
- PR ごとの PIT の変更
- テストの結果報告書の作成（別件）。保存したレポートはその材料になる。

## 失敗とみなすこと

- `-Ppitest.full` の PIT が、開発用の DB `app` を書き換える。
- 本物の zipcloud を呼ぶ。
- 引数なしの `pitest`（`check` の中）の振る舞いが変わる。
- 閾値を下回ってもワークフローが成功する。

## 方式

### 選んだ方式

- 今の `pitest` タスクを Gradle のプロパティ `pitest.full` で切り替える。（利用者、案 A）
- `AddressEndpointTests` を PIT の対象から外す。（利用者、案 1）zipcloud を余計に呼ばないため、また zipcloud の一時的な不調で試験が失敗すると PIT がそれを「検出」と数え、スコアが実際より高く出るためである。

### 検討した方式

| 論点 | 方式 | 利点 | 欠点 |
|---|---|---|---|
| 結果の扱い | A. ワークフローを失敗にし、レポートを artifact に保存（採用） | 簡単で、下回ったことに確実に気づける | － |
| | B. A に加えて Issue を起票 | 対処すべき課題が残る | 仕組みが増える |
| | C. 失敗にせず、レポートのみ | 傾向を見られる | 下回っても気づかない |
| zipcloud の IT | 1. PIT から外す（採用） | 呼び出しが増えない。スコアが相手に左右されない | 住所の IT の強さは測れない |
| | 2. 含める | IT すべてを測れる | 1 回で数十回呼ぶ。相手の不調でスコアが水増しされる |
| 作り | A. `pitest` をプロパティで切り替える（採用） | プラグインの作りに沿い、壊れにくい。差分が小さい | 同じタスクの振る舞いが変わるため、注釈で補う |
| | B. 専用タスク `pitestFull` を足す | 名前で目的が分かる | プラグインの設定を自前で写す必要があり、更新で壊れやすい |

## 設計

### Gradle（設計者判断・未確認）

`pitest.full` プロパティがあるときだけ、`pitest` の設定を次のように変える。無いときは今のままとする。

| 設定 | 引数なし（今のまま） | `-Ppitest.full` |
|---|---|---|
| 対象の試験 | UT（`test`） | UT と IT（`test`、`integrationTest`） |
| 外す試験 | なし | `AddressEndpointTests` |
| 子の JVM の DB の接続先 | 指定なし（UT は DB に繋がない） | `-Dspring.datasource.url=jdbc:postgresql://db:5432/app_test` |
| 子の JVM の zipcloud の接続先 | 指定なし | `-Dzipcloud.base-url=https://pitest-uses-no-network.invalid`（どの試験も zipcloud に繋がないことを保証する） |
| レポートの場所 | `build/reports/pitest` | `build/reports/pitest-full` |
| 閾値 | 80% | 80% |

- system property は環境変数より優先されるため、子の JVM が引き継ぐ `SPRING_DATASOURCE_URL` を上書きできる。
- PR ごとの PIT と定期実行の PIT が同じ閾値を持つことで、「IT を加えても質が下がらない」ことを確かめる。

### ワークフロー（設計者判断・未確認）

`.github/workflows/full-pitest.yml` を新設する。

- 契機：毎週月曜 03:00（JST、UTC では日曜 18:00）の定期実行と、手動の実行（`workflow_dispatch`）
- 手順：`check.yml` と同じく Dev Container を起動し、その中で `./gradlew --console=plain pitest -Ppitest.full` を流す。
- 結果：成否にかかわらず `build/reports/pitest-full` を artifact として保存する（保存期間は 90 日）。
- 権限は `contents: read` のみとする。
- タイムアウトは 60 分とする。IT を含む PIT の所要時間は、実装の時に測って見直す。

### 文書

- README：「静的解析」の表と PIT のレポートの場所に、定期実行の PIT を加える。
- `doc/guards.md`：PIT の行に、定期実行で UT と IT を対象にすることを加える。
- `doc/parameters.md`：`-Ppitest.full` の時の子の JVM の system property。

## 成功の基準

1. `generateDocs` と `check` が成功する。引数なしの `pitest` の結果（対象の試験、レポートの場所）は変わらない。
2. Dev Container の中で `./gradlew pitest -Ppitest.full` が成功し、`build/reports/pitest-full` に IT を含む結果が出る。
3. その実行の後、開発用の DB `app` に変化がない（`greeting` の件数が変わらない）。
4. `AddressEndpointTests` が PIT で流れない。
5. ワークフローを手動で実行して成功し、レポートが artifact に残る。

## 実装後の記録

- 手元での `./gradlew pitest -Ppitest.full` は 37 秒、変異 39 個をすべて検出した（100%）。UT のみの PIT では検出できなかった `ZipcloudClientConfiguration` の Bean 定義も、IT により検出された。
- 開発用の DB `app` は実行の前後ともテーブルが 0 個で、IT が接続していないことを確かめた（接続していれば Flyway がテーブルを作る）。
- タイムアウトは 60 分のままとした。

## 実装者に委ねること

- プロパティの読み方（`providers.gradleProperty` など）
- PIT のプラグインの設定名（`excludedTestClasses`、`jvmArgs`、`reportDir` など）の確かめ
- artifact を保存するアクションの版の固定方法（`check.yml` と同じく SHA で固定する）
