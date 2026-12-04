# 外部 API（zipcloud）を呼ぶ住所検索 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `GET /addresses/{zipcode}` で zipcloud を呼び、住所の一覧を返す。相手の癖と障害を `client` 層で吸収し、`ProblemDetail` で応える。

**Architecture:** `address` 機能に `web` → `service` → `client` を置く。`ZipcloudClient` は `RestClient` で zipcloud を呼び、本文を文字列で受けて `JsonMapper` で読み、`List<Address>` に変換する。失敗は `client` の例外 → `service` の例外 → `web` の advice で 404／502／504 に変換する。

**Tech Stack:** Spring Boot 4.2（Web MVC、`RestClient`、Validation）、Jackson 3（`tools.jackson`）、JUnit Jupiter、Mockito、`MockRestServiceServer`、ArchUnit 1.5.1

**Spec:** `doc/specs/2026-12-04-zipcloud-address-design.md`

## Global Constraints

- Gradle は `npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>` で実行する（以下 `GW <タスク>`）。
- 各タスクのコミット前に `GW spotlessApply generateDocs check` を成功させる。`doc/autogen/` の更新もコミットに含める。直接は編集しない。
- 郵便番号は 7 桁の数字のみ（`\d{7}`）。ハイフンは受け付けない。
- 応答のコード：該当あり 200、不正な郵便番号 400（zipcloud を呼ばない）、該当なし 404、相手の失敗 502、タイムアウト 504。エラーはすべて `ProblemDetail`。
- 502 の `detail` に zipcloud の `message` を載せない。`message` はログ（SLF4J）に残す。
- 設定：`zipcloud.base-url`（既定 `https://zipcloud.ibsnet.co.jp`）、`zipcloud.connect-timeout`（`2s`）、`zipcloud.read-timeout`（`5s`）。
- `web` は `client` に依存しない。zipcloud の応答の record は `client` の外に出さない。
- UT は本物の zipcloud に繋がない。IT が zipcloud を呼ぶのは 2 回のみ。
- JaCoCo と PIT の閾値 80% を下げない。コミットは `claude-code-coding-agent[bot]` の名義で、Conventional Commits に従う。

## Review Focus

1. zipcloud が HTTP 200 で本文の `status` 400 または 500 を返す：502 になり、200 や 404 にならないこと（Task 1 Step 1）。
2. `results` が `null`：例外ではなく空の一覧、最終的に 404 になること（Task 1 Step 1、Task 2 Step 1）。
3. `Content-Type: text/plain` の応答：読めること（Task 1 Step 1）。
4. 7 桁でない郵便番号（`123`、`12345678`、`abcdefg`、`100-0001`）：400 で、zipcloud を呼ばないこと（Task 3 Step 1）。
5. UT の実行中に zipcloud へ繋がらないこと（Task 3 Step 6）。

---

### Task 1: `client` 層と `Address`、層のルール

**Files:**
- Modify: `src/test/java/org/kajip/app/ArchitectureTests.java`
- Create: `src/main/java/org/kajip/app/address/domain/Address.java`
- Create: `src/main/java/org/kajip/app/address/client/ZipcloudClient.java`
- Create: `src/main/java/org/kajip/app/address/client/ZipcloudProperties.java`
- Create: `src/main/java/org/kajip/app/address/client/ZipcloudResponse.java`（`results` の要素の record を入れ子に持つ）
- Create: `src/main/java/org/kajip/app/address/client/ZipcloudException.java`、`ZipcloudTimeoutException.java`
- Create: `src/main/java/org/kajip/app/address/client/ZipcloudClientConfiguration.java`
- Modify: `src/main/resources/application.properties`
- Test: `src/test/java/org/kajip/app/address/client/ZipcloudClientTests.java`

**Interfaces:**
- Produces:
  - `public record Address(String zipcode, String prefecture, String city, String town)`
  - `@ConfigurationProperties("zipcloud") public record ZipcloudProperties(URI baseUrl, Duration connectTimeout, Duration readTimeout)`。既定値は `application.properties` に置く
  - `public class ZipcloudException extends RuntimeException`（相手の失敗）、`public class ZipcloudTimeoutException extends ZipcloudException`（タイムアウト）
  - `public class ZipcloudClient`：コンストラクタ `ZipcloudClient(RestClient restClient, JsonMapper jsonMapper)`、`public List<Address> search(String zipcode)`
  - `ZipcloudClientConfiguration`：`static RestClient.Builder configure(RestClient.Builder builder, ZipcloudProperties properties)`（`baseUrl` と、タイムアウトを設定した request factory を当てる）。`@Bean ZipcloudClient` はこれで作った `RestClient` を使う

- [ ] **Step 1: 失敗するテストを書く**

