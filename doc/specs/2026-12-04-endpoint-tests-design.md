# 設計：手元でもデプロイ先でも流せるエンドポイント試験

**状態：実装済み（`test/endpoint-tests`）。実装で変えた点は「実装後の変更」に記す。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が提案し、利用者が会話で了承した事項、「（設計者判断・未確認）」は本書で初めて示す事項である。

## 目的

同じ IT を、手元の Dev Container でも、デプロイ先（AWS など）にデプロイしたアプリに対しても流せるようにする。（利用者）デプロイしたアプリを、開発者が手元で流すのと同じ試験で確かめるためである。

## 前提

- デプロイ先は試験専用の環境（ステージングなど）とする。試験のデータを試験自身が API で消し、消し損ねが少し残ることは許容する。（利用者）本番で流すことは本書の範囲外とし、必要になったら読み取りだけの試験に絞る形で別に足す。
- いまの IT は 7 本ある。外から HTTP で呼べるのは `HealthEndpointTests`、`GreetingEndpointTests`、`AddressEndpointTests` の 3 本で、以下これを「エンドポイント試験」と呼ぶ。（設計者判断）
- 残る 4 本は同じ JVM の中でしか動かないため、手元と CI 専用として今のまま残す。`GreetingRepositoryTests`、`OpenApiDocumentTests`、`SpringBootTemplateApplicationTests`、`IntegrationTestClassificationTests` である。（設計者判断）

## 目標

- エンドポイント試験は HTTP だけでアプリを呼ぶ。
- 接続先の URL が指定されればそのアプリを呼ぶ。指定が無ければ、試験と同じ JVM の中でアプリを起動して呼ぶ。（利用者、案 1）
- 手元では、エンドポイント試験も今と同じく JaCoCo のカバレッジに数える。
- `check` の内容と閾値は変えない。

## 目標としないこと（設計者判断）

- デプロイの仕組み（パイプライン、AWS の構成）
- デプロイ先の認証（いまのアプリに認証は無い）
- 本番での実行
- AWS の中（Lambda、ECS のタスクなど）から試験を流すこと。試験は Gradle を動かせる場所（手元、CI）から、デプロイ先の URL へ向けて流す。

## 失敗とみなすこと

- 同じ内容の試験を、手元用とデプロイ先用に二重に書く。
- デプロイ先で流すと、手元専用の試験まで流れて失敗する。
- 試験が成功したのに、作ったデータを消さずに残す。
- 試験の検証が、デプロイ先に既にあるデータ（件数、並び順）に左右される。
- 手元の IT のカバレッジが JaCoCo から外れ、80% の閾値を満たさなくなる。

## 方式

### 選んだ方式（利用者）

同じ試験で、接続先だけを切り替える（案 1）。

### 検討した方式

| 案 | 作り | 利点 | 欠点 |
|---|---|---|---|
| 1. 接続先だけを切り替える（採用） | HTTP だけで呼ぶ。URL が無ければ同じ JVM の中でアプリを起動する | 試験は 1 本ずつで済む。カバレッジを保てる | MockMvc から HTTP への書き換えが要る。Spring の試験の機能（モックの差し替えなど）は使えない |
| 2. 手元用とデプロイ先用を別に書く | 今の試験を残し、HTTP の試験を別に足す | 今の試験に手を入れない | 二重に書き、ずれていく |
| 3. 手元でもアプリを別のプロセスで起動する | Gradle が jar かイメージを起動し、試験は常に外から呼ぶ | 本番に最も近い | カバレッジを数えるにはアプリに JaCoCo を仕込む必要があり、仕組みが重い。イメージの確認は `scripts/smoke-test.sh` が既に受け持つ |

## 設計

### 試験の書き方（設計者判断・未確認）

- エンドポイント試験には新しいアノテーション `@EndpointTest` を付ける。これは `@IntegrationTest` を含み、JUnit のタグ `endpoint` と、接続先を用意する JUnit の拡張を付ける。
- 試験は、拡張から渡される `RestTestClient`（Spring Framework 7 の `spring-test`、`bindToServer()`）で呼ぶ。Spring の試験のアノテーション（`@SpringBootTest`、`@AutoConfigureMockMvc`、`@Transactional`）は付けない。
- 拡張の動き：
  - 接続先の URL が指定されていれば、その URL に向けた `RestTestClient` を渡す。
  - 指定が無ければ、`SpringApplication` で同じ JVM の中にアプリを空きポートで起動し、そこに向けた `RestTestClient` を渡す。起動は JVM で 1 回だけとし、全試験の後に止める。接続する DB は、今の IT と同じ `app_test` である。

