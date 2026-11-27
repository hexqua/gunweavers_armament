---
name: report-gametest-failure
description: runGameTestServer または runGameTestServerIrons が失敗したときに、初回観測と再実行結果を最終報告へ引き継ぐために使う。
---

# GameTest 失敗報告

1. 上書き前にタスク、テスト ID、失敗種別、診断を控える。ログは `build/gametest/base/logs/` または `build/gametest/irons/logs/` を見る。Gradle 終了コードに加えて GameTest の実行件数と終了ログを照合する。
2. 同じ作業ツリー・構成での再実行と、変更後の再実行を区別する。テストの timeout、実行ツールの中断、依存の取得失敗、サーバー起動失敗を区別する。
3. 再実行で成功しても、初回の結果と確認範囲を最終報告に残す。必要に応じて対象、位置、経過 tick、実際の命中先、chunk、共有状態を確認する。
4. 公開の報告ではアカウント名、端末名、ローカルの絶対パス、認証情報を除き、診断に必要なログのみ要約する。
