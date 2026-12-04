# 設計：外部 API（zipcloud）を呼ぶ住所検索

**状態：実装済み（`feat/zipcloud-address`）。実装で変えた点は「実装後の変更」に記す。**

「（利用者）」は利用者が決めた事項、「（設計者判断）」は設計者が提案し、利用者が会話で了承した事項、「（設計者判断・未確認）」は本書で初めて示す事項である。

## 目的

このテンプレートから作るプロジェクトが真似できる見本として、外部の API を呼ぶ機能を用意する。（利用者）

IT は後々、ローカルだけでなくデプロイ先（AWS など）でも実行できるようにする。そのため、IT は実在の公開 API を呼ぶ。（利用者）IT をデプロイ先で動かす仕組み（HTTP で外からアプリを呼ぶ形への移行、ロールバックの効かない片付け）は本書の範囲外とし、別件で設計する。（設計者判断）

## 題材

[zipcloud の郵便番号検索 API](https://zipcloud.ibsnet.co.jp/doc/api) を使う。（利用者）API キーが不要で、入力の検証、該当なし、相手の障害、応答の変換を自然に示せる。

### zipcloud の仕様（2026-12-04 に公式資料と実際の応答で確認）

- 要求：`GET https://zipcloud.ibsnet.co.jp/api/search?zipcode=1000001`
- 成功：`{"status":200,"message":null,"results":[{"zipcode":"1000001","prefcode":"13","address1":"東京都","address2":"千代田区","address3":"千代田","kana1":"ﾄｳｷｮｳﾄ","kana2":"ﾁﾖﾀﾞｸ","kana3":"ﾁﾖﾀﾞ"}]}`
- 該当なし：`{"status":200,"message":null,"results":null}`
- 入力の誤り：HTTP は 200 のまま、本文が `{"status":400,"message":"パラメータ「郵便番号」の桁数が不正です。","results":null}`。資料のエラーコードは 400（入力パラメータエラー）と 500（API 内部のエラー）。
- `Content-Type` は `text/plain`（本文は JSON、UTF-8）。
- 同じ郵便番号に複数の住所があり得る（既定で最大 20 件）。
- 規約：テストでの利用を禁じる文言は無い。無保証で、予告なく停止し得る。アクセス回数などの制約を設けることがある。

## 目標

- `GET /addresses/{zipcode}` で、郵便番号から住所の一覧を返す。
- 見本として次を示す。（設計者判断）
  - 外部 API の呼び出しを `client` 層に閉じ込める
  - 相手の応答の形をドメインの型に変換する
  - 「HTTP は 200 でも本文で失敗を返す」「`text/plain` で JSON を返す」といった相手の癖を `client` 層で吸収する
  - 相手の障害とタイムアウトを、こちらの 502 と 504 に変換する
  - 接続先とタイムアウトを設定で外から変えられるようにする
  - UT は偽の応答、IT は本物の API で試す

## 目標としないこと（設計者判断）

- DB への保存、キャッシュ、再試行、サーキットブレーカー
- カナ（`kana1`〜`kana3`）と `prefcode` の提供
- ハイフン付きの郵便番号（`100-0001`）の受け付け
- IT をデプロイ先で動かす仕組み（別件）

## 失敗とみなすこと

- 相手の失敗（本文の `status` が 200 以外）を、成功や 404 として返す。
- 相手の障害やタイムアウトで 500 を返す、または応答が返らない。
- UT が本物の zipcloud に接続する。
- IT が zipcloud を必要以上に呼ぶ（規約上、回数の制約を受け得るため）。
- `web` が `client` に依存する。

## 方式

### 選んだ方式

- CI の IT も本物の zipcloud を呼ぶ。（利用者）
- `RestClient` を直に使う `ZipcloudClient` を `client` 層に置く。（利用者）

### 検討した方式

| 論点 | 方式 | 利点 | 欠点 |
|---|---|---|---|
| IT の接続先 | A. CI も本物（採用） | デプロイ先と同じ条件で試せる。相手の仕様変更に早く気づける | 相手の都合で CI が赤くなり得る。そのときは再実行で切り分ける |
| | B. CI はスタブ、デプロイ先は本物 | CI が安定する | スタブが本物とずれても気づけない。仕組みが増える |
| 呼び出し方 | A. `RestClient` を直に使う（採用） | 処理がコードに現れ、相手の癖の扱いを読み解きやすい | 記述がやや長い |
| | B. `@HttpExchange` の宣言型クライアント | 記述が短い | 相手の癖の扱いはインタフェースの外に書くことになり、処理がフレームワークの裏に隠れる |
| 複数の住所 | A. 一覧で返す（採用、利用者） | 相手のデータを正しく表せる | 1 件でも配列になる |
| | B. 1 件目だけ返す | 単純 | 2 件目以降が黙って捨てられる |

## 設計

### API（設計者判断）

`GET /addresses/{zipcode}`

| 条件 | 応答 |
|---|---|
| 該当あり | 200、`[{"zipcode":"1000001","prefecture":"東京都","city":"千代田区","town":"千代田"}]` |
| `zipcode` が 7 桁の数字でない | 400 |
| 該当なし | 404 |
| 相手が失敗を返す（本文の `status` が 200 以外、HTTP のエラー、読めない本文） | 502 |
| 相手への接続または応答の待ちがタイムアウト | 504 |

- エラー応答はすべて `ProblemDetail`（`application/problem+json`）とする。
- 400 は zipcloud を呼ばずに返す。
- 502 の `detail` に相手の `message` をそのまま載せない。相手の内部の情報を利用者に漏らさないため。相手の `message` はログに残す。（設計者判断・未確認）

### パッケージと層（設計者判断）

```text
org.kajip.app.address
├── web/      AddressController、例外を ProblemDetail に変換する advice（AddressController に限定）
├── service/  AddressService、AddressNotFoundException、AddressLookupFailedException（502）、AddressLookupTimeoutException（504）
├── client/   ZipcloudClient、ZipcloudProperties、zipcloud の応答の record、ZipcloudException 系
└── domain/   Address（zipcode、prefecture、city、town）
```

- `ZipcloudClient` は zipcloud の応答を `List<Address>` に変換して返す。該当なしは空の一覧とする。
- `client` は、相手の失敗とタイムアウトを `client` 自身の例外で表す。`service` はそれを `service` の例外に変換する。`web` が `client` に依存しないようにするため。（設計者判断・未確認）
- zipcloud の応答の record は `client` の外に出さない。
- `AddressService` は DB を使わないため `@Transactional` を付けない。（設計者判断・未確認、下記の ArchUnit を参照）

### 層の依存の向き

| 層 | 依存してよい層 |
|---|---|
| `web` | `service`、`domain` |
| `service` | `persistence`、`client`、`domain` |
| `persistence` | `domain` |
| `client` | `domain` |
| `domain` | なし |

- `ArchitectureTests` の `layeredArchitecture()` に `Client` 層を加える。（設計者判断）
- `SERVICES_ARE_TRANSACTIONAL` は「`@Service` のクラスのうち、`persistence` に依存するものは `@Transactional` を付ける」に改める。DB を使わないサービスに無意味な `@Transactional` を強いないため。（設計者判断・未確認）
- `ArchitectureTests` の変更は人の承認が要る。

### 設定（設計者判断）

`@ConfigurationProperties("zipcloud")` の `ZipcloudProperties` で持ち、`application.properties` に既定値を置く。

| プロパティ | 環境変数 | 既定値 |
|---|---|---|
| `zipcloud.base-url` | `ZIPCLOUD_BASE_URL` | `https://zipcloud.ibsnet.co.jp` |
| `zipcloud.connect-timeout` | `ZIPCLOUD_CONNECT_TIMEOUT` | `2s` |
| `zipcloud.read-timeout` | `ZIPCLOUD_READ_TIMEOUT` | `5s` |

### テスト（設計者判断）

| 区分 | 対象 | 方法 |
|---|---|---|
| UT | `ZipcloudClient` | `MockRestServiceServer` で偽の応答を返す。成功（複数件を含む）、該当なし、本文の `status` が 400 と 500、HTTP の 500、読めない本文、タイムアウト、`text/plain` の応答 |
| UT | `AddressService` | `ZipcloudClient` をモックする。空の一覧で `AddressNotFoundException`、`client` の例外から `service` の例外への変換 |
| UT | `AddressController` | `@WebMvcTest` で `AddressService` をモックする。200、400（zipcloud を呼ばない）、404、502、504 と `ProblemDetail` の形 |
| IT | API 全体 | 本物の zipcloud を呼ぶ。`1000001` で「東京都千代田区千代田」を含むこと、`0000000` で 404。呼ぶのはこの 2 回のみ |

- UT が本物の zipcloud に繋がらないよう、`test` タスクでは `ZIPCLOUD_BASE_URL` を解決できないホストにする。DB の接続先と同じ考え方である。
- IT は郵便番号データの更新で結果が変わり得る。変わりにくい `1000001`（東京都千代田区千代田）を使い、「含む」で確かめる。

### 文書

- README：パッケージ構成に `client` 層。テストの構成の IT の定義を「外部のプロセス（PostgreSQL や外部 API）に繋ぐ」に改める。
- `doc/parameters.md`：`ZIPCLOUD_*` と、UT 用の `ZIPCLOUD_BASE_URL`。あわせて、PR #17 で消えた PIT の接続先の行を削る（更新漏れ）。
- OpenAPI とクラス図は `generateDocs` で更新する。

## 成功の基準

1. `generateDocs` と `check` が成功する。JaCoCo と PIT の閾値 80% を満たす。
2. 上の API の表のすべての行が UT で確かめられ、200 と 404 は IT でも確かめられている。
3. `web` から `client` を参照すると `check` が失敗する。
4. UT の実行中に zipcloud への接続が起きない。
5. IT が zipcloud を呼ぶのは 2 回のみである。

## 実装後の変更

- `spring-boot-starter-restclient` を依存に加えた。Spring Boot 4 では `RestClient.Builder` とタイムアウトの設定（`HttpClientSettings`）が別の starter に分かれているため。
- zipcloud の本文はバイト列で受け、`JsonMapper` で読む。zipcloud は charset の無い `text/plain` で返し、文字列で受けると ISO-8859-1 として読まれて文字化けするため。
- 空の本文も 502 とする。
- タイムアウトと接続拒否は、応答を返さないローカルのソケットと閉じたポートを相手に、本物の HTTP クライアントで UT する。偽のサーバーでは request factory が差し替わり、タイムアウトの設定を確かめられないため。

## 実装者に委ねること

- `text/plain` の JSON を読む方法（メッセージコンバータの対象の型を足す、文字列で受けて変換する、など）
- タイムアウトの設定方法（`ClientHttpRequestFactorySettings` など）と、タイムアウトを表す例外の判定
- 郵便番号の検証の方法（`@Pattern` を付けた `@PathVariable` の検証など）
- 例外の名前の細部と、`ProblemDetail` の `title` と `detail` の文言
- `MockRestServiceServer` を使うテストの組み立て方（`@RestClientTest` など）
