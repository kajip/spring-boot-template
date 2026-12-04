# greeting の CRUD とサービス層 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `greeting` に CRUD の API を揃え、`service` 層を挟んで層の依存の向きを ArchUnit で縛る。

**Architecture:** `web`（Controller、入力の record、例外を `ProblemDetail` に変える advice）→ `service`（`GreetingService`、`GreetingNotFoundException`）→ `persistence`（既存の `GreetingRepository`）。層の検査は ArchUnit の `layeredArchitecture()` で行う。

**Tech Stack:** Spring Boot 4.2（Web MVC、Data JDBC、Validation）、JUnit Jupiter、Mockito、ArchUnit 1.5.1

**Spec:** `doc/specs/2026-12-04-greeting-crud-design.md`

## Global Constraints

- Gradle は `npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>` で実行する（以下 `GW <タスク>`）。
- 各タスクのコミット前に `GW spotlessApply generateDocs check` を成功させる。API を変えたタスクでは `doc/autogen/openapi.json` の更新もコミットに含める。`doc/autogen/` は直接編集しない。
- `message` は空白のみ不可、1〜200 文字。
- エラー応答（400、404）はすべて `ProblemDetail`（`application/problem+json`）。
- 404 は GET、PUT、DELETE のいずれも同じ形で返す。
- UT は `src/test`（`@UnitTest`）、IT は `src/integrationTest`（`@IntegrationTest`）。IT は `@Transactional` でロールバックする。
- JaCoCo と PIT の閾値 80% を下げない。
- コミットは `claude-code-coding-agent[bot]` の名義で、Conventional Commits に従う。

## Review Focus

1. 存在しない ID への PUT：Spring Data JDBC の `save` は存在しない ID で例外を投げるため、500 ではなく 404 になること（Task 4 Step 1）。
2. 不正な JSON（本文が JSON でない、`message` が欠ける）：500 ではなく 400 の `ProblemDetail` になること（Task 3 Step 1）。
3. 201 文字の `message`：400 になり、200 文字ちょうどは通ること（Task 3 Step 1）。
4. 数値でない ID（`/greetings/abc`）：500 ではなく 400 の `ProblemDetail` になること（Task 2 Step 1）。
5. IT の後に `app_test` へデータが残らないこと（Task 4 Step 5）。

---

### Task 1: サービス層を挟み、層の依存の向きを検査する

**Files:**
- Modify: `src/test/java/org/kajip/app/ArchitectureTests.java`
- Create: `src/main/java/org/kajip/app/greeting/service/GreetingService.java`
- Modify: `src/main/java/org/kajip/app/greeting/web/GreetingController.java`
- Create: `src/test/java/org/kajip/app/greeting/service/GreetingServiceTests.java`
- Modify: `src/test/java/org/kajip/app/greeting/web/GreetingControllerTests.java`
- Modify: `README.md`（「パッケージ構成」）

**Interfaces:**
- Produces: `@Service public class GreetingService`、`List<Greeting> findAll()`。コンストラクタで `GreetingRepository` を受け取る。

- [ ] **Step 1: 層のルールを書き換える（失敗するテスト）**

`ArchitectureTests` に `SERVICE = "org.kajip.app..service.."` を加え、次の変更を行う。

- `FEATURE_CLASSES_BELONG_TO_A_LAYER` の許可に `SERVICE` を加える
- `DOMAIN_DOES_NOT_DEPEND_ON_OTHER_LAYERS` と `PERSISTENCE_DOES_NOT_DEPEND_ON_WEB` を、次の 1 つに置き換える

```java
@ArchTest
static final ArchRule LAYERS_DEPEND_ONLY_DOWNWARD =
    layeredArchitecture()
        .consideringOnlyDependenciesInLayers()
        .layer("Web").definedBy(WEB)
        .layer("Service").definedBy(SERVICE)
        .layer("Persistence").definedBy(PERSISTENCE)
        .layer("Domain").definedBy(DOMAIN)
        .whereLayer("Web").mayNotBeAccessedByAnyLayer()
        .whereLayer("Service").mayOnlyBeAccessedByLayers("Web")
        .whereLayer("Persistence").mayOnlyBeAccessedByLayers("Service")
        .whereLayer("Domain").mayOnlyBeAccessedByLayers("Web", "Service", "Persistence");
```

- 次のルールを加える

```java
@ArchTest
static final ArchRule SERVICES_RESIDE_IN_SERVICE =
    classes().that().areAnnotatedWith(Service.class).should().resideInAPackage(SERVICE);
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*ArchitectureTests'`
Expected: FAIL。`LAYERS_DEPEND_ONLY_DOWNWARD` の違反に「`GreetingController` が `GreetingRepository` を参照」が出る。

- [ ] **Step 3: `GreetingService.findAll` の UT を書く**

