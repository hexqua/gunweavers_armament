# Gunweaver's Armament

## 概要

Iron's Arms 'n ArtificeとIron's Spells 'n Spellbooksの二つのMODの要素を利用する小さなアドオンMODです.

### ブランチとサポート方針

- 開発ブランチ `main` では Java 21 を使用します。
- 開発対象は Minecraft 1.21.1 / NeoForge です。Minecraft 1.20.1 への backport は予定していません。

## 導入方法

Minecraft 1.21.1 / NeoForge 21.1.238 以降で、本 MOD と依存 MOD の JAR を `mods` フォルダーに入れます。

- 必須は Iron's Spells 'n Spellbooks、Iron's Arms 'n Artifice、GeckoLib と、それらが要求する前提 MOD です。
- Iron's Gems 'n Jewelry は任意です。導入する場合は Atlas API など、Jewelry が要求する前提 MOD も揃えてください。
- **Iron's Spells 'n Spellbooks 4.0以降には現時点で未対応のため導入できません**

## 不具合報告

不具合は [GitHub Issues](https://github.com/hexqua/gunweavers_armament/issues) へ報告してください。
この README は主に開発者向けの情報を扱います。プレイヤー向けの機能紹介と任意 MOD 連携の説明は、公開時に CurseForge の Description に集約する予定です。

## 開発環境

Java 21 と Gradle Wrapper を使用します。MOD ID は `gunweaversarmament` です。

- [開発構成と実行コマンド](docs/development.md)
- [テスト設計・整理方針](docs/testing-policy.md)
- [リポジトリの作業ルールとスキル](AGENTS.md)

## PR 運用

`main` への取り込みはブランチと PR を使い、バージョン更新を含め merge commit に統一します。rebase merge と squash merge は使用しません。

PR では `PR CI / build` と `PR CI / gametest` を確認します。CI の GameTest は標準構成で実行し、Jewelry との連携は対応するローカル構成で検証します。管理者向けの適用手順は [GitHub PR・Actions 設定](docs/github-pr-protection.md) を参照してください。

## ライセンスや使用について

### 許可(Permissions)

- modpackにはご自由にどうぞ
- 前提modにするのもご自由にどうぞ
- リソースパックもご自由にどうぞ
- スクリーンショット、プレイ動画、動画配信も収益化含めご自由にどうぞ
- Portは自由ですが **公認は絶対しません。** ライセンスに従った上で自己責任で行ってください。

### 禁止(Restrictions)

- `THIRD_PARTY_NOTICES.md`にある素材のライセンスを破るのはやめてください
- Portについて聞くことはやめてください

### License

- コードは [MIT](LICENSE) です。
- 本プロジェクトのオリジナルアセットは [CC0-1.0](ASSETS_LICENSE.md) です。
- 第三者のアセットには [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) に記載するライセンスが適用されます。
