# GitHub PR・Actions 設定

公開リポジトリの `main` を対象とする管理者向け設定です。ワークフローの内容は [pr-ci.yml](../.github/workflows/pr-ci.yml) を参照してください。

## PR とマージ

- バージョン更新を含め、PR を merge commit で取り込みます。リポジトリ設定で squash merge と rebase merge を無効にします。
- PR CI は `main` 宛ての `pull_request` イベントで Java 21 の `build` と標準構成の `runGameTestServer` を実行します。
- Actions の既定権限は読み取りとし、Actions からの PR の作成・承認は無効にします。使用する Action は完全なコミット SHA で固定し、checkout の認証情報は永続化しません。

## main の保護

1. 公開後、`main` 宛ての PR で `PR CI / build` と `PR CI / gametest` が報告されることを確認します。必要ならワークフローを先に取り込みます。
2. `main` を対象とする有効な branch ruleset で、PR 経由の変更を必須にし、削除と force push を禁止します。マージ方法は merge commit に設定します。
3. GitHub Actions が報告する `build` と `gametest` を必須ステータスチェックに設定し、マージ前にブランチを最新の `main` に追従させます。設定画面で実際に報告されたチェックを選択します。
4. PR で必須チェックが揃うことと、保護の適用範囲を確認します。

[GitHub のリポジトリ用 ruleset 作成手順](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/creating-rulesets-for-a-repository)も参照してください。
