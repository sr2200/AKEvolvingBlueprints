# AK Evolving Blueprints

選んで育てる、建物の設計図の Mod（Mod ID：`ak_blueprints`）

> **ベータ版（0.x）**。仕様の正本は [要件](Docs/requirements.md)・[設計](Docs/design.md)・[作業](Docs/tasks.md)。

[![build](https://github.com/sr2200/AKEvolvingBlueprints/actions/workflows/build.yml/badge.svg)](https://github.com/sr2200/AKEvolvingBlueprints/actions/workflows/build.yml)

- ダウンロード：[Releases](https://github.com/sr2200/AKEvolvingBlueprints/releases)
- 不具合の報告・要望：[Issues](https://github.com/sr2200/AKEvolvingBlueprints/issues)

## 版

- 最新は 0.1.0（2026-12-05。最初の公開）。公開した版は [Releases](https://github.com/sr2200/AKEvolvingBlueprints/releases)、変わったことは [更新内容](Docs/release/CHANGES.md)
- 版は `1.2.0+26.3` の形（大.中.小 + Minecraft の版）。小は直しだけ、中は機能を足した・変えた、大はワールドや設定の形が変わる

## 動く環境

| 種別 | 版 |
| --- | --- |
| Minecraft Java Edition | 26.3 |
| Fabric Loader | 0.20.1 以上 |
| Fabric API | 0.167.0+26.3 以上 |
| Java | 25 以上 |
| Mod Menu・YACL | 任意（設定画面用。両方入っていると Mod Menu の「設定」から開ける） |
| Litematica | 任意（書き出した `.litematic` を読み込める。書き出すだけなら要らない） |

## できること

設計図の机に、家の案がいくつも立体で並ぶ。気に入った案を選ぶと、それを少しずつ変えた案が次に出る。選ぶたびに、自分好みの家に育つ。できた家は設計図にして、半透明の手引きを見ながらサバイバルで建てられる。

![設計図の机](Docs/release/Screenshot/auto/desk.png)

- **机で育てる**：案（既定 6つ）を立体で見比べる。1つ選ぶと変えた案、2つ選ぶと掛け合わせた案が出る。変わり方は3段。形・屋根・窓と扉・材料・飾りのまとまりごとに「止める」で残せる。「どれもいや」「戻る」「最初へ」。案ごとに、親から何が変わったか（「屋根が切妻から寄棟になった」など）が出る
- **種類と材料**：小屋と塔。材料は机を置いた土地（9つ）に合った組から始まる。屋根は切妻・寄棟・入母屋・マンサード・のこぎり屋根・反り屋根・ドームなど。古び具合（苔むした・ひび割れた石）、窓台や軒の下の飾りも案に出る
- **設計図にする**：紙1枚で設計図に。名前を付けられる。設計図＋紙で写し。設計図を机に入れると、親にして育てられる
- **建てる**：設計図を持つと、建てる場所に半透明の家が出る（向きは空中で使うか、しゃがんでホイール）。地面を右クリックで建築の印。置いていない所は半透明、違う所は赤。印の画面で要る材料と残りの数。全部置くと完成。クリエイティブでは一度に建てられる
- **見本の設計図**：村の家などの宝箱から、ときどき見つかる（6種類）
- **設計図帳**：作った・建てた設計図の一覧。お気に入りは紙なしで何度でも設計図にできる
- **Litematica に書き出す**：設計図を `.litematic` にする（Litematica は無くても書き出せる）
- **進捗**（6つ）・**データパック**（種類・材料の組・飾り・見本）

### 遊び方

1. 作業台で設計図の机を作る（本 1・製図台 1・板材 3）
2. 机を置いて右クリック。好きな案を選んで「次の世代へ」をくり返す
3. 気に入ったら名前を入れて「設計図にする」（紙 1枚）
4. 設計図を持って地面を見て、右クリックで建築の印を立てる
5. 半透明の所にブロックを置いていく。全部合うと完成

コマンド：`/ak_blueprints book`（設計図帳）、`/ak_blueprints give|build|check`（権限 2）、`/ak_blueprints_client export`（書き出し）。

## 設定

`config/ak_blueprints.json`（Mod Menu と YACL が入っていれば、ゲームの中の設定画面からも変えられる）。

| 項目 | 既定 | 説明 |
| --- | --- | --- |
| `candidate_count` | `6` | 1つの世代の案の数（4・6・9） |
| `wild_candidate_chance` | `0.1` | 次の案のうち1つが野生の案になる確率（0〜1。0 で出ない） |
| `min_difference` | `2` | 案どうしの違いの最小（値の違う遺伝子の数。0〜10） |
| `min_visible_difference` | `3` | 案どうしの見た目の違いの最小（組み立てた時に違うブロックの割合 %。0〜30。0 で比べない） |
| `history_limit` | `50` | 机が覚える世代の数（「戻る」「最初へ」。0〜200） |
| `max_width`・`max_depth` | `15` | 机で選べる敷地の幅・奥行きの最大（5〜48。種類ごとの上と小さい方） |
| `max_height` | `30` | 机で選べる敷地の高さの最大（8〜96。同上） |
| `paper_cost` | `1` | 設計図にする時の紙の数（0〜16） |
| `completion_ratio` | `1.0` | 完成とする、合っているブロックの割合（0.5〜1） |
| `keep_marker_after_complete` | `false` | 完成した後も建築の印を残す |
| `allow_instant_build` | `false` | サバイバルでも「一度に建てる」を使える（材料は使う） |
| `favorite_limit` | `30` | 設計図帳のお気に入りの数（0〜200。0 で使わない） |
| `sample_loot_chance` | `0.15` | 宝箱に見本の設計図が入る確率（0〜1。0 で入らない） |
| `ghost_opacity` | `0.5` | 半透明の形の濃さ（0.1〜1。自分の画面だけ） |
| `ghost_distance` | `48` | 印のまわりの半透明を出す距離（8〜128。自分の画面だけ） |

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
