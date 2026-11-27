---
name: text-encoding-hygiene
description: 日本語の文書、翻訳、コメントやスキルを編集する場合と、UTF-8 の文字化けや BOM を調査するときに使う。
---

# Text Encoding Hygiene

- Windows PowerShell 5.1 で日本語を読むときは `[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)` と `Get-Content -Encoding UTF8` を使う。
- 表示が崩れたら UTF-8 指定で読み直し、表示とファイルの問題を区別する。書き込みは UTF-8 BOM なしを維持する。PowerShell で書く必要がある場合は `[System.IO.File]::WriteAllText($path, $text, [System.Text.UTF8Encoding]::new($false))` を使う。
- `./gradlew.bat checkTextEncodingHygiene` で検査し、差分で日本語の削除や意図しない変更を確認する。通常の `build` でも検査が動く。
