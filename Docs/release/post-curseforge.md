# 投稿ページの下書き（CurseForge）

CurseForge（https://www.curseforge.com/minecraft）に出す時の下書き。英語と日本語の両方で書く（英語が上）。
内容は [post-draft.md](post-draft.md)（クラフターズコロニー）・`Source/EvolvingBlueprints/src/dist/README.txt`・README.md と食い違わないようにする。英語は Claude に訳してもらう。
説明は [post-modrinth.md](post-modrinth.md) とほぼ同じ。片方を直したら、もう片方も合わせる。

## プロジェクトの設定（最初に1回）

| 項目 | 内容 |
| --- | --- |
| Project name | AK Evolving Blueprints |
| Summary（一覧に出る1文） | Evolve building blueprints by picking the designs you like. |
| Main category・Categories | TODO（例 Miscellaneous・Utility & QoL など） |
| License | GNU Lesser General Public License version 2.1（LGPL-2.1） |
| Logo | `Source/EvolvingBlueprints/src/main/resources/assets/ak_blueprints/icon.png` |
| Images | `Screenshot/auto/` の画像（`shots.bat` が撮る） |
| Source・Issues | https://github.com/sr2200/AKEvolvingBlueprints ・ https://github.com/sr2200/AKEvolvingBlueprints/issues |
| Description の書き方 | Markdown を選ぶ |

## 版を出す時（Upload file）

| 項目 | 内容 |
| --- | --- |
| File | `build/libs/ak_blueprints-<版>+26.4.1.jar`（zip ではなく jar。`-sources.jar` ではない方） |
| Display name | `AK Evolving Blueprints <版>+26.4.1` |
| Release type | 0.x は Beta、1.0.0 から Release |
| Game version | 26.4.1 |
| Modloader | Fabric |
| Java version | Java 25 |
| Environment | Client・Server（両方） |
| Related projects | Fabric API（Required dependency）・Mod Menu（Optional dependency）・YACL（Optional dependency）・Litematica（Optional dependency） |
| Changelog | `CHANGES-short.md` のその版の所。英語の訳を上に、日本語を下に置く（Markdown を選ぶ） |

- 出したファイルは CurseForge の審査があり、公開まで少しかかる

## 説明欄（Description）

下の線から後ろを、そのまま説明欄に貼る（書き方は Markdown）。

<!-- ↓ ここから下を貼る ↓ -->

Evolve building blueprints by picking the designs you like.

## Features

- TODO

## Configuration

Settings are saved in `config/ak_blueprints.json`. With Mod Menu and YACL installed, you can change them from the "Config" button in the mod list.

| Option | Default | Description |
| --- | --- | --- |
| TODO | | |

## Requirements

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 or later
- Fabric API (required)
- Java 25 or later
- Mod Menu and YACL (optional, for the in-game config screen)
- Litematica (optional, to load the exported `.litematic` files. Not needed just to export)
- Singleplayer and multiplayer (install on both the server and the client)

Please back up your world before installing.

## Links

- Source: https://github.com/sr2200/AKEvolvingBlueprints
- Bug reports and requests: https://github.com/sr2200/AKEvolvingBlueprints/issues

## License

LGPL-2.1-only

---

## 日本語

選んで育てる、建物の設計図の Mod

### できること

- TODO

### 設定

設定ファイルは `config/ak_blueprints.json`。Mod Menu と YACL を入れていれば、Mod 一覧の「設定」ボタンから変えられます。

| 項目 | 既定 | 説明 |
| --- | --- | --- |
| TODO | | |

### 動く環境

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 以上
- Fabric API（必須）
- Java 25 以上
- Mod Menu・YACL（任意。ゲーム内の設定画面）
- Litematica（任意。書き出した `.litematic` を読み込める。書き出すだけなら要らない）
- シングルプレイ・マルチプレイ（サーバーとクライアントの両方に入れてください）

入れる前に、ワールドのバックアップを取ってください。不具合・要望は GitHub の Issues へどうぞ（日本語で大丈夫です）。
