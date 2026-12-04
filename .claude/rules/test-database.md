---
paths:
  - "src/integrationTest/**"
---

# テストのデータベースの片付け

DB を使うテストは IT として `src/integrationTest` に置き、`@IntegrationTest` を付ける。UT（`src/test`）は DB に繋げない。

IT は共有の `app_test` に繋ぐ。どのテストの後も、DB をマイグレーション直後の状態に戻す。

- 書き込むテストはトランザクション内で実行してロールバックする。`@DataJdbcTest` は既定でそうなる。`@SpringBootTest` と MockMvc で書き込むときは `@Transactional` を付ける。
- コミットが要るテスト（`RANDOM_PORT` の HTTP、非同期処理、コミット時の制約）はロールバックが効かない。追加する前に片付けの方法を人と決める。
- 検証は残ったデータに左右されないようにする。テストのデータはテスト自身が作って ID で引く。件数や先頭の要素に頼らない。マイグレーションの初期データは「含む」で確かめる。
