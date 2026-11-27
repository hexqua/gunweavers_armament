# Gunweaver's Armament の開発ルール

## 開発範囲

- Minecraft 1.21.1 / NeoForge、Java 21 を対象とする。1.20.1 への backport は予定していない。
- バージョンと実行方法は [開発構成](docs/development.md) を参照する。依存更新では標準構成と Irons 構成の配布 JAR の要件を突き合わせ、NeoForge 下限を見直す。
- ドキュメント、レビュー、コードコメント、コミットメッセージは原則日本語で記述する。プレイヤー向け文言は `lang` を使い、翻訳できない公開 Issue フォームや設定コメントは英語で記述する。ログ、例外、GameTest の診断文は検索性を保つため英語で記述する。

## 実装と検証

- 登録は対応する registry とイベントバスに接続する。レンダラー、画面、クライアント専用型への参照は専用サーバーから読み込まれるコードと分離する。
- 詠唱・装備・消費・命中による状態変更はサーバーが確定する。client から渡された対象・位置等を使う場合は、サーバー側で必要な権限、射程、対象の有効性、消費条件を適用する。
- Jewelry の外部型を参照する実装は依存有無の判定後に読み込む。標準構成での起動と Irons 構成での実際の連携を確認する。
- 登録・生成・機能を変更したら、影響する構成で `build` と GameTest を実行する。生成対象を変えたら `runData` と生成差分を確認する。テストの追加・変更は [テスト設計・整理方針](docs/testing-policy.md) に従う。
- 表示・音声・操作は、該当するクライアント構成と期待結果を人間へ引き継ぐ。実行できた検証の範囲と未確認事項を明記する。
- テキストは UTF-8 BOM なしとする。文書だけの変更では `checkTextEncodingHygiene` を単独で実行できる。

## レビューと引き渡し

- 差分と検証結果を確認し、JetBrains MCP の Inspection が利用できる場合は変更ファイルの問題も確認する。変更が原因で修正方針が明確な問題を直し、残った警告と未確認事項を伝える。
- 通常の実装・修正は未コミット差分で引き渡す。コミットは人間の確認後に明示指示を受けて実行する。GitHub 側の操作は実行環境の指示に従う。

## リポジトリ内スキル

| 用途 | スキル |
| --- | --- |
| コミット前の差分・指定コミットをレビュー | [review-local-change](.agents/skills/review-local-change/SKILL.md) |
| ベースブランチからの全差分と取り込みの準備状況をレビュー | [review-feature-branch](.agents/skills/review-feature-branch/SKILL.md) |
| client / server 境界に関わる変更をレビュー | [review-client-server-authority](.agents/skills/review-client-server-authority/SKILL.md) |
| GameTest の初回失敗と再実行結果を引き継ぐ | [report-gametest-failure](.agents/skills/report-gametest-failure/SKILL.md) |
| 人間向けのクライアント確認シナリオを整理 | [report-client-verification](.agents/skills/report-client-verification/SKILL.md) |
| 日本語のテキスト編集と文字化けの検証 | [text-encoding-hygiene](.agents/skills/text-encoding-hygiene/SKILL.md) |