```java
@UnitTest
class GreetingServiceTests {
  private final GreetingRepository repository = mock(GreetingRepository.class);
  private final GreetingService service = new GreetingService(repository);

  @Test
  void findAllReturnsWhatTheRepositoryFinds() {
    given(repository.findAll()).willReturn(List.of(new Greeting(1L, "Hi")));
    assertThat(service.findAll()).containsExactly(new Greeting(1L, "Hi"));
  }
}
```

Run: `GW test --tests '*GreetingServiceTests'` → コンパイルエラー（`GreetingService` が無い）

- [ ] **Step 4: `GreetingService` を作り、`GreetingController` をサービス経由にする**

`GreetingControllerTests` の `@MockitoBean` を `GreetingRepository` から `GreetingService` に替える。

- [ ] **Step 5: 成功を確かめる**

Run: `GW test`
Expected: PASS（`ArchitectureTests`、`GreetingServiceTests`、`GreetingControllerTests` を含む）

- [ ] **Step 6: README の「パッケージ構成」を更新する**

ツリーに `service/  業務ロジック（@Service）` を加える。依存の向きの箇条書きを、設計書の「層の依存の向き」の表の内容にする。「`web` から `persistence` への直接の依存は許す」の文を消す。

- [ ] **Step 7: コミット**

`refactor: route greeting through a service layer and check layer dependencies`

---

### Task 2: 1 件の取得と 404

**Files:**
- Create: `src/main/java/org/kajip/app/greeting/service/GreetingNotFoundException.java`
- Create: `src/main/java/org/kajip/app/greeting/web/GreetingExceptionHandler.java`
- Modify: `GreetingService`、`GreetingController`、`src/main/resources/application.properties`
- Test: `GreetingServiceTests`、`GreetingControllerTests`

**Interfaces:**
- Consumes: Task 1 の `GreetingService`
- Produces:
  - `public class GreetingNotFoundException extends RuntimeException`、コンストラクタ `GreetingNotFoundException(long id)`、`getMessage()` は `"Greeting " + id + " not found"`
  - `GreetingService.findById(long id): Greeting`（無ければ `GreetingNotFoundException`）
  - `@RestControllerAdvice class GreetingExceptionHandler`：`GreetingNotFoundException` → `ProblemDetail`（status 404、title `"Greeting not found"`、detail は例外のメッセージ）
  - `application.properties`：`spring.mvc.problemdetails.enabled=true`

- [ ] **Step 1: 失敗するテストを書く**

`GreetingServiceTests`：

```java
@Test
void findByIdReturnsTheGreeting() {
  given(repository.findById(1L)).willReturn(Optional.of(new Greeting(1L, "Hi")));
  assertThat(service.findById(1L)).isEqualTo(new Greeting(1L, "Hi"));
}

@Test
void findByIdThrowsWhenMissing() {
  given(repository.findById(9L)).willReturn(Optional.empty());
  assertThatThrownBy(() -> service.findById(9L))
      .isInstanceOf(GreetingNotFoundException.class)
      .hasMessage("Greeting 9 not found");
}
```

`GreetingControllerTests`：

```java
@Test
void greetingReturnsOne() // GET /greetings/1 → 200、$.id 1、$.message "Hi"

@Test
void greetingReturnsProblemWhenMissing()
// service.findById(9) が GreetingNotFoundException を投げる → 404、
// Content-Type application/problem+json、$.status 404、$.title "Greeting not found"、$.detail "Greeting 9 not found"

@Test
void greetingRejectsNonNumericId() // GET /greetings/abc → 400、Content-Type application/problem+json
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*GreetingServiceTests' --tests '*GreetingControllerTests'`
Expected: コンパイルエラー（`findById`、`GreetingNotFoundException` が無い）

- [ ] **Step 3: 実装する**（Interfaces のとおり）

- [ ] **Step 4: 成功を確かめる**

Run: `GW test`
Expected: PASS

- [ ] **Step 5: コミット**

`feat: get a greeting by id and answer 404 as a problem detail`

---

### Task 3: 作成と入力の検証

**Files:**
- Modify: `build.gradle.kts`（`implementation("org.springframework.boot:spring-boot-starter-validation")`）
- Create: `src/main/java/org/kajip/app/greeting/web/GreetingRequest.java`
- Modify: `GreetingService`、`GreetingController`
- Test: `GreetingServiceTests`、`GreetingControllerTests`

**Interfaces:**
- Produces:
  - `record GreetingRequest(@NotBlank @Size(max = 200) String message)`（`web` パッケージ）
  - `GreetingService.create(String message): Greeting`（`repository.save(new Greeting(null, message))` の結果を返す）
  - `POST /greetings`：`@Valid @RequestBody GreetingRequest` を受け、201、`Location: /greetings/{id}`、本文は作成した 1 件

- [ ] **Step 1: 失敗するテストを書く**

`GreetingServiceTests`：

```java
@Test
void createSavesANewGreeting() {
  given(repository.save(new Greeting(null, "Hi"))).willReturn(new Greeting(5L, "Hi"));
  assertThat(service.create("Hi")).isEqualTo(new Greeting(5L, "Hi"));
}
```

