# UT と IT の分離 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** UT を `src/test`、IT を `src/integrationTest` に分け、JUnit のタグで区分を結果に残し、JaCoCo と PIT を区分に合わせる。

**Architecture:** Gradle の JVM Test Suite で `integrationTest` スイートを追加する。区分のアノテーションと検査ルールは `java-test-fixtures` に置いて両スイートで共有する。PIT は UT のみ、JaCoCo は UT・IT・合算の 3 レポートで閾値は合算に掛ける。

**Tech Stack:** Gradle 9.9（Kotlin DSL）、JUnit Jupiter、ArchUnit 1.5.1、JaCoCo 0.8.16、PIT（gradle-pitest-plugin 1.19.0）

**Spec:** `doc/specs/2026-12-04-unit-integration-test-split-design.md`

## Global Constraints

- Gradle はホストで実行しない。`npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>` で実行する（以下 `GW <タスク>` と略す）。
- 各タスクのコミット前に `GW generateDocs check` を成功させる。`doc/autogen/` は直接編集しない。
- 閾値（JaCoCo の行カバレッジ 80%、PIT のミューテーションスコア 80%）を下げない。
- UT の定義は「PostgreSQL に繋がない」。IT は「繋ぐ」。
- コミットは `claude-code-coding-agent[bot]` の名義で、Conventional Commits に従う（`doc/agent-workflow.md`）。
- 共有のテスト用コードのパッケージは `org.kajip.testing` とする。`org.kajip.app` 配下に置くと、`ArchitectureTests` の層のルールと PIT の対象に入ってしまうため。

## Review Focus

1. UT が誤って DB に繋ぐ：Dev Container の `SPRING_DATASOURCE_URL` で開発用 `app` に繋がらず、失敗すること（Task 3 Step 9）。
2. 区分のアノテーションを付け忘れたテストを追加する：`check` が失敗すること（Task 2 Step 6、Task 3 Step 8）。
3. 移動でテストを取りこぼす：分離後の UT と IT の件数の和が、分離前の件数と追加分の和に一致すること（Task 3 Step 7）。
4. `generateDocs` の順序：`generateOpenApi` が書いた `openapi.json` を、移動先の `integrationTest` が古い文書と比べて落ちないこと（Task 3 Step 6）。
5. カバレッジの閾値が UT だけで判定される：合算の実行データで判定していること（Task 3 Step 10）。

---

### Task 0: 分離前の基準値を測る

**Files:** なし（測定値は PR の説明に記す）

- [ ] **Step 1: 全検査を実行する**

Run: `GW clean check`
Expected: BUILD SUCCESSFUL

- [ ] **Step 2: テスト件数を数える**

Run: `npx -y @devcontainers/cli exec --workspace-folder . sh -c "grep -ho 'tests=\"[0-9]*\"' build/test-results/test/*.xml | grep -o '[0-9]*' | paste -sd+ | bc"`
Expected: 件数（分離前の総数 N0）。記録する。

- [ ] **Step 3: PIT の実行時間を測る**

Run: `GW pitest --rerun-tasks`（Gradle の出力の `BUILD SUCCESSFUL in Xs` と、PIT の統計の `Ran N tests` を記録する）
Expected: BUILD SUCCESSFUL。時間 T0 を記録する。

---

### Task 1: `GreetingController` の UT を追加する

PIT を UT のみで回しても `GreetingController` の変異を検出できるようにする。既存の IT は名前を変えて残す。

**Files:**
- Rename: `src/test/java/org/kajip/app/greeting/web/GreetingControllerTests.java` → `GreetingEndpointTests.java`（クラス名も変更。中身はそのまま）
- Create: `src/test/java/org/kajip/app/greeting/web/GreetingControllerTests.java`

**Interfaces:**
- Produces: UT `GreetingControllerTests`、IT `GreetingEndpointTests`（Task 3 で移動する）

- [ ] **Step 1: 既存の IT を `GreetingEndpointTests` に改名する**（`git mv` とクラス名の変更）

- [ ] **Step 2: UT を書く**

