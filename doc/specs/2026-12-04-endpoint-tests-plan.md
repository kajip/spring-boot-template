# 手元でもデプロイ先でも流せるエンドポイント試験 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** health、greeting、address の 3 本の IT を HTTP だけで呼ぶ形に書き換え、接続先の URL を指定すればデプロイ先、指定しなければ同じ JVM の中で起動したアプリに対して流せるようにする。

**Architecture:** `@EndpointTest`（`@IntegrationTest`＋タグ `endpoint`＋JUnit の拡張）を設ける。拡張は system property `endpoint-test.base-url` があればその URL、無ければ `SpringApplication` で JVM に 1 回だけ起動したアプリに向けた `RestTestClient` を試験に渡す。新タスク `endpointTest` は環境変数 `ENDPOINT_TEST_BASE_URL` をその system property に写し、タグ `endpoint` だけを流す。`integrationTest` には写さない。

**Tech Stack:** Spring Boot 4.2、Spring Framework 7（`RestTestClient`）、JUnit Jupiter、Gradle 9.9 JVM Test Suite

**Spec:** `doc/specs/2026-12-04-endpoint-tests-design.md`

## Global Constraints

- Gradle は `npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>` で実行する（以下 `GW <タスク>`）。
- 各タスクのコミット前に `GW spotlessApply generateDocs check` を成功させる。
- 環境変数は `ENDPOINT_TEST_BASE_URL`、Gradle のタスクは `endpointTest`、タグは `endpoint`。
- `endpointTest` は `check` に含めない。`integrationTest` に `ENDPOINT_TEST_BASE_URL` を渡さない。
- エンドポイント試験は `@SpringBootTest`、`@AutoConfigureMockMvc`、`@Transactional`、MockMvc を使わない。
- 書き込む試験は作ったデータを `try`／`finally` で API により消す。作るデータの `message` は `endpoint-test:` で始める。
- 検証は件数や並び順に頼らない。初期データは「含む」で確かめる。
- JaCoCo と PIT の閾値 80% を下げない。コミットは `claude-code-coding-agent[bot]` の名義で、Conventional Commits に従う。

## Review Focus

1. デプロイ先がプロキシの後ろにあると、`Location` のスキームやホストが外から見たものと違い得る。試験は `Location` のパスだけを使い、接続先の URL に繋げて呼ぶこと（Task 2 Step 1）。
2. 手元に `ENDPOINT_TEST_BASE_URL` が残っていても、`integrationTest`（`check`）はデプロイ先を呼ばないこと（Task 3 Step 4）。
3. `endpointTest` を続けて流したとき、Gradle が「最新」とみなして飛ばさないこと（Task 1 Step 3）。デプロイ先の状態は Gradle の入力に現れないため。
4. 同じ JVM の中で起動したアプリが、全試験の後に止まり、ポートを残さないこと（Task 1 Step 3）。
5. 接続先の URL の末尾に `/` が付いていても試験が通ること（Task 3 Step 3 で `http://localhost:8080/` を使う）。

---

### Task 1: `@EndpointTest`、拡張、`endpointTest` タスク、health の書き換え

**Files:**
- Create: `src/integrationTest/java/org/kajip/testing/EndpointTest.java`
- Create: `src/integrationTest/java/org/kajip/testing/EndpointTestExtension.java`
- Modify: `src/testFixtures/java/org/kajip/testing/ClassificationRules.java`
- Modify: `build.gradle.kts`
- Modify: `src/integrationTest/java/org/kajip/app/HealthEndpointTests.java`

**Interfaces:**
- Produces:
  - `@Target(TYPE) @Retention(RUNTIME) @Documented @IntegrationTest @Tag("endpoint") @ExtendWith(EndpointTestExtension.class) public @interface EndpointTest`
  - `public final class EndpointTestExtension implements ParameterResolver`：型 `RestTestClient` の引数（コンストラクタとテストメソッド）を解決する
  - system property の名前 `endpoint-test.base-url`