`ArchitectureTests`：
- `CLIENT = "org.kajip.app..client.."` と `CLIENT_LAYER = "Client"` を加え、`FEATURE_CLASSES_BELONG_TO_A_LAYER` の許可に `CLIENT` を足す
- `layeredArchitecture()` に `.layer(CLIENT_LAYER).definedBy(CLIENT)`、`.whereLayer(CLIENT_LAYER).mayOnlyBeAccessedByLayers(SERVICE_LAYER)` を加え、`Domain` の許可に `CLIENT_LAYER` を足す
- `SERVICES_ARE_TRANSACTIONAL` を「`@Service` で、かつ `PERSISTENCE` のクラスに依存するクラス」に限る

`ZipcloudClientTests`（`@UnitTest`）：`RestClient.builder()` に `ZipcloudClientConfiguration.configure(...)` を当て、その後 `MockRestServiceServer.bindTo(builder).build()` で偽の応答を差し込む（後から bind するので request factory は偽物に置き換わる）。`JsonMapper` は `JsonMapper.builder().build()`。

```java
@Test void searchReturnsAddresses()
// GET {base}/api/search?zipcode=1000001 に text/plain で設計書の成功の本文 → [Address("1000001","東京都","千代田区","千代田")]

@Test void searchReturnsEveryAddressOfAZipcode()
// results が 2 件 → 2 件の Address を同じ順で

@Test void searchReturnsEmptyWhenNothingMatches()
// {"status":200,"message":null,"results":null} → 空の一覧

@ParameterizedTest @ValueSource(ints = {400, 500})
void searchThrowsWhenTheBodyReportsAFailure(int status)
// HTTP 200、本文 {"status":<status>,"message":"x","results":null} → ZipcloudException（ZipcloudTimeoutException ではない）

@Test void searchThrowsWhenTheServerFails()      // HTTP 500 → ZipcloudException
@Test void searchThrowsWhenTheBodyIsUnreadable() // 本文 "not json" → ZipcloudException
@Test void searchThrowsTimeoutWhenTheServerIsSlow()
// withException(new SocketTimeoutException()) → ZipcloudTimeoutException
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*ZipcloudClientTests' --tests '*ArchitectureTests'`
Expected: コンパイルエラー（`ZipcloudClient` などが無い）

- [ ] **Step 3: 実装する**

- 本文は `body(String.class)` で文字列として受け、`JsonMapper.readValue` で `ZipcloudResponse` に読む。`text/plain` に左右されず、処理がコードに現れるため。
- 本文の `status` が 200 以外なら、`status` と `message` を warn でログに残し、`ZipcloudException` を投げる（`message` は例外のメッセージに入れない）。
- HTTP のエラー（`RestClientResponseException`）、読めない本文（`JacksonException`）は `ZipcloudException` に包む。
- `ResourceAccessException` で原因が `SocketTimeoutException` または `java.net.http.HttpTimeoutException` なら `ZipcloudTimeoutException`、それ以外の `ResourceAccessException` は `ZipcloudException`。
- タイムアウトの設定に使う Spring Boot 4.2 の API（`HttpClientSettings` か `ClientHttpRequestFactorySettings` か）は公式資料で確かめて選ぶ。
- `application.properties` に `zipcloud.base-url`、`zipcloud.connect-timeout`、`zipcloud.read-timeout` の既定値を置く。

- [ ] **Step 4: 成功を確かめる**

Run: `GW test`
Expected: PASS（`ArchitectureTests` を含む）

- [ ] **Step 5: コミット**

`feat: add a zipcloud client that turns its answers into addresses`

---

### Task 2: `AddressService` と例外の変換

**Files:**
- Create: `src/main/java/org/kajip/app/address/service/AddressService.java`
- Create: `src/main/java/org/kajip/app/address/service/AddressNotFoundException.java`、`AddressLookupFailedException.java`、`AddressLookupTimeoutException.java`
- Test: `src/test/java/org/kajip/app/address/service/AddressServiceTests.java`

**Interfaces:**
- Consumes: Task 1 の `ZipcloudClient.search`、`ZipcloudException`、`ZipcloudTimeoutException`
- Produces:
  - `@Service public class AddressService`：`public List<Address> findByZipcode(String zipcode)`。`@Transactional` は付けない
  - `AddressNotFoundException(String zipcode)`：メッセージ `"No address for zipcode " + zipcode`
  - `AddressLookupFailedException(Throwable cause)`、`AddressLookupTimeoutException(Throwable cause)`

- [ ] **Step 1: 失敗するテストを書く**

```java
@Test void findByZipcodeReturnsTheAddresses()       // client が 1 件 → その一覧
@Test void findByZipcodeThrowsWhenNothingMatches()  // client が空 → AddressNotFoundException、メッセージ "No address for zipcode 0000000"
@Test void findByZipcodeReportsAFailedLookup()      // client が ZipcloudException → AddressLookupFailedException（cause を保つ）
@Test void findByZipcodeReportsATimedOutLookup()    // client が ZipcloudTimeoutException → AddressLookupTimeoutException
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*AddressServiceTests'`
Expected: コンパイルエラー

- [ ] **Step 3: 実装する**（`ZipcloudTimeoutException` を先に捕まえる）

- [ ] **Step 4: 成功を確かめる**

Run: `GW test`
Expected: PASS

