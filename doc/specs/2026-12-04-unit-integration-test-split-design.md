# 設計：UT と IT の分離

**状態：実装済み（`test/split-unit-integration`）。実装で変えた点は「実装後の変更」に記す。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が決めた事項で、利用者の確認を経ていない。

## 目的

後日、テスト仕様書と結果報告書を発行するときに、UT と IT それぞれの集計を出せるようにする。（利用者）

報告書に載せる想定の情報は次のとおり。（利用者）

- UT と IT それぞれの総数と実施件数（`build` で全件を実行するので同じ値になる想定）
- テストの品質：カバレッジ率、PIT の結果
- 静的解析の結果

あわせて、PIT の実行を効率化する。（利用者）

## 範囲

- **今回：** UT と IT を分け、それぞれの結果（JUnit の XML、JaCoCo、PIT）を別のファイルとして残すところまで。（利用者）
- **別件：** 報告書を生成する仕組み。（利用者）

## 目標としないこと

- 報告書の生成と書式の決定
- CI のワークフローの変更（`check` を実行する構成のまま、`integrationTest` も `check` に含める）
- 閾値の引き下げ（JaCoCo と PIT の 80% を保つ）

## 失敗とみなすこと

- UT が DB に繋いでも気づかない。UT と IT の境目が崩れ、集計の意味が失われる。
- ソースセットとアノテーションが食い違うテストがあっても `check` が通る。
- テストの総数が分離の前後で変わる（移動の際の取りこぼし）。新たに追加したテストの分を除く。
- PIT の対象を減らしたことで、閾値を割っているのに気づかない。

## UT と IT の定義（設計者判断）

| 区分 | 定義 | 置き場所 | アノテーション |
|---|---|---|---|
| UT | 外部のプロセス（PostgreSQL）に繋がない | `src/test/java` | `@UnitTest` |
| IT | 外部のプロセスに繋ぐ | `src/integrationTest/java` | `@IntegrationTest` |

- `@WebMvcTest` など Spring の一部だけを起動するテストも、DB に繋がなければ UT とする。報告書の定義が一行で済むためである。
- `ArchitectureTests` は本番コードの動作を検証しないため、`src/test` に置いたまま、UT と区別できるタグ（例：`architecture`）を付ける。報告書で UT の数から外すかは報告書の件で決める。

## 方式

### 選んだ方式（利用者）

Gradle の JVM Test Suite で `integrationTest` スイートを追加する。

### 検討した方式

| 方式 | 利点 | 欠点 |
|---|---|---|
| A. JVM Test Suite（採用） | ソースセット、依存の設定、タスクが一括で作られ、記述が短い。Gradle が推奨する方法 | API の一部が incubating の可能性がある（実装時に確認する） |
| B. ソースセットと `Test` タスクを手で定義 | 安定した API のみで書ける | 設定の継承やクラスパスを自前で書き、記述が 2〜3 倍になる |
| パッケージで分ける | ソースセットが 1 つで済む | テスト対象と別のパッケージになり、package-private を検証できない。ArchUnit の層のルールと噛み合わない |
| クラス名の接尾辞（`*IT`）だけで分ける | 設定が少ない | 依存とクラスパスを分けられず、UT が DB に繋いでも防げない |

ソースセットとタグの併用は利用者の選択である。ソースセットで依存と実行を分け、タグは JUnit の実行結果に区分を残して後日の集計の鍵にする。

## 設計

### テストの振り分け（設計者判断）

| テスト | 区分 | 理由 |
|---|---|---|
| `HelloControllerTests` | UT | `@WebMvcTest`、DB 不要 |
| `ClassDiagramGeneratorTests` | UT | Spring も DB も使わない |
| `ArchitectureTests` | UT（`architecture` タグ） | 上記のとおり |
| `GreetingRepositoryTests` | IT | 実 DB |
| `GreetingControllerTests` | IT | `@SpringBootTest` で実 DB から読む |
| `HealthEndpointTests` | IT | アプリ全体を起動し、DB の健全性も含む |
| `SpringBootTemplateApplicationTests` | IT | アプリ全体を起動 |
| `OpenApiDocumentTests` | IT | アプリ全体を起動 |

`ClassDiagramGenerator`（テスト用の生成器）は `generateClassDiagram` が使うため、`src/test` に置いたままにする。

### UT の追加（設計者判断）

PIT を UT のみで実行すると、IT でしか検証していない `GreetingController` の変異が生き残る。`GreetingRepository` をモックした `@WebMvcTest` の UT を追加し、PIT の閾値を保つ。

### UT が DB に繋がないことの保証（設計者判断）

Dev Container は `SPRING_DATASOURCE_URL` に開発用の `app` を設定しているため、UT が誤って DB に繋ぐと `app` に繋がってしまう。`test` タスクでは接続先を到達できない値にするなどして、UT が DB を使えば失敗するようにする。具体的な方法は実装者に委ねる。

DB の接続先 `app_test` の設定は `integrationTest` タスクにのみ置く。