`@WebMvcTest(GreetingController.class)`、`@MockitoBean GreetingRepository repository`。

```java
@Test
void greetingsReturnsWhatTheRepositoryFinds() throws Exception {
  given(repository.findAll()).willReturn(List.of(new Greeting(1L, "Hi")));

  mockMvc
      .perform(get("/greetings"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].id").value(1))
      .andExpect(jsonPath("$[0].message").value("Hi"));
}
```

- [ ] **Step 3: 実行して成功を確かめる**

Run: `GW test --tests '*GreetingControllerTests'`
Expected: PASS

- [ ] **Step 4: 検証が効くことを確かめる**

`GreetingController.greetings()` を一時的に `List.of()` を返すように変え、Step 3 を実行する。
Expected: FAIL。確かめたら元に戻す。

- [ ] **Step 5: コミット**

`GW spotlessApply generateDocs check` の後、`test: add a unit test for GreetingController`

---

### Task 2: 区分のアノテーションと検査ルールを追加し、UT に付ける

**Files:**
- Modify: `build.gradle.kts`（`java-test-fixtures` プラグインと `testFixtures*` の依存）
- Create: `src/testFixtures/java/org/kajip/testing/UnitTest.java`
- Create: `src/testFixtures/java/org/kajip/testing/IntegrationTest.java`
- Create: `src/testFixtures/java/org/kajip/testing/TestClassificationRules.java`
- Create: `src/test/java/org/kajip/app/TestClassificationTests.java`
- Modify: `src/test` のすべてのテストクラス（`@UnitTest` を付ける。`ArchitectureTests` は `@ArchTag("architecture")`）

**Interfaces:**
- Produces:
  - `@UnitTest`：`@Tag("unit")` を付けた合成アノテーション（`@Target(TYPE)`、`@Retention(RUNTIME)`）
  - `@IntegrationTest`：`@Tag("integration")` を付けた合成アノテーション
  - `TestClassificationRules.classesIn(String sourceSet): JavaClasses` — `build/classes/java/<sourceSet>` を ArchUnit で読み込む
  - `TestClassificationRules.testClassesAreAnnotatedWithAnyOf(Class<? extends Annotation>... annotations): ArchRule` — テストのメソッドまたはフィールド（`@Testable` をメタアノテーションに持つもの：`@Test`、`@ParameterizedTest`、`@ArchTest` など）を持つトップレベルのクラスは、いずれかのアノテーションを持たねばならない

- [ ] **Step 1: `build.gradle.kts` に `java-test-fixtures` を加える**

依存：`testFixturesApi("org.junit.jupiter:junit-jupiter-api")`、`testFixturesImplementation("com.tngtech.archunit:archunit:1.5.1")`。版は Spring Boot の BOM と既存の ArchUnit に揃える。

- [ ] **Step 2: `UnitTest`、`IntegrationTest`、`TestClassificationRules` を書く**

- [ ] **Step 3: 失敗するテストを書く**

```java
@UnitTest
class TestClassificationTests {
  @Test
  void unitTestsAreClassified() {
    // IntegrationTest is allowed only until Task 3 moves the integration tests out.
    testClassesAreAnnotatedWithAnyOf(UnitTest.class, ArchTag.class, IntegrationTest.class)
        .check(classesIn("test"));
  }
}
```

- [ ] **Step 4: 実行して失敗を確かめる**

Run: `GW test --tests '*TestClassificationTests'`
Expected: FAIL。違反に `HelloControllerTests`、`GreetingControllerTests`、`ArchitectureTests` などの名が並ぶ。`ArchitectureTests` が並ばなければ、`@ArchTest` が `@Testable` を持たないので、ルールの判定条件を見直す。

- [ ] **Step 5: `src/test` の各テストクラスに区分のアノテーションを付ける**

- `@UnitTest`：`HelloControllerTests`、`GreetingControllerTests`、`ClassDiagramGeneratorTests`、`TestClassificationTests`
- `@ArchTag("architecture")`：`ArchitectureTests`
- `@IntegrationTest`：`GreetingRepositoryTests`、`GreetingEndpointTests`、`HealthEndpointTests`、`SpringBootTemplateApplicationTests`、`OpenApiDocumentTests`（Task 3 で移す）

