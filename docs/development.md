# 開発構成

JDK 21 を用意し、リポジトリルートで Gradle Wrapper を実行します。IntelliJ IDEA では Gradle プロジェクトとして開き、Gradle JVM に JDK 21 を指定します。ターミナルの Wrapper は `JAVA_HOME` または `PATH` の Java を使用します。PowerShell では `JDK21_HOME` を設定するか、JDK 21 をユーザーの `.jdks` または `.gradle/jdks` に置くと、`./scripts/use-java.ps1` で現在のセッションに設定できます。スクリプトの実行が制限された環境では `JAVA_HOME` を直接設定してください。

```powershell
./gradlew.bat build
./gradlew.bat runGameTestServer
```

macOS / Linux では `./gradlew` を使用します。ビルドした JAR は `build/libs/` に出力されます。

## 依存関係

- [gradle.properties](../gradle.properties) でバージョンと配布ファイル ID を固定します。[build.gradle](../build.gradle) は開発時の依存と実行構成を、[neoforge.mods.toml](../src/main/templates/META-INF/neoforge.mods.toml) は配布時の必須・任意依存を定義します。
- 必須の Spellbooks、Artifice、GeckoLib はコンパイルと実行の両方で参照できます。IDEA の Gradle ソース取得を有効にしているため、依存元が公開しているソース JAR から実装を確認できます。Iron's Lib、Curios、playerAnimator は必須 MOD の前提として開発環境に追加しています。
- 全開発構成に JEI、Jade、MmmMmmMmmMmm と、その前提の Moonlight Lib が入ります。JEI が使う Mezz Config は固定した JEI の JAR に同梱されています。
- Jewelry はコンパイル時に参照でき、Irons・Compat・Spellbullet の実行時に Atlas API と一緒に追加されます。
- 依存を更新したら、標準・Irons・Compat・Spellbullet の直接依存、推移依存、同梱 MOD の NeoForge 要件を確認し、最も高い下限を `neo_version` に設定します。現在の下限 `21.1.265` は Artifices Assortie の要求です。

### Spellbooks 4.0 への移行

Spellbooks 4.0 では詠唱 API に破壊的変更が入るため、配布用の `neoforge.mods.toml` で `1.21.1-4.0.0` を除外上限に設定しています。NeoForge はクライアントと専用サーバーの両方で、この上限以上のバージョンを起動時に拒否します。Maven のバージョン比較では `1.21.1-4.0.0-beta` のように正式版より前と判定されるプレリリースが範囲に含まれますが、4.0 のプレリリースもサポート対象外です。

4.x 対応では、`gradle.properties` の `irons_spells_version` を更新し、詠唱 API への移行と TOML の上限解除を同じ変更に含めます。その差分で `build` と影響する各構成の GameTest を実行し、クライアントでの起動と詠唱も確認します。

### Compat

Compat は Irons をベースに、外部 MOD との同時使用時のバランスを確認する開発用構成です。以下の MOD と、Armaments の動作に必要な [HazentouveLib 1.0.11](https://www.curseforge.com/minecraft/mc-mods/hazentouvelib/files/8977077) および [Caelus API 7.0.1](https://modrinth.com/mod/caelus/version/KsfI4QsR) を実行時に読み込みます。HazentouveLib は Armaments 1.0.3 との互換性のために固定しています。

| MOD | 固定バージョン |
| --- | --- |
| Apprentice's Codex | [1.0.1.1](https://www.curseforge.com/minecraft/mc-mods/apprentices-codex/files/9773393) |
| Artifices Assortie | [0.3.1](https://www.curseforge.com/minecraft/mc-mods/artifices-assortie/files/10247476) |
| Arms 'n Artifice: Heavy Artillery | [1.21.1-0.2.2](https://www.curseforge.com/minecraft/mc-mods/arms-n-artifice-heavy-artillery/files/9766444) |
| Expansion Pack for Iron's Arms 'n Artifice | [1.1.1](https://www.curseforge.com/minecraft/mc-mods/expansion-pack-for-irons-arms-n-artifice/files/9239326) |
| Hazen's Archaic Hexerei Armaments | [1.0.3](https://www.curseforge.com/minecraft/mc-mods/hazens-archaic-hexerei-armaments/files/8982223) |
| Q's artifices and additions | [1.3.2](https://www.curseforge.com/minecraft/mc-mods/qs-arms-addon/files/9831881) |

### Spellbullet

Spellbullet は Compat の実行時依存を引き継ぎ、[Iron's Arms 'n Artifice : Spellbullet 1.0.9](https://www.curseforge.com/minecraft/mc-mods/irons-arms-n-artifice-spellbullet/files/10269764) を追加します。同じ外部 MOD の組み合わせで、Spellbullet 導入前後の挙動を比較できます。

## Gradle タスク

| タスク | 用途 |
| --- | --- |
| `build` | ビルド、文字コード検査、配布 JAR の生成 |
| `runClient` / `runClientIrons` | 標準／Jewelry 付きクライアントの手動確認。作業ディレクトリは `run/`、`run-irons/` |
| `runClientCompat` | 外部 MOD と同時使用するクライアントの手動確認。作業ディレクトリは `run-compat/` |
| `runClientSpellbullet` | Compat に Spellbullet を追加したクライアントの手動確認。作業ディレクトリは `run-spellbullet/` |
| `runGameTestServer` / `runGameTestServerIrons` | 標準／Jewelry 付きのサーバー検証。作業ディレクトリは `build/gametest/base/`、`build/gametest/irons/` |
| `runGameTestServerCompat` | 外部 MOD を含む構成のサーバー検証。作業ディレクトリは `build/gametest/compat/` |
| `runGameTestServerSpellbullet` | Compat に Spellbullet を追加した構成のサーバー検証。作業ディレクトリは `build/gametest/spellbullet/` |
| `runServer` | 標準構成の専用サーバー起動 |
| `runData` | Jewelry と Atlas API を含む Irons 構成でデータ生成。銃織りのルーンの素材定義には Jewelry の Codec を使う |
| `neoForgeIdeSync` | IDE 実行構成の生成。Gradle 設定を変えたら IDEA でプロジェクトを再読み込みする |
| `checkTextEncodingHygiene` | UTF-8、BOM、明らかな文字化けの単独検査 |

GameTest は構成ごとに専用 world を初期化し、ログを作業ディレクトリの `logs/` に出力します。クライアントの表示や操作は対応するクライアント構成で確認します。

Irons 構成の Jewelry 1.21.1-2.0.2 は、サーバー起動時に同梱のテスト用 loot table `irons_jewelry:generate_jewelry_test_materials` の読み込みエラーを出します。開発用 MOD のロードを確認する GameTest はその後に実行されます。
