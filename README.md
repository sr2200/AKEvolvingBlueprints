# AK Evolving Blueprints

選んで育てる、建物の設計図の Mod（Mod ID：`ak_blueprints`）

> **開発中**。仕様の正本は [要件](Docs/requirements.md)・[設計](Docs/design.md)・[作業](Docs/tasks.md)。

[![build](https://github.com/sr2200/AKEvolvingBlueprints/actions/workflows/build.yml/badge.svg)](https://github.com/sr2200/AKEvolvingBlueprints/actions/workflows/build.yml)

- ダウンロード：[Releases](https://github.com/sr2200/AKEvolvingBlueprints/releases)
- 不具合の報告・要望：[Issues](https://github.com/sr2200/AKEvolvingBlueprints/issues)

## 版

- まだ公開していない。公開した版は [Releases](https://github.com/sr2200/AKEvolvingBlueprints/releases)、変わったことは [更新内容](Docs/release/CHANGES.md)
- 版は `1.2.0+26.3` の形（大.中.小 + Minecraft の版）。小は直しだけ、中は機能を足した・変えた、大はワールドや設定の形が変わる

## 動く環境

| 種別 | 版 |
| --- | --- |
| Minecraft Java Edition | 26.3 |
| Fabric Loader | 0.20.1 以上 |
| Fabric API | 0.167.0+26.3 以上 |
| Java | 25 以上 |
| Mod Menu・YACL | 任意（設定画面用。両方入っていると Mod Menu の「設定」から開ける） |

## できること

TODO：遊び方を書く。

## 設定

`config/ak_blueprints.json`（Mod Menu と YACL が入っていれば、ゲームの中の設定画面からも変えられる）。

| 項目 | 既定 | 説明 |
| --- | --- | --- |
| `example_enabled` | `true` | TODO：見本の項目。本物に置きかえる |
| `example_value` | `10` | TODO：見本の項目（0〜100） |

## 開発

Gradle プロジェクトは `Source/EvolvingBlueprints/` にある。

```text
build.bat            # ビルド（版は上げない。開発中の版 0.2.1-dev.3+26.3 の形が自動で付く）
release.bat minor    # 公開用のビルド（patch / minor / major で版を上げ、build\distributions に配布用の zip も作る。最後にスクリーンショットも撮る）
shots.bat            # 投稿ページのスクリーンショット（Docs\release\Screenshot\auto）
gradlew runClient    # 開発用のクライアント
gradlew test         # 単体テスト
build.bat gametest   # ビルドとサーバーのゲーム内自動テスト
gradlew runClientGameTest   # クライアントのゲーム内自動テスト（ゲームの窓が開く）
```

## ライセンス

[LGPL-2.1](LICENSE)