- [ ] **Step 6: 実行して成功を確かめ、付け忘れが検出されることを確かめる**

Run: `GW test`
Expected: PASS。`HelloControllerTests` の `@UnitTest` を一時的に外して再実行すると FAIL。元に戻す。

- [ ] **Step 7: タグが結果に残ることを確かめる**

Run: `GW test --tests '*HelloControllerTests'` を、`useJUnitPlatform { includeTags("unit") }` を一時的に指定した状態と `excludeTags("unit")` の状態で実行する。
Expected: 前者は 1 件実行、後者は 0 件。確かめたら元に戻す。`ArchitectureTests` についても `architecture` タグで同様に確かめる。

- [ ] **Step 8: コミット**

`test: tag tests as unit or integration and check the tags`

---

### Task 3: `integrationTest` スイートを追加し、IT を移す

**Files:**
- Modify: `build.gradle.kts`
- Move: `src/test/java/...` → `src/integrationTest/java/...`（同じパッケージのまま）
  - `org/kajip/app/greeting/persistence/GreetingRepositoryTests.java`
  - `org/kajip/app/greeting/web/GreetingEndpointTests.java`
  - `org/kajip/app/HealthEndpointTests.java`
  - `org/kajip/app/SpringBootTemplateApplicationTests.java`
  - `org/kajip/app/OpenApiDocumentTests.java`
- Create: `src/integrationTest/java/org/kajip/app/IntegrationTestClassificationTests.java`

**Interfaces:**
- Consumes: Task 2 の `@IntegrationTest`、`TestClassificationRules`
- Produces: Gradle タスク `integrationTest`、`jacocoIntegrationTestReport`、`jacocoMergedReport`

- [ ] **Step 1: `testing.suites` に `integrationTest`（`JvmTestSuite`）を登録する**

- 依存：`implementation(project())`、`implementation(testFixtures(project()))`。`integrationTestImplementation` と `integrationTestRuntimeOnly` は `testImplementation` と `testRuntimeOnly` を継承させ、Spring Boot のテスト用 starter を二重に書かない。
- `integrationTest` は `test` の後に実行する（`shouldRunAfter(tasks.test)`）。
- 既存の `tasks.withType<Test> { useJUnitPlatform() }` はそのまま両方に効く。JVM Test Suite の API が incubating かを公式資料で確かめ、PR の説明に記す。

- [ ] **Step 2: DB の接続先を区分ごとに設定する**

- `integrationTest`：`SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/app_test`（現在の `withType<Test>` から移す）
- `test`：接続できない値（例：`jdbc:postgresql://ut-must-not-use-db.invalid:5432/none`）。理由を一行コメントで残す。

- [ ] **Step 3: IT を `git mv` で移し、UT 側の許可から `IntegrationTest.class` とその注記を外す**

- [ ] **Step 4: IT 側の検査を書く**

```java
@IntegrationTest
class IntegrationTestClassificationTests {
  @Test
  void integrationTestsAreClassified() {
    testClassesAreAnnotatedWithAnyOf(IntegrationTest.class).check(classesIn("integrationTest"));
  }
}
```

- [ ] **Step 5: 既存タスクを付け替える**

- `generateOpenApi`：`testClassesDirs` と `classpath` を `integrationTest` のソースセットに
- `generateSchemaDoc`、`verifySchemaDoc`：`dependsOn(tasks.named("integrationTest"))`
- `openApiDocument` の `inputs.files` と `mustRunAfter(generateOpenApi)` は `integrationTest` へ、`classDiagram` の分と `mustRunAfter(generateClassDiagram)` は `test` に残す
- `tasks.check`：`integrationTest` に依存させる

- [ ] **Step 6: JaCoCo を 3 つのレポートにする**

