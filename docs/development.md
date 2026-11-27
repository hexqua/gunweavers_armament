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
- Jewelry はコンパイル時に参照でき、Irons 構成の実行時に Atlas API と一緒に追加されます。
- 依存を更新したら、標準・Irons 両構成の直接依存、推移依存、同梱 MOD の NeoForge 要件を確認し、最も高い下限を `neo_version` に設定します。現在の下限 `21.1.238` は JEI の要求です。

## Gradle タスク

| タスク | 用途 |
| --- | --- |
| `build` | ビルド、文字コード検査、配布 JAR の生成 |
| `runClient` / `runClientIrons` | 標準／Jewelry 付きクライアントの手動確認。作業ディレクトリは `run/`、`run-irons/` |
| `runGameTestServer` / `runGameTestServerIrons` | 標準／Jewelry 付きのサーバー検証。作業ディレクトリは `build/gametest/base/`、`build/gametest/irons/` |
| `runServer` / `runData` | 標準構成の専用サーバー起動／データ生成 |
| `neoForgeIdeSync` | IDE 実行構成の生成。Gradle 設定を変えたら IDEA でプロジェクトを再読み込みする |
| `checkTextEncodingHygiene` | UTF-8、BOM、明らかな文字化けの単独検査 |

GameTest は構成ごとに専用 world を初期化し、ログを作業ディレクトリの `logs/` に出力します。クライアントの表示や操作は対応するクライアント構成で確認します。

Irons 構成の Jewelry 1.21.1-2.0.2 は、サーバー起動時に同梱のテスト用 loot table `irons_jewelry:generate_jewelry_test_materials` の読み込みエラーを出します。開発用 MOD のロードを確認する GameTest はその後に実行されます。
