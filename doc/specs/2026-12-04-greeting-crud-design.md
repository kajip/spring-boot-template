# 設計：greeting の CRUD とサービス層

**状態：実装済み（`feat/greeting-crud`）。レビューを受けて変えた点は「実装後の変更」に記す。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が提案し、利用者が会話で了承した事項である。

## 目的

このテンプレートから作るプロジェクトが真似できる見本として、DB の CRUD 操作を備えた API を用意する。（利用者）

サンプル API の拡張は 2 件ある。本書は 1 件目の CRUD を扱う。2 件目の外部 API の呼び出しは、本書の完了後に別に設計する。（設計者判断）

## 目標

- `greeting` に作成、取得、更新、削除の API を揃える。
- 見本として次を示す。（設計者判断）
  - 入力の検証（Bean Validation）
  - エラー応答の統一（`ProblemDetail`、RFC 9457）
  - 存在しない ID への 404
  - 入力用の型とドメインの型の分離
  - サービス層（業務ロジックの置き場所）と、層の依存の向きの ArchUnit による検査
  - UT と IT の両方のテスト、OpenAPI への反映

## 目標としないこと（設計者判断）

- 認証・認可、ページング、楽観ロック。見本が膨らみ要点がぼやけるため。必要になったら別件で足す。
- 外部 API の呼び出し（別件）。
- `hello` の変更。

## 失敗とみなすこと

- 見本として真似した結果、層の依存の向きが崩れても検査が通る。
- エラー応答の形式が操作ごとに異なる。
- JaCoCo（80%）や PIT（80%）の閾値を下げる。
- テストが `app_test` にデータを残す。

## 方式

### 選んだ方式（利用者）

サービス層を足す（`web` → `service` → `persistence`）。

### 検討した方式

| 方式 | 利点 | 欠点 |
|---|---|---|
| A. サービス層を足す（採用） | 実務で多い形で真似しやすい。業務ロジックの置き場所が明確。外部 API の呼び出しと DB を組み合わせる処理も置ける | `ArchitectureTests` の変更が要る（人の承認が必要）。CRUD だけでは中身の薄い層になる |
| B. 現在の形（`web` から `persistence` を直に呼ぶ） | 小さく済む | 外部 API と DB を組み合わせる処理の置き場所が無く、コントローラが膨らむ |

## 設計

### API（設計者判断）

既存の `GET /greetings` は残す。

| 操作 | 成功 | 失敗 |
|---|---|---|
| `GET /greetings` | 200、一覧 | － |
| `GET /greetings/{id}` | 200、1 件 | 404 |
| `POST /greetings` | 201、作成した 1 件、`Location: /greetings/{id}` | 400 |
| `PUT /greetings/{id}` | 200、更新後の 1 件 | 400、404 |
| `DELETE /greetings/{id}` | 204 | 404 |

- 応答の 1 件は `{"id": 1, "message": "..."}` とする（現在の一覧と同じ形）。
- 入力は `{"message": "..."}` のみ。`message` は空白のみを不可とし、長さは 1〜200 文字とする。
- 存在しない ID の DELETE は 204 ではなく 404 を返す。GET と PUT に揃え、見本の読み手が迷わないようにするため。
- エラー応答はすべて `ProblemDetail`（`application/problem+json`）とする。検証エラーも含む。

### パッケージと層（設計者判断）

```text
org.kajip.app.greeting
├── web/          GreetingController、GreetingRequest（入力の record）、例外を 404 に変換する @RestControllerAdvice
├── service/      GreetingService、GreetingNotFoundException
├── domain/       Greeting（現状のまま）
└── persistence/  GreetingRepository（現状のまま）
```

- `GreetingNotFoundException` は HTTP を知らない例外とする。HTTP の状態コードへの変換は `web` の責務とする。
- 入力の `GreetingRequest` とドメインの `Greeting` を分ける。外部から来るデータの形と、ドメインの形を独立に変えられるようにするため。

### 層の依存の向き（設計者判断）

| 層 | 依存してよい層 |
|---|---|
| `web` | `service`、`domain` |
| `service` | `persistence`、`domain` |
| `persistence` | `domain` |
| `domain` | なし |

- `web` から `persistence` への直接の依存は禁じる（現在は許している）。
- `ArchitectureTests` に `service` 層を加え、上の表を検査する。サービスのクラス（`@Service`）は `service` に置くことも検査する。
- `ArchitectureTests` の変更は CODEOWNERS により人の承認が要る。

### 依存の追加

- `spring-boot-starter-validation`（Bean Validation）
- テスト用の starter が必要かは実装時に確かめる。

### テスト

| 区分 | 対象 | 方法 |
|---|---|---|
| UT | `GreetingService` | リポジトリをモックする。見つからないときに `GreetingNotFoundException` を投げることを含む |
| UT | `GreetingController` | `@WebMvcTest` でサービスをモックする。各操作の状態コード、`Location`、検証エラーの 400、404 の `ProblemDetail` を確かめる |
| IT | API 全体 | MockMvc と実 DB で、作成 → 取得 → 更新 → 削除 → 取得（404）を通す。片付けは `@Transactional` のロールバックに任せる（`.claude/rules/test-database.md`） |

- 既存の `GreetingControllerTests`（UT）と `GreetingEndpointTests`（IT）を拡張する。
- 既存の IT の `"Hello, World!"` を「含む」で確かめる方針は保つ。

### 文書

- README の「パッケージ構成」：`service` 層と依存の向き
- OpenAPI（`doc/autogen/openapi.json`）は `generateDocs` で更新する。クラス図も同様。

## 成功の基準

1. `generateDocs` と `check` が成功する。JaCoCo と PIT の閾値 80% を満たす。
2. 上の表のすべての操作が、成功と失敗の両方で IT または UT により確かめられている。
3. `web` から `persistence` を直に参照すると `check` が失敗する。
4. エラー応答（400、404）がすべて `ProblemDetail` の形である。
5. IT の後に `app_test` にデータが残らない。

## 実装後の変更

実装後のレビュー（別の担当者による）を受けて、次を変えた。

- `Location` は相対パスではなく、要求の URI から組み立てた絶対 URI（例：`http://localhost/greetings/5`）とする。コンテキストパスやプロキシの接頭辞があっても正しい場所を指すため。（設計者判断）
- OpenAPI に POST の成功を 201 と記述する。`ResponseEntity` だけでは springdoc が 200 と記述していたため。
- `GreetingService` に `@Transactional` を付け、読み取りは `readOnly = true` とする。サービスがトランザクションの境界を持つ型を見本として示すため。READ COMMITTED では「存在の確認の後に別のトランザクションが削除する」競合は残り、サンプルでは許容する。（利用者）
- `@Service` のクラスに `@Transactional` が付いていることを ArchUnit で検査する。（設計者判断）
- 検証エラーの `ProblemDetail` に、失敗したフィールドとメッセージを `errors` として載せる。例：`{"errors": {"message": ["must not be blank"]}}`。（設計者判断）
- 例外を変換する advice の適用範囲を `GreetingController` に絞り、Spring Boot 標準の handler より優先させる。（設計者判断）
- `message` の最小長 1 を OpenAPI に載せるため、`@Size(min = 1, max = 200)` とする。

## 実装者に委ねること

- `ProblemDetail` の有効化の方法（`spring.mvc.problemdetails.enabled` など）と、404 の `ProblemDetail` の `title`、`detail` の文言
- サービスのメソッドの名前と引数
- 応答に `Greeting` をそのまま返すか、応答用の record を設けるか（形は上記の JSON に従う）
- `@Service` の配置を検査する ArchUnit のルールの書き方