`GreetingControllerTests`：

```java
@Test
void createReturnsCreatedWithLocation()
// service.create("Hi") → Greeting(5, "Hi")。POST {"message":"Hi"} → 201、Location "/greetings/5"、$.id 5

@ParameterizedTest
@ValueSource(strings = {"{\"message\":\"\"}", "{\"message\":\"   \"}", "{}", "not json"})
void createRejectsInvalidInput(String body)
// → 400、Content-Type application/problem+json。service.create は呼ばれない（verifyNoInteractions）

@Test
void createRejectsMessagesLongerThan200Characters()
// "a".repeat(201) → 400

@Test
void createAcceptsAMessageOf200Characters()
// "a".repeat(200) → 201
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*GreetingServiceTests' --tests '*GreetingControllerTests'`
Expected: コンパイルエラー（`create` が無い）

- [ ] **Step 3: 実装する**（Interfaces のとおり。依存の追加を含む）

- [ ] **Step 4: 成功を確かめる**

Run: `GW test`
Expected: PASS

- [ ] **Step 5: コミット**

`feat: create greetings with validated input`

---

### Task 4: 更新、削除、IT

**Files:**
- Modify: `GreetingService`、`GreetingController`
- Test: `GreetingServiceTests`、`GreetingControllerTests`、`src/integrationTest/java/org/kajip/app/greeting/web/GreetingEndpointTests.java`

**Interfaces:**
- Produces:
  - `GreetingService.update(long id, String message): Greeting`：`existsById` が偽なら `GreetingNotFoundException`、真なら `save(new Greeting(id, message))` の結果を返す
  - `GreetingService.delete(long id): void`：`existsById` が偽なら `GreetingNotFoundException`、真なら `deleteById(id)`
  - `PUT /greetings/{id}`：`@Valid @RequestBody GreetingRequest`、200、本文は更新後の 1 件
  - `DELETE /greetings/{id}`：204

- [ ] **Step 1: 失敗するテストを書く**

`GreetingServiceTests`：

```java
@Test void updateSavesWhenPresent()   // existsById(1) 真 → save(Greeting(1,"New")) の結果を返す
@Test void updateThrowsWhenMissing()  // existsById(9) 偽 → GreetingNotFoundException、save は呼ばれない
@Test void deleteRemovesWhenPresent() // existsById(1) 真 → deleteById(1) が呼ばれる
@Test void deleteThrowsWhenMissing()  // existsById(9) 偽 → GreetingNotFoundException、deleteById は呼ばれない
```

`GreetingControllerTests`：

```java
@Test void updateReturnsTheUpdatedGreeting() // PUT /greetings/1 {"message":"New"} → 200、$.message "New"
@Test void updateReturnsProblemWhenMissing() // update が例外 → 404 problem+json
@Test void updateRejectsInvalidInput()       // {"message":""} → 400、service は呼ばれない
@Test void deleteReturnsNoContent()          // DELETE /greetings/1 → 204、service.delete(1) が呼ばれる
@Test void deleteReturnsProblemWhenMissing() // delete が例外 → 404 problem+json
```

`GreetingEndpointTests`（クラスに `@Transactional`）：

```java
@Test
void greetingCanBeCreatedReadUpdatedAndDeleted()
// POST {"message":"Created"} → 201。Location から ID を得る
// GET Location → 200、$.message "Created"
// PUT Location {"message":"Updated"} → 200
// GET Location → 200、$.message "Updated"
// DELETE Location → 204
// GET Location → 404、$.status 404

@Test
void updatingAMissingGreetingIsNotFound() // PUT /greetings/2147483647 {"message":"x"} → 404（500 ではない）
```

- [ ] **Step 2: 失敗を確かめる**

Run: `GW test --tests '*GreetingServiceTests' --tests '*GreetingControllerTests'`
Expected: コンパイルエラー（`update`、`delete` が無い）

- [ ] **Step 3: 実装する**（Interfaces のとおり）

- [ ] **Step 4: 成功を確かめる**

Run: `GW test integrationTest`
Expected: PASS

- [ ] **Step 5: データが残らないことを確かめる**

Run: `npx -y @devcontainers/cli exec --workspace-folder . sh -c "PGPASSWORD=app psql -h db -U app -d app_test -tAc 'select count(*) from greeting'"`
Expected: `1`（マイグレーションの初期データのみ）。`psql` がコンテナに無ければ、`GreetingEndpointTests` の後に件数を確かめる方法を実装者が選び、台帳に記す。

- [ ] **Step 6: 層の検査が効くことを確かめる**

`GreetingController` に一時的に `GreetingRepository` のフィールドを加えて `GW test --tests '*ArchitectureTests'` → FAIL。元に戻す。

- [ ] **Step 7: コミット**

`feat: update and delete greetings`