- [ ] **Step 1: health を新しい形に書き換える（失敗する試験）**

`HealthEndpointTests` から `@SpringBootTest`、`@AutoConfigureMockMvc`、`@IntegrationTest`、MockMvc を外し、`@EndpointTest` を付ける。コンストラクタで `RestTestClient client` を受け取る。

```java
@Test void healthIsUpWhenTheDatabaseIsReachable()
// client.get().uri("/actuator/health").exchange() → 200、$.status "UP"

@Test void otherEndpointsAreNotExposed()
// client.get().uri("/actuator/env").exchange() → 404
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW integrationTest --tests '*HealthEndpointTests'`
Expected: コンパイルエラー（`EndpointTest` が無い）

- [ ] **Step 3: 実装する**

- `EndpointTestExtension`：
  - system property `endpoint-test.base-url` が空でなければ、その URL に向けた `RestTestClient.bindToServer().baseUrl(url).build()` を返す。
  - 無ければ、ルートの `ExtensionContext.Store` に、`SpringApplication` で起動したアプリ（`SpringBootTemplateApplication`、`--server.port=0`）を 1 回だけ保存する。保存する値は `AutoCloseable` とし、全試験の後に JUnit が閉じる。起動したポート（`local.server.port`）の `http://localhost:<port>` に向けたクライアントを返す。
- `ClassificationRules.annotatedOrEnclosedByAnyOf`：`isAnnotatedWith` を `isMetaAnnotatedWith` に変える。`@EndpointTest` は `@IntegrationTest` をメタアノテーションとして持つため。Javadoc とメソッド名の説明（`describe` の文言）も「annotated or meta-annotated」に直す。
- `build.gradle.kts`：`integrationTest` の出力を使う `Test` タスク `endpointTest` を登録する。
  - `testClassesDirs` と `classpath` は `integrationTest` のソースセットから取る。
  - `useJUnitPlatform { includeTags("endpoint") }` とする。
  - `providers.environmentVariable("ENDPOINT_TEST_BASE_URL")` があれば `systemProperty("endpoint-test.base-url", ...)` に写す。
  - `outputs.upToDateWhen { false }` とする。デプロイ先の状態は入力に現れないため、理由をコメントで残す。
  - `group = "verification"`、`description` を付け、`shouldRunAfter(integrationTest)` とする。

- [ ] **Step 4: 成功を確かめる**

Run: `GW integrationTest endpointTest`
Expected:
- 成功する。
- `build/test-results/endpointTest/` に `HealthEndpointTests` だけがある。
- `build/test-results/integrationTest/` には今までの IT がすべてある。

`GW endpointTest` をもう一度実行し、`endpointTest` が `UP-TO-DATE` にならず実行されることも確かめる。

- [ ] **Step 5: コミット**

`test: run endpoint tests over HTTP against a local or deployed app`

---

### Task 2: greeting と address の書き換え、片付けのルール

**Files:**
- Modify: `src/integrationTest/java/org/kajip/app/greeting/web/GreetingEndpointTests.java`
- Modify: `src/integrationTest/java/org/kajip/app/address/web/AddressEndpointTests.java`
- Modify: `.claude/rules/test-database.md`

**Interfaces:**
- Consumes: Task 1 の `@EndpointTest` と、`RestTestClient` の引数の解決

- [ ] **Step 1: 書き換える**

`GreetingEndpointTests`（`@EndpointTest`、`@Transactional` を外す）：

```java
@Test void greetingsAreReadFromDatabase()
// GET /greetings → 200、$[*].message に "Hello, World!" を含む

@Test void greetingCanBeCreatedReadUpdatedAndDeleted()
// POST {"message":"endpoint-test: created"} → 201。Location は getPath() だけを使う
// try { GET → $.message "endpoint-test: created"；PUT {"message":"endpoint-test: updated"} → 200；
//       GET → "endpoint-test: updated"；DELETE → 204；GET → 404 と $.status 404 }
// finally { 削除済みでなければ DELETE する（結果は問わない） }

@Test void updatingAMissingGreetingIsNotFound()
// PUT /greetings/<Long.MAX_VALUE> {"message":"endpoint-test: missing"} → 404、application/problem+json
```