- [ ] **Step 5: コミット**

`feat: look up addresses through a service that hides the zipcloud client`

---

### Task 3: `AddressController`、IT、文書

**Files:**
- Create: `src/main/java/org/kajip/app/address/web/AddressController.java`、`AddressExceptionHandler.java`
- Modify: `build.gradle.kts`（`test` タスクに `ZIPCLOUD_BASE_URL`）
- Test: `src/test/java/org/kajip/app/address/web/AddressControllerTests.java`
- Test: `src/integrationTest/java/org/kajip/app/address/web/AddressEndpointTests.java`
- Modify: `README.md`、`doc/parameters.md`

**Interfaces:**
- Consumes: Task 2 の `AddressService` と例外
- Produces:
  - `GET /addresses/{zipcode}`：`@PathVariable @Pattern(regexp = "\\d{7}") String zipcode`、200 で `List<Address>`
  - `@Order(Ordered.HIGHEST_PRECEDENCE) @RestControllerAdvice(assignableTypes = AddressController.class) class AddressExceptionHandler`：`AddressNotFoundException` → 404（title `"Address not found"`、detail は例外のメッセージ）、`AddressLookupFailedException` → 502（title `"Address lookup failed"`、detail `"The postal code service failed."`）、`AddressLookupTimeoutException` → 504（title `"Address lookup timed out"`、detail `"The postal code service did not answer in time."`）

- [ ] **Step 1: 失敗するテストを書く**

`AddressControllerTests`（`@WebMvcTest(AddressController.class)`、`@MockitoBean AddressService`）：

```java
@Test void addressesReturnsTheList()
// findByZipcode("1000001") → [Address(...)]。200、$[0].prefecture "東京都"、$[0].city "千代田区"、$[0].town "千代田"

@ParameterizedTest @ValueSource(strings = {"123", "12345678", "abcdefg", "100-0001"})
void addressesRejectsMalformedZipcodes(String zipcode)
// 400、problem+json、verifyNoInteractions(service)

@Test void addressesReturnsProblemWhenNothingMatches()  // AddressNotFoundException → 404、problem+json、$.title
@Test void addressesReturnsBadGatewayWhenLookupFails()  // AddressLookupFailedException → 502、problem+json、$.detail
@Test void addressesReturnsGatewayTimeoutWhenLookupTimesOut() // AddressLookupTimeoutException → 504、problem+json
```

`AddressEndpointTests`（`@IntegrationTest`、`@SpringBootTest`、`@AutoConfigureMockMvc`、本物の zipcloud）：

```java
@Test void addressesAreLookedUpFromZipcloud()
// GET /addresses/1000001 → 200、$[*].city に "千代田区" を含む、$[*].town に "千代田" を含む

@Test void unknownZipcodeIsNotFound()
// GET /addresses/0000000 → 404、problem+json
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*AddressControllerTests'`
Expected: コンパイルエラー

- [ ] **Step 3: 実装する**（Interfaces のとおり）

- [ ] **Step 4: 成功を確かめる**

Run: `GW test integrationTest`
Expected: PASS

- [ ] **Step 5: UT が zipcloud に繋がらないようにする**

`build.gradle.kts` の `tasks.test` に、DB と同じく `environment("ZIPCLOUD_BASE_URL", "https://unit-tests-use-no-network.invalid")` を加え、理由を一行コメントで残す。

- [ ] **Step 6: UT が zipcloud に繋がらないことを確かめる**

`AddressControllerTests` を一時的に `@SpringBootTest` ＋ `@AutoConfigureMockMvc` にし、`@MockitoBean` を外して `GW test --tests '*AddressControllerTests'` を実行する。
Expected: 200 を期待するテストが失敗し、原因に `unit-tests-use-no-network.invalid` が出る（DB の接続先も解決できないため、起動時の失敗でもよい。どちらにせよ zipcloud には届かない）。元に戻す。

- [ ] **Step 7: 層の検査が効くことを確かめる**

`AddressController` に一時的に `ZipcloudClient` のフィールドを加え、`GW test --tests '*ArchitectureTests'` → FAIL。元に戻す。

- [ ] **Step 8: 文書を更新する**

- README「パッケージ構成」：ツリーに `client/  外部 API の呼び出し`、依存の向きの表に `client` の行と `service` の列を加える。
- README「テストの構成」：IT の定義を「外部のプロセス（PostgreSQL や外部 API）に繋ぐ」に改め、IT が zipcloud を呼ぶこと、相手の都合で失敗し得ることを書く。
- `doc/parameters.md`：「アプリケーション」に `ZIPCLOUD_BASE_URL`、`ZIPCLOUD_CONNECT_TIMEOUT`、`ZIPCLOUD_READ_TIMEOUT`（任意、既定値あり）。「テスト」に UT 用の `SPRING_DATASOURCE_URL` と `ZIPCLOUD_BASE_URL`。PIT の接続先の行を削る。

- [ ] **Step 9: コミット**

`feat: serve address lookups from zipcloud with problem details`