### 接続先の指定（設計者判断・未確認）

| 方法 | 値 |
|---|---|
| 環境変数 | `ENDPOINT_TEST_BASE_URL`（例：`https://staging.example.com`） |

### Gradle のタスク（設計者判断・未確認）

| タスク | 流す試験 | 接続先 |
|---|---|---|
| `integrationTest`（今のまま） | すべての IT | 同じ JVM の中で起動したアプリ。`check` に含まれる |
| `endpointTest`（新設） | タグ `endpoint` のみ | `ENDPOINT_TEST_BASE_URL`。無ければ同じ JVM の中で起動する |

- デプロイ先へは `ENDPOINT_TEST_BASE_URL=https://... ./gradlew endpointTest` で流す。
- `endpointTest` は `check` に含めない。
- `integrationTest` は `ENDPOINT_TEST_BASE_URL` を受け取らない。手元の環境変数が誤って残っていても、`check` がデプロイ先を呼ばないためである。

### 片付け（設計者判断・未確認）

- 書き込む試験は、作ったデータを `try`／`finally` の中で API（`DELETE`）で消す。試験の途中で失敗しても消すためである。
- 試験で作るデータには目印を付ける（例：`message` を `endpoint-test:` で始める）。消し損ねたデータを見分けられるようにするためである。
- 消し損ねは許容する。手元の `app_test` に残ったものは、DB を作り直せば消える（README の手順）。
- `.claude/rules/test-database.md` を改める。「コミットの要る HTTP の試験は、片付けの方法を人と決めてから足す」の例外として、エンドポイント試験の上の方式を書き加える。

### 検証の書き方

- 今の方針（件数や並び順に頼らず、試験自身が作ったデータを ID で引く、初期データは「含む」で確かめる）を保つ。
- 住所検索の IT は今と同じく本物の zipcloud を 2 回だけ呼ぶ。デプロイ先で流すときは、デプロイ先のアプリが zipcloud を呼ぶ。

### 文書

- README「テストの構成」：エンドポイント試験、`endpointTest` タスク、デプロイ先で流す手順
- `doc/parameters.md`：`ENDPOINT_TEST_BASE_URL`
- `.claude/rules/test-database.md`：上の片付け

## 成功の基準

1. `generateDocs` と `check` が成功する。JaCoCo と PIT の閾値 80% を満たす。
2. エンドポイント試験の 3 本が、MockMvc と Spring の試験のアノテーションを使わずに書かれている。
3. `ENDPOINT_TEST_BASE_URL` 無しの `endpointTest` が、エンドポイント試験だけを同じ JVM の中で流して成功する。
4. Dev Container の中でアプリを `bootRun` で起動し、`ENDPOINT_TEST_BASE_URL=http://localhost:8080` で `endpointTest` を流すと成功する。デプロイ先の代わりとして、外から呼ぶ形を確かめるためである。
5. 成功した試験の後、試験で作ったデータが DB に残らない。

## 実装後の変更

- 接続先の URL は、`endpointTest` タスクが環境変数から system property `endpoint-test.base-url` に写して試験に渡す。`integrationTest` は写さないため、環境変数が残っていても接続先を受け取らない。
- 試験の HTTP クライアントに、接続 10 秒、応答待ち 30 秒のタイムアウトを付けた。既定のクライアントにはタイムアウトが無く、接続を受けたまま応答しないデプロイ先では試験が止まり続けるため。
- 置き場所の検査（`ClassificationRules`）は、`@IntegrationTest` をメタアノテーションとして持つ `@EndpointTest` も認める。
- PMD の `UnitTestShouldIncludeAssert` に、`RestTestClient` の `expectStatus` をアサートとして登録した（`andExpect` と同じ扱い）。
- `RestTestClient` の `jsonPath` は Hamcrest の Matcher を受けないため、一覧の検証は AssertJ で書く。

## 実装者に委ねること

- 拡張の作りの細部（JUnit の `ExtensionContext` の保存領域の使い方、起動したアプリの止め方）
- アノテーションと拡張を置くソースセット（`testFixtures` か `integrationTest` か）
- 目印の文字列
- `ClassificationRules` などの置き場所の検査に、`@EndpointTest` を認めさせる方法