### ソースセットとアノテーションの一致の検査（設計者判断）

各スイートに、自分のソースセットのテストクラスがすべて対応するアノテーション（UT は `@UnitTest`、IT は `@IntegrationTest`）を持つことを検査するテストを置く。`src/test` からは `src/integrationTest` のクラスが見えないため、検査はスイートごとに行う。食い違えば `check` が失敗する。

`@UnitTest` と `@IntegrationTest` は JUnit の `@Tag` を付けた合成アノテーションとし、UT と IT の両方から使える場所に置く。

### 既存タスクの付け替え

| 対象 | 変更 |
|---|---|
| `generateOpenApi` | `integrationTest` のクラスとクラスパスを使う |
| `generateSchemaDoc`、`verifySchemaDoc` | `test` ではなく `integrationTest` に依存する |
| `test` の `inputs.files(...)`、`mustRunAfter(...)` | 生成物と比べるテストが移った先の `integrationTest` に移す |
| `check` | `integrationTest` に依存する。`integrationTest` は `test` の後に実行する |
| PIT | UT（`test` ソースセット）のみで実行する。DB の接続先を渡す `jvmArgs` は不要になれば消す |

### JaCoCo（設計者判断）

- レポートは UT のみ、IT のみ、合算の 3 つを出す。
- 閾値（行カバレッジ 80%）は合算に掛ける。分離前と同じ基準を保つためである。

### 結果の置き場所

報告書の件で集計できるよう、次が区分ごとに分かれていることを確かめる。

- JUnit の XML：`build/test-results/test/` と `build/test-results/integrationTest/`
- JaCoCo：UT、IT、合算のそれぞれの XML と HTML
- PIT：UT のみの結果

## 文書の更新

- README：パッケージ構成の近くに UT と IT の定義と置き場所、静的解析の表の JaCoCo と PIT の行、レポートの確認の場所
- `doc/directory-structure.md`：`src/integrationTest/` と `doc/specs/`
- `.claude/rules/test-database.md`：対象のパスを IT に合わせる。DB を使うテストは IT に置くことを加える
- `CLAUDE.md` の主なタスクの表：`integrationTest` を加える

## 成功の基準

1. `generateDocs` と `check` が成功する。
2. テストの総数が分離の前と同じである（追加した UT を除く）。
3. `@UnitTest` を付けずに `src/test` にテストを置くと `check` が失敗する。IT も同様。
4. UT から DB に繋ごうとすると失敗する。
5. PIT が UT のみで動き、閾値 80% を満たす。実行時間が分離の前より短い。
6. JaCoCo の 3 つのレポートが出て、合算に閾値が掛かる。

## 実装後の変更

- 既存の `GreetingController` の試験は実 DB から読むため、`GreetingEndpointTests` に改名して IT に移した。`GreetingControllerTests` の名は、追加した UT が使う。
- 合成アノテーション `@UnitTest`（タグ `unit`）と `@IntegrationTest`（タグ `integration`）、区分の検査の規則 `ClassificationRules` は、`java-test-fixtures` の `src/testFixtures`（パッケージ `org.kajip.testing`）に置いた。
- `ArchitectureTests` には ArchUnit の `@ArchTag("architecture")` を付けた。
- 区分の検査は、`src/test` では `TestClassificationTests`、`src/integrationTest` では `IntegrationTestClassificationTests` が行う。`@Nested` の内側にだけ試験を持つクラスも対象とし、外側のクラスに付いたアノテーションも認める。JUnit はタグを入れ子のクラスにも適用するためである。継承した試験メソッドしか持たないクラスは対象外で、既知の制限とする。
- UT が DB に繋がないことは、`test` タスクに解決できない接続先（`.invalid` のホスト）を渡して保証する。UT を `@SpringBootTest` にすると `UnknownHostException` で失敗することを確かめた。
- `TestClassificationTests` を CODEOWNERS の例外に加え、人の承認を要するようにした。`src/test/` にあっても分離の関門を担うためである。
- JVM Test Suite は、実装の時点の Gradle 9.9.2 で incubating だった。Gradle の更新時に書き換えが要る可能性がある。
- テストの件数は、分離の前の 24 件から、UT 20 件と IT 9 件になった。増えた 5 件は、`GreetingController` の UT と区分の検査である。
- PIT の実行時間は 9 秒から 6 秒になった（対象のテストは 15 件から 12 件）。

## 実装者に委ねること

- JVM Test Suite の API の安定度の確認と、incubating の部分がある場合の書き方
- UT が DB に繋げないようにする具体的な方法
- 合成アノテーションの置き場所（共有のソースセット、`java-test-fixtures` など）
- ArchUnit の JUnit エンジンで動く `ArchitectureTests` へのタグの付け方（ArchUnit の `@ArchTag` など）
- ソースセットとアノテーションの一致の検査の書き方（ArchUnit か JUnit のテストか）
- JaCoCo の合算レポートの作り方