- `jacocoTestReport`（既存、UT）
- `jacocoIntegrationTestReport`：`integrationTest` の実行データ。`integrationTest` の `finalizedBy` にする
- `jacocoMergedReport`：両方の実行データ
- `jacocoTestCoverageVerification`：実行データを両方にし、`dependsOn` も両方にする
- 既存の `withType<JacocoReportBase>` の `classDirectories` の設定は 3 つすべてに効くことを確かめる

- [ ] **Step 7: 全検査と生成物を確かめる**

Run: `GW generateDocs check`
Expected: BUILD SUCCESSFUL。`git status` で `doc/autogen/` に差分が無い。

- [ ] **Step 8: 件数を確かめる**

Task 0 Step 2 のコマンドを `build/test-results/test` と `build/test-results/integrationTest` に対して実行する。
Expected: UT ＋ IT ＝ N0 ＋ 3（Task 1 の UT、Task 2 と Task 3 の検査テスト 2 件。ArchUnit の `@ArchTest` は 1 フィールド 1 件で変わらない）。

- [ ] **Step 9: 付け忘れと DB の使用が検出されることを確かめる**

- `GreetingRepositoryTests` の `@IntegrationTest` を一時的に外して `GW integrationTest` → FAIL
- `HelloControllerTests` を一時的に `@SpringBootTest` ＋ `@AutoConfigureMockMvc` に変えて `GW test --tests '*HelloControllerTests'` → FAIL（DB に繋げないため）
- どちらも元に戻す

- [ ] **Step 10: 合算で判定していることを確かめる**

`build/reports/jacoco/` に 3 つのレポートの XML と HTML があることを確かめる。`jacocoTestCoverageVerification` の `executionData` に両方の `.exec` が入っていることを、`GW jacocoTestCoverageVerification --info` の出力で確かめる。

- [ ] **Step 11: コミット**

`test: run integration tests in their own suite`

---

### Task 4: PIT を UT のみで実行する

**Files:**
- Modify: `build.gradle.kts`（`pitest` ブロック）

- [ ] **Step 1: PIT の `jvmArgs`（DB の接続先）を消す**

gradle-pitest-plugin は既定で `test` ソースセットのみを使う。`testSourceSets` を明示する必要があるかを確かめ、必要なら `setOf(sourceSets.test.get())` とする。

- [ ] **Step 2: 実行して時間を測る**

Run: `GW pitest --rerun-tasks`
Expected: BUILD SUCCESSFUL、ミューテーションスコア 80% 以上。時間 T1 と `Ran N tests` を記録し、T1 < T0 を確かめる。

- [ ] **Step 3: コミット**

`build: run mutation tests against unit tests only`

---

### Task 5: 文書を更新する

**Files:**
- Modify: `README.md`、`doc/directory-structure.md`、`CLAUDE.md`、`.claude/rules/test-database.md`

- [ ] **Step 1: README**

- 「パッケージ構成」の後に「テストの構成」節：UT と IT の定義、置き場所、`@UnitTest`／`@IntegrationTest`／`architecture` タグ、付け忘れは `check` が検出すること
- 「使い方」の `./gradlew test` に `./gradlew integrationTest` を並べる
- 「データベース」：`app_test` を使うのは `integrationTest` のみ。UT は DB に繋げない
- 「静的解析」の JaCoCo の行は「UT と IT の合算」、PIT の行は「UT のみ」と記す
- 「レポートの確認」に IT の結果と JaCoCo の 3 レポートの場所を加える

- [ ] **Step 2: `doc/directory-structure.md`**：`src/integrationTest/`、`src/testFixtures/`、`doc/specs/` を加える

- [ ] **Step 3: `CLAUDE.md`**：主なタスクの表に `integrationTest` を加え、`test` は「UT のみ」とする。「実行環境」のテストの行を `integrationTest` 経由に改める

- [ ] **Step 4: `.claude/rules/test-database.md`**：`paths` を `src/integrationTest/**` にし、「DB を使うテストは `src/integrationTest` に置く」を加える

- [ ] **Step 5: コミット**

`GW generateDocs check` の後、`docs: describe the unit and integration test suites`
