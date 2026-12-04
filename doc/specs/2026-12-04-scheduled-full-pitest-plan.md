# UT と IT を対象にした PIT の定期実行 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `./gradlew pitest -Ppitest.full` で UT と IT を対象に PIT を流し、週 1 回の GitHub Actions で実行してレポートを保存する。

**Architecture:** `build.gradle.kts` の `pitest { }` で `providers.gradleProperty("pitest.full")` の有無を見て、対象の試験、除外、子の JVM の system property、レポートの場所を切り替える。ワークフロー `full-pitest.yml` は Dev Container の中でそれを流し、`build/reports/pitest-full` を artifact に残す。

**Tech Stack:** Gradle 9.9（Kotlin DSL）、gradle-pitest-plugin 1.19.0、PIT 1.30.2、GitHub Actions

**Spec:** `doc/specs/2026-12-04-scheduled-full-pitest-design.md`

## Global Constraints

- Gradle は `npx -y @devcontainers/cli exec --workspace-folder . ./gradlew <タスク>` で実行する（以下 `GW <タスク>`）。
- 引数なしの `pitest`（`check` の中）の振る舞いを変えない。
- `-Ppitest.full` の子の JVM：`-Dspring.datasource.url=jdbc:postgresql://db:5432/app_test`、`-Dzipcloud.base-url=https://pitest-uses-no-network.invalid`。除外は `org.kajip.app.address.web.AddressEndpointTests`。レポートは `build/reports/pitest-full`。閾値 80%。
- ワークフロー：毎週月曜 03:00 JST（cron `0 18 * * 0`）と `workflow_dispatch`、`contents: read`、60 分、artifact は成否にかかわらず 90 日保存、アクションは SHA で固定する。
- 各タスクのコミット前に `GW spotlessApply generateDocs check` を成功させる。

## Review Focus

1. `-Ppitest.full` の実行が開発用の DB `app` を書き換えないこと（Task 1 Step 3）。
2. 本物の zipcloud に繋がる試験が残っていないこと。`AddressEndpointTests` が流れれば、解決できない接続先のため緑の試験が失敗し、PIT が止まる（Task 1 Step 3）。
3. 引数なしの `pitest` の対象とレポートの場所が変わらないこと（Task 1 Step 4）。
4. PIT が閾値を下回ったとき、ワークフローが失敗し、それでもレポートが保存されること（Task 2 Step 1 の `if: always()`）。

---

### Task 1: `pitest` の切り替え

**Files:**
- Modify: `build.gradle.kts`（`pitest { }`）
- Modify: `doc/parameters.md`

- [ ] **Step 1: 切り替えを書く**

`pitest { }` に、`pitest.full` があるときだけ次を設定する。理由（IT は遅いため定期実行のみ、DB の接続先を上書きする理由、zipcloud の IT を外す理由）を注釈で残す。
- `testSourceSets` に `integrationTest` を加える
- `excludedTestClasses` に `org.kajip.app.address.web.AddressEndpointTests`
- `jvmArgs` に上記の 2 つの system property
- `reportDir` を `build/reports/pitest-full`

- [ ] **Step 2: 定期実行の PIT を流す前に、開発用の DB の件数を控える**

Run: `docker exec spring-boot-template_devcontainer-db-1 psql -U app -d app -tAc "select count(*), max(id) from greeting"`

- [ ] **Step 3: 定期実行の PIT を流す**

Run: `GW pitest -Ppitest.full`（所要時間を控える）
Expected:
- 成功し、スコアが 80% 以上
- `build/reports/pitest-full/index.html` がある
- Step 2 と同じ件数と `max(id)`
- 「緑の試験が失敗した」旨のエラーが無い（`AddressEndpointTests` が外れていることの裏づけ）

- [ ] **Step 4: 引数なしの `pitest` が変わらないことを確かめる**

Run: `GW pitest --rerun-tasks` ではなく `GW pitest`（入力が変わったため再実行される）
Expected: `build/reports/pitest/index.html` が更新され、変異の数が今と同じ 39 個

- [ ] **Step 5: `doc/parameters.md` の「テスト」の表に、`-Ppitest.full` の時の子の JVM の 2 つの system property を加える**

- [ ] **Step 6: コミット**

`build: run PIT over unit and integration tests with -Ppitest.full`

---

### Task 2: ワークフローと文書

**Files:**
- Create: `.github/workflows/full-pitest.yml`
- Modify: `README.md`、`doc/guards.md`

- [ ] **Step 1: ワークフローを書く**

`check.yml` と同じ checkout と Dev Container の起動の後、`./gradlew --console=plain pitest -Ppitest.full` を流す。`actions/upload-artifact` を SHA で固定し、`if: always()` で `build/reports/pitest-full` を `retention-days: 90` で保存する。`timeout-minutes` は 60 とし、Task 1 Step 3 の所要時間が 20 分を超えていたら見直す。

- [ ] **Step 2: YAML を確かめる**

Run: `python3 -c "import json,sys; ..."` の代わりに `ruby -ryaml -e 'YAML.load_file(".github/workflows/full-pitest.yml")'`
Expected: エラーなし。`on` に `schedule` と `workflow_dispatch`、`permissions` が `contents: read`。

- [ ] **Step 3: 文書を更新する**

- README「静的解析」の表の PIT の行に「定期実行（週 1 回、`full-pitest.yml`）では UT と IT」と加え、レポートの確認に `build/reports/pitest-full/index.html` を加える。
- `doc/guards.md` の PIT の行に同じ趣旨を加える。

- [ ] **Step 4: コミット**

`ci: run PIT over unit and integration tests every week`

- [ ] **Step 5: マージ後の確認（PR の説明に記す）**

`workflow_dispatch` は既定のブランチにあるワークフローしか動かせないため、マージ後に `gh workflow run full-pitest.yml` で手動実行し、成功と artifact を確かめる。