`AddressEndpointTests`（`@EndpointTest`）：今と同じ 2 本（`1000001` で 200 と「東京都」「千代田区」「千代田」を含む、`0000000` で 404 と problem+json）を `RestTestClient` で書く。

- [ ] **Step 2: 失敗しないことと、片付いたことを確かめる**

Run: `GW integrationTest endpointTest`
Expected: 成功する。`build/test-results/endpointTest/` に 3 クラスがある。

Run: `docker exec spring-boot-template_devcontainer-db-1 psql -U app -d app_test -tAc "select count(*) from greeting where message like 'endpoint-test:%'"`
Expected: `0`

- [ ] **Step 3: ルールを改める**

`.claude/rules/test-database.md` の「コミットが要るテスト…」の項の後に、エンドポイント試験（`@EndpointTest`）の片付けを加える：作ったデータを `try`／`finally` で API により消す、`message` などに `endpoint-test:` の目印を付ける、消し損ねは許容し `app_test` は作り直せば消える。

- [ ] **Step 4: コミット**

`test: clean up after the greeting endpoint tests through the API`

---

### Task 3: 外から呼ぶ形の確認と文書

**Files:**
- Modify: `README.md`
- Modify: `doc/parameters.md`

- [ ] **Step 1: README を更新する**

「テストの構成」に：
- エンドポイント試験（`@EndpointTest`、3 本）は HTTP だけでアプリを呼び、手元でもデプロイ先でも流せる。それ以外の IT は手元と CI 専用。
- `endpointTest` タスク。`ENDPOINT_TEST_BASE_URL` が無ければ同じ JVM の中で起動したアプリ、あれば その URL に対して流す。`check` には含まない。
- デプロイ先で流す手順：`ENDPOINT_TEST_BASE_URL=https://<デプロイ先> ./gradlew endpointTest`。デプロイ先は試験専用の環境に限る。消し損ねたデータは `endpoint-test:` で見分けられる。
- アノテーションの置き場所の説明に、`@EndpointTest` は `src/integrationTest/java/org/kajip/testing` にあることを加える。

- [ ] **Step 2: `doc/parameters.md` を更新する**

「テスト」の表に `ENDPOINT_TEST_BASE_URL`（設定場所：`endpointTest` を流すシェル、値の例：`https://staging.example.com`、説明：エンドポイント試験の接続先。無ければ同じ JVM の中でアプリを起動する）。

- [ ] **Step 3: 外から呼ぶ形を確かめる**

Dev Container の中で `SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/app_test ./gradlew bootRun` を裏で起動する。8080 番が応答したら、次を実行する。

`ENDPOINT_TEST_BASE_URL=http://localhost:8080/ ./gradlew endpointTest`

Expected:
- 成功する。
- 起動したアプリのログに、試験からの要求（`/greetings` など）が現れる。
- 試験の JVM の中ではアプリが起動しない（`endpointTest` のログに Spring Boot の起動のバナーが無い）。

確かめた後、`bootRun` を止める。Step 2 の psql で `0` であることも確かめる。

- [ ] **Step 4: `integrationTest` がデプロイ先を呼ばないことを確かめる**

Run: `ENDPOINT_TEST_BASE_URL=http://unreachable.invalid ./gradlew integrationTest --rerun`（Dev Container の中）
Expected: 成功する（`endpoint-test.base-url` が渡らず、同じ JVM の中のアプリを呼ぶため）。

- [ ] **Step 5: コミット**

`docs: explain how to run the endpoint tests against a deployment`
