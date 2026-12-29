# 投稿ページの下書き（GitHub Releases）

GitHub Releases の説明の、版ごとに変わらない所。英語と日本語の両方で書く（英語が上）。
タグ `v<版>` を push すると、`.github/workflows/release.yml` が説明を次の順に作る（手で貼らなくてよい）：

1. `CHANGES.md` のその版の所（変わったこと）
2. このファイルの「ここから下」の所（動く環境・入れ方）

- `<版>` は release.yml が本当の版に置きかえる
- 内容は [post-modrinth.md](post-modrinth.md)・`Source/EvolvingBlueprints/src/dist/README.txt` と食い違わないようにする。英語は Claude に訳してもらう
- 出した後に直す時は `gh release edit v<版> --notes-file <ファイル>`

<!-- ↓ ここから下を貼る ↓ -->

---

## Download

`AKEvolvingBlueprints-<版>+26.4.1.zip` contains the mod (`ak_blueprints-<版>+26.4.1.jar`), a Japanese guide (README.txt) and LICENSE. You can also download the jar by itself.

## Requirements

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 or later
- Fabric API (required)
- Java 25 or later
- Mod Menu and YACL (optional, for the in-game config screen)
- Litematica (optional, to load the exported `.litematic` files. Not needed just to export)
- Install on both the server and the client

## Install

1. Install Fabric Loader for Minecraft 26.4.1
2. Put Fabric API and `ak_blueprints-<版>+26.4.1.jar` into the `mods` folder (remove older `ak_blueprints-*.jar` first)
3. (Optional) Put Mod Menu and YACL into the `mods` folder

Please back up your world before installing.

---

## ダウンロード

`AKEvolvingBlueprints-<版>+26.4.1.zip` に、Mod 本体（`ak_blueprints-<版>+26.4.1.jar`）・説明書（README.txt）・LICENSE が入っています。jar だけでもダウンロードできます。

## 動く環境

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 以上
- Fabric API（必須）
- Java 25 以上
- Mod Menu・YACL（任意。ゲーム内の設定画面）
- Litematica（任意。書き出した `.litematic` を読み込める。書き出すだけなら要らない）
- サーバーとクライアントの両方に入れてください

## 入れ方

1. Minecraft 26.4.1 の Fabric Loader を入れる
2. Fabric API と `ak_blueprints-<版>+26.4.1.jar` を `mods` フォルダに入れる（古い `ak_blueprints-*.jar` は先に消す）
3. （任意）Mod Menu と YACL を `mods` フォルダに入れる

入れる前に、ワールドのバックアップを取ってください。
