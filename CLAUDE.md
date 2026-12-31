# CLAUDE.md

AK Evolving Blueprints（Mod ID: `ak_blueprints`）の開発ガイド。仕様の正本は `Docs/` の設計書3つ（[要件](Docs/requirements.md)・[設計](Docs/design.md)・[作業](Docs/tasks.md)）。仕様を変えるときは、先に設計書を更新する。

## 基本ルール

- **ユーザーへの返答は必ず日本語で書く**（ユーザーは英語が読めない）。
- 設計書も日本語で書く。文体は常体（「〜する」「〜にする」）、短い文、表を多用。むずかしい漢語やカタカナ語より、やさしい言い方を選ぶ。
- 未決定事項・作業は `TODO.todo`（VS Code 拡張 Todo+ の形式）に残す。終わったものは `✔` にし、`@done(YY-MM-DD HH:mm)` を付ける。
- 仕様で迷ったら [Docs/requirements.md](Docs/requirements.md) の「未決事項・確かめること」を見る。そこに無ければユーザーに確認する。
- **コミットメッセージは日本語で書く**（1行目は短い要約、必要なら1行空けて箇条書き）。コミットはユーザーに言われた時だけ。push もユーザーに確かめてからにする。

## プロジェクト概要

選んで育てる、建物の設計図の Mod

- Minecraft Java Edition 26.4.1 / Fabric Loader 0.20.1 以上 / Fabric API 0.170.1+26.4.1 / Java 25
- Gradle は JDK 25 で動かす。JDK の場所はリポジトリではなく、ユーザーの `~/.gradle/gradle.properties` の `org.gradle.java.home` に書く（PC ごとに違うため。2026-12-17 に `gradle.properties` から移した）
- Mod ID：`ak_blueprints`、パッケージ：`com.akf.blueprints`、Maven グループ：`com.akf`
- 作成日：2026-12-04（テンプレート `../_ModTemplate` の 26.3 版から作成）

## 現在の状態

- **作っている途中**。2026-12-04 に設計書3つの最初の版を書いた（`../NextMod案/案１５.md` から）。同日に段階1（表示の確かめ、design.md 1.5）、段階2（組み立て、`core/`。design.md 2.3・2.4）、段階3（進化、`core/`。design.md 2.2）、段階4（データとブロックへの置き換え。design.md 2.5・6.1・7章）、段階5（設計図の机。design.md 2.6・4.1・4.4）を終えた。2026-12-05 に段階0の残り（設定・アイコン）、段階6（建てる）、段階7（見本・設計図帳・進捗）、段階8（Litematica に書き出す）を終えた。同日に ideas.md の I23・I25・I3・I11 を R34〜R37 にした（requirements.md 3.6）。同日、遊んで気になった所から R38〜R42（案の数・見た目の違い・材料）を決めて作った（design.md 2.14、tasks.md 段階9b）。同日に段階9（しゃがんでホイール、R34）を終え、**0.1.0 を公開した**（GitHub Releases・クラフターズコロニー。リポジトリも公開にした）。同日に建築のコツから ideas.md に I32〜I42 を足し、そのうち I40・I35・I34・I41・I33・I39 を R43〜R48 にして段階10 に入れた（design.md 2.15）。同日に段階10（R35〜R37・R43〜R48）を作った（PR #8。ゲームの中での見た目の確かめが残る）。0.2.0 にするのはもう少し後にした。同日に ideas.md の I1・I2・I5 を R49〜R52 にし、段階11（種類を 12 足す・小屋に付ける物）の設計を書いた（design.md 2.16。噴水・水車小屋も足した）。同日に段階11a（種類を増やす土台）と段階11b（小さな建物6つ：井戸・あずまや・街灯・物見やぐら・屋台・噴水）、段階11c（大きな建物6つ：納屋・灯台・風車・水車小屋・橋・門）を作った。同日に段階11d（小屋に付ける物：横に塔・庭の角に小さな建物。小屋と塔などの掛け合わせ）を作った（ブランチ `feature/stage11a-kinds`。机で見て範囲を直すのと、Q33・Q35 を決めるのが残る。次は 11e 仕上げ）。同日、ユーザーが ideas.md の I4・I12・I17・I29・I32・I43〜I48（I38 も）を 0.2.0 の前に足すと決め、R53〜R63 にして段階12（平面の形・壁の奥行き・様式 17・色 13・旗の模様・案の比較・種類を 31 足す・村の区画図）の設計を書いた（requirements.md 3.9、design.md 2.17。Q36〜Q47 が未決）。段階11 も 0.2.0 に入れる（Q30）。0.2.0 は段階12 まで終えてから出す。2026-12-06 に段階12 を作り終えた。同日、ユーザーが遊んで気になった所から R64〜R73 を決め、段階13（次の世代の割り振り・種類を変えた時に止めるを外す・「色・屋根」の小窓・比べる表示の「戻る」・設計図帳・印の画面の濃さ）を作った（requirements.md 3.10、design.md 2.18。R73 の見た目の見直しと Q48〜Q53 が未決）。段階13 は 0.2.0 に入れ、R73 は 0.3.0 にすると決めた。村の区画図は想定と違ったので取りやめ予定にし、種類のデータの `hidden` で机の一覧に出さないようにした（README などからも外した。代わりの案は ideas.md の I52、コードは I52 の形を決めてから消す）。季節・遺跡・材料の種類は ideas.md の I49〜I51。同日、**0.2.0 を公開した**（PR #9 をマージ、タグ `v0.2.0` で GitHub Releases。クラフターズコロニーにも出した。tasks.md「0.2.0 の公開」）。Modrinth・CurseForge にはまだ出さない（下書きも書かない）。2026-12-07 に R74（設計図帳の「建てた設計図」を手で載せる）を決めて作った（段階14、design.md 2.19。0.3.0 に入れる）。同日、ユーザーが遊んで気になった所（種類が似て見える・世代で変わらない・好みに近づかない）から R75〜R80（らしさ・テーマの枠・効き目・評価 −2〜+2・好みの記録・どれも嫌）を決め、段階15 の設計を書いた（requirements.md 3.12、design.md 2.20。Q54〜Q63 は同じ日に決めた）。同日、予定を変えて段階15 を 26.3 で先に作った（ブランチ `feature/stage15-preference`。15a は小屋と現代の家のらしさだけ。ほかの種類のらしさ・現代の家の屋上の手すり・ゲームの中で遊んでの確かめが残る）。2026-12-09 に段階16（26.4 に上げる）をブランチ `feature/mc26.4`（`feature/stage15-preference` から作った）で作った。ビルドとゲーム内テストは通った。ゲームの中での確かめと、Litematica の 26.4 版が出てからの `-Plitematica` のテストが残る。2026-12-11 に ideas.md の I59・I60 を R82・R83 にし、段階18（出っ張るドーマー・洋風のガゼボ）を作った（design.md 2.22。ゲームの中での見た目の確かめが残る）。**次は 0.3.0 の公開**（tasks.md の段階16・段階18・「0.3.0 の公開」）。2026-12-18 に、Litematica の設計図を取り込んで近い遺伝子を探し、そこから育てる R108〜R110 を決め、段階25 の設計を書いた（design.md 2.29。Q75〜Q79 が未決）。形や飾りを部品として取り込む案は ideas.md の I82（機械学習はむずかしいので部品にした）。2026-12-20 に ideas.md の I15・I24・I37・I52 を R119〜R122 にし、段階28（暗い床に明かり・改築・世界に生える家・道の印と村づくり）をブランチ `feature/stage28-village` で作った（design.md 2.33・2.34。Q86〜Q93 は【案】。ゲームの中での確かめと、区画図（R55）のコードを消すのが残る）

## ディレクトリ構成

| パス | 内容 |
| --- | --- |
| [Docs/requirements.md](Docs/requirements.md) | 要件（目的、遊びの流れ、要件 R1〜、用語、未決事項・確かめること） |
| [Docs/design.md](Docs/design.md) | 設計（仕組み、追加するもの、画面、設定、データ、連携、テスト T1〜） |
| [Docs/tasks.md](Docs/tasks.md) | 作業（実装の進め方：段階ごとの作業と、終わった版） |
| [Docs/ideas.md](Docs/ideas.md) | 0.1.0 の後に足す機能の案（I1〜。2章が未決の案、3章が決めた案の表、4・5章がくわしい中身。決めたら requirements.md の R34〜 に移す） |
| `Docs/release/` | 変更履歴（`CHANGES.md`・短い版 `CHANGES-short.md`）、投稿ページの下書き（クラフターズコロニー `post-draft.md`・Modrinth `post-modrinth.md`・CurseForge `post-curseforge.md`・GitHub Releases `post-github.md`）とスクリーンショット |
| `Source/EvolvingBlueprints/` | Gradle プロジェクト（Fabric Loom。`src/main`・`src/client`・`src/test`（単体テスト）・`src/gametest`（ゲーム内の自動テスト、テスト用 Mod `ak_blueprints_test`）・`src/dist`（配布用 zip に入れる説明書）） |
| `TODO.todo` | 決めること・作業（Todo+ の形式） |
| `.github/` | GitHub の設定（CI・リリース・Issue と PR の書式。下の「GitHub」） |

## コマンド（`Source/EvolvingBlueprints/` で実行）

| コマンド | 内容 |
| --- | --- |
| `build.bat` | 普段のビルド。`gradlew build`（単体テスト＋jar）を実行する。版は上げない（開発中の版が自動で付く。下の「版の付け方」）。`build.bat gametest` ならサーバーのゲーム内自動テストも動かす |
| `release.bat patch` / `minor` / `major` | 公開用。版を上げ（下の「版の付け方」）、`CHANGES.md` の「未リリース」を版と日付にし、jar と配布用の zip（`build/distributions/AKEvolvingBlueprints-<版>+26.4.1.zip`：jar・`src/dist/README.txt`（`@VERSION@` を版に置きかえる）・LICENSE）を作り、最後に `shots.bat` を動かす。`release.bat nobump` は版を上げずに作り直す。**ユーザーに確認してから実行する** |
| `shots.bat` | 投稿ページのスクリーンショットを撮る（ゲームの窓が数分開く。操作しない）。`src/gametest` の `PostScreenshots` が撮り、`Docs/release/Screenshot/auto/` に置く |
| `pwsh -File tools/thumbnail/thumbnail.ps1` | 投稿ページのサムネイル（`Docs/release/Screenshot/thumbnail.png`、1280×720）を、`shots.bat` が撮った絵から作る。版の数字は入れない（版ごとに作り直さなくてよい）。見本の家や机の画面が変わった時だけ作り直す |
| `gradlew releaseZip` | 配布用の zip だけ作る（開発中の版。公開する時は `release.bat`） |
| `gradlew test` | 単体テストだけ |
| `gradlew runClient` / `runServer` | 開発用のクライアント／サーバー |
| `gradlew runGameTest` | サーバーのゲーム内自動テスト（画面なし） |
| `gradlew runClientGameTest` | クライアントのゲーム内自動テスト（ゲームの窓が開く。操作しない）。スクリーンショットは `build/run/clientGameTest/screenshots` |
| `gradlew runClientGameTestMinimal` | Mod Menu・YACL を外したクライアントで同じテスト（無くても起動するかの確認） |
| `gradlew runClientGameTest -Plitematica` | Litematica と MaLiLib を入れて同じテスト。書き出したファイルを Litematica 自身で読んで確かめる（T19）。`runClient -Plitematica` なら Litematica 入りで遊べる。ネットから取るので `--offline` は付けない（一度取れば付けてよい） |
| `gradlew runClient -PtradeExpansion` | AK Trade Expansion 本体も入れて遊ぶ（連携、design.md 8.1）。ゲーム内テストにも付けられる。先に Trade Expansion で `gradlew publishToMavenLocal` をしておく |
| `gradlew compileJava compileClientJava compileGametestJava` | コンパイルだけ確かめる |

- Git Bash から .bat を実行するときは、フルパスで `cmd` に渡す。例：`cmd //c "$(cygpath -w "$PWD/build.bat") --offline -q"`。
- .bat ファイルは CRLF で保存する（`.gitattributes` で指定済み）。
- OneDrive の同期フォルダで `Failed to clean up stale outputs` が出たら `build` フォルダを消して再実行する。

## 版の付け方

版は `大.中.小+Minecraft の版`（例 `1.3.0+26.4.1`）。`+` から後ろは版の比べ方に使われない（Fabric の決まり）。

| 上げる所 | 上げる時 | 例 | コマンド |
| --- | --- | --- | --- |
| 小 | 不具合を直しただけ | 1.2.0 → 1.2.1 | `release.bat patch` |
| 中 | 機能を足した・変えた。今のワールドと設定はそのまま使える | 1.2.1 → 1.3.0 | `release.bat minor` |
| 大 | ワールドのアイテム・ブロック・保存データが壊れる。設定やデータパックの形が変わる。連携先から見える API が変わる | 1.3.0 → 2.0.0 | `release.bat major` |

- `0.x` はベータ版。`1.0.0` にするかはユーザーが決める。めやすは次の4つがそろった時（案。2026-12-04 に書いた）：
  1. requirements.md の要件（R1〜）がすべて作り終わり、「未決事項」に遊び方を変えるものが残っていない
  2. 設定の項目名・保存データ（SavedData）・データパックの形を、もう変えないと決めた（変えると 2.0.0 になる）
  3. 最後の公開から 2週間以上、遊ぶ人から大きな不具合（落ちる・ワールドが壊れる）の報告がない
  4. ゲーム内テスト（`runGameTest`・`runClientGameTest`・`runClientGameTestMinimal`）が全部通る
- `gradle.properties` の `version` は **最後に公開した版**（まだなら `0.0.0`）。変えるのは `release.bat`（`tools/version/bump.ps1`）だけ。手で書きかえない
- 開発中のビルドは、`build.gradle` が自動で `<次の小の版>-dev.<最後の公開からのコミット数>+26.4.1` にする（例：0.2.0 の後に 3回コミット → `0.2.1-dev.3+26.4.1`）。ファイルは変わらない。`-dev` の付いた版は、付かない版より古いと比べられる
- コミット数はタグ `v<版>` から数える。タグが無い時は、全部のコミット数になる（git が無い時は `dev.0`）。そのため：
  - GitHub を使わない Mod でも、公開したら `git tag v<版>` を付ける（push しなくてよい）
  - `release.bat` で版を上げてからタグを付けるまでの間のビルドは、全部のコミット数になる（例 `0.2.1-dev.57`）。動きに害はない。タグを付ければ元に戻る
- 公開用のビルドは `-Prelease` を付ける（`release.bat` と GitHub の `release` が付ける）。付けると `version` のまま（`0.3.0+26.4.1`）
- 遊ぶ人に見える変更は、その時に `Docs/release/CHANGES.md` と `CHANGES-short.md` の「未リリース」に書きためる。公開の時、`release.bat` がこの見出しを版と日付にする。GitHub Releases の説明にはその版の所が使われる

## TODO.todo の更新

2026-12-31 に決めた（AK Trade Expansion で、古い記録と新しい記録が食いちがったり、置き場所をまちがえたりしたため。全部の Mod で同じ。正本は `../_ModTemplate/template/CLAUDE.md`）。

- **確かめる項目の置き場所は「残っている確かめ方」で決める**（項目の名前や、もともとあった場所では決めない）。項目が多くなったら、次のまとまりに分ける（少ないうちは分けなくてよい）：
  - 記録で判定：ログと保存データの数値で決まる。「数値を見て判定できる」（もう決められる）と「データ不足で判定できない」に分ける。後ろの方には「足りないもの」（何の記録が、あとどれだけ要るか）を必ず書く
  - 画像で判定：画像だけで決まるもの。動き・重さ・音・数値のつり合いは入れない
  - 動かして判定：ゲームを動かして Claude が確かめる。感想待ち：ユーザーの好みで決まる。1人ではできない：2人か別のサーバーが要る
- 確かめ方が2つ以上残る項目は、項目を分ける。1つだけ残ったら、その場所へ移す
- 一部が済んだら、題名から済んだ部分を消して「→ 済み：」に短く書く。題名には残っていることだけを書く。タグ（`@画像`・`@感想` など）も済んだら外す
- 記録の行（→）は書き足さず、今の結論に**書きかえる**（前の数値や「まだ0回」を残さない）。判定した日か版を書く
- 「集計がまだ無い」「まだ使っていない」と書く前に、ログと今ある集計を確かめる
- ユーザーが決めたことは、日付と一緒に「決めたこと」と書き、同じ問いを残さない。問題を見つけて直すか決まっていない時は、次にすることとして書く
- 終わった項目は `✔` と `@done` を付けて、すぐ `Archive` の先頭へ移す。PR をマージしたら、項目の中の「マージした後に」やブランチ名も直す
- 更新したら、同じ機能の名前で `TODO.todo` を検索し、ほかの項目と食いちがっていないかを見る

## GitHub

- リポジトリ：<https://github.com/sr2200/AKEvolvingBlueprints>（2026-12-04 に非公開で作った）。最初のリリースまでは非公開にしていた。2026-12-05 の 0.1.0 で公開（public）にした。既定のブランチは `main`。GitHub の操作は `gh`（GitHub CLI）で行う
- `.github/` に置いてあるもの：

  | ファイル | 内容 |
  | --- | --- |
  | `workflows/build.yml` | CI。`main` への push と PR ごとに `gradlew build runGameTest`（単体テスト・jar・サーバーのゲーム内テスト）を動かし、jar を 14日残す。`*.md`・`*.todo`・`Docs/` だけの変更では動かない |
  | `workflows/release.yml` | タグ `v<版>` を push すると、ビルドとテストをして GitHub Releases を作り、配布用の zip と jar を付ける。タグと `gradle.properties` の版が違うと止まる |
  | `ISSUE_TEMPLATE/` | 不具合の報告・要望の書式（日本語と英語） |
  | `pull_request_template.md` | PR の書式（確かめたことの表） |
  | `dependabot.yml` | GitHub Actions の版を月に1回見て PR を作る。Gradle の依存は見ない（Minecraft の版に縛られるため。手で上げる） |

- CI で動かないもの：クライアントのゲーム内テスト（窓が開く）と `shots.bat`。画面・設定画面・連携を変えた時は、手元で `gradlew runClientGameTest runClientGameTestMinimal` を動かす

### 作業の流れ

| 場面 | すること |
| --- | --- |
| 小さな直し（文書・1か所の直し） | `main` に直接コミットして push してよい（ユーザーに確かめてから） |
| 機能の追加・大きな直し | 始める前に `main` からブランチ（例：`feature/r3-config`・`fix/crash-on-join`）を作り、そこにコミットする（`main` には直接コミットしない）。できたら push して PR にし、CI が ✔ になってからマージする。PR の本文は日本語で、`pull_request_template.md` の表を埋める |
| Issue を直す | コミットか PR の本文に `Closes #<番号>` と書く（マージした時に Issue が閉じる） |
| CI が ✖ | `gh run view --log-failed` で失敗したところを見る。テストの結果は Actions の `test-reports` に残る |

- Minecraft の版ごとのブランチ（2026-12-30）：`main` は 26.4.1。26.4 向けの直しは `mc-26.4`（26.4.1 に上げる直前の `main`）で行い、両方に要る直しは `main` でコミットしてから `git cherry-pick` で `mc-26.4` に写す（`main` を `mc-26.4` にマージしない）。`mc-26.4` でビルドすると `my_mods` の jar が 26.4 用に入れ替わる（`-PnoCopyMyMods` で止められる）
- 作業を始める時は今のブランチを確かめる（`git branch --show-current`）。続きの作業は、`TODO.todo` やブランチ名を見て、そのブランチで行う
- ブランチの push・PR を作ること・PR のマージ・ブランチの削除・Issue を閉じることは、ユーザーに言われた時だけ行う
- 公開（`release.bat`・タグ `v<版>`）は、PR をマージした後の `main` で行う
- Claude Code の `/ship`（コミット・push・PR 作り・CI の見張り）を使ってもよい。ユーザーが打った時だけ動く

### リリース（公開）

0. **最初のリリースの時だけ**（0.1.0 で済んだ）：リポジトリを公開にする（`gh repo edit sr2200/AKEvolvingBlueprints --visibility public --accept-visibility-change-consequences`。ユーザーに確かめてから）。非公開のままだと、GitHub Releases の zip と jar をほかの人が落とせない。公開すると、それまでのコミットの履歴もすべて見える
1. `CHANGES.md`・`CHANGES-short.md` の「未リリース」に、今回の変更がそろっているか確かめる
2. `release.bat patch` / `minor` / `major` で版を上げ、zip とスクリーンショットを作る（どれにするかと、実行してよいかをユーザーに確かめてから）
3. 変更（`gradle.properties`・`CHANGES*.md`・スクリーンショット）をコミットして `main` に push する
4. タグを付けて push する：`git tag v<版>` → `git push origin v<版>`（例 `v0.2.0`。タグに Minecraft の版は付けない）。**ユーザーに確認してから**
5. Actions の `release` が GitHub Releases を作り、zip と jar を付ける。説明は `CHANGES.md` のその版の所と、`post-github.md` の「ここから下」の所（動く環境・入れ方）。`gh release view v<版>` で確かめる（付いたファイルの名前に `+` が残っているかも見る）
6. 投稿ページには手で出す：クラフターズコロニー（`post-draft.md` の版も直す）・Modrinth（`post-modrinth.md`）・CurseForge（`post-curseforge.md`）。Modrinth と CurseForge には zip ではなく jar を出し、変更履歴は `CHANGES-short.md` のその版の所を英語に訳して日本語と並べる

## 環境

- Loom は難読化なし版向け（プラグイン ID `net.fabricmc.fabric-loom`、1.20-SNAPSHOT）。依存は `implementation` / `compileOnly` / `localRuntime` で書き、`modImplementation` などの `mod*` 系は使わない
- 識別子は `Identifier`（`ResourceLocation` ではない）。作るときは `AkBlueprints.id("名前")`
- Minecraft 26.x は難読化されていない。**名前は Mojang 公式名を使う**（Yarn の名前は使わない）。Mixin の refmap は無い（`-proc:none`）
- 任意の依存：Mod Menu・YACL v3（`compileOnly` と `localRuntime`。jar に同梱しない。`fabric.mod.json` の `suggests`）
- Litematica・MaLiLib は、`-Plitematica` の時だけ `localRuntime` に入る（コンパイルには使わない。書き出しは Litematica のクラスを使わない）
- AK Trade Expansion は、公開 API の jar だけを `compileOnly` で使う（`gradle.properties` の `trade_expansion_version`。手元では Trade Expansion で `gradlew publishToMavenLocal`、CI はその GitHub Release から落とす）。Trade Expansion のクラスを使ってよいのは `compat/trade/TradeIntegration` だけで、`TradeCompat.LOADED` の時だけ読み込む。`-PtradeExpansion` で本体も `localRuntime` に入る

## 実装ルール（詳細は [Docs/design.md](Docs/design.md)）

- **ソースセットの分割**：`src/main` はサーバーとクライアントの共通コード、`src/client` はクライアント専用コード（画面・描画・連携）。`src/main` からクライアントのクラスを参照しない
- **サーバーが正**：遊びの結果はサーバーで決め、クライアントは表示だけにする
- **`core/` は純粋な計算**：Minecraft のクラスを使わない。乱数は外から渡す。単体テストはここに書く
- **`core/shared/` はほかの Mod（案19 育つ迷宮）でも使い回す**：`core/shared/` の外のクラスを使わない。`ak_blueprints` の名前や、建物だけの決まりを入れない（[design.md](Docs/design.md) 1.4、T20）
- YACL のクラスを参照してよいのは `client/config` の中だけ。Mod Menu のクラスも同じ。どちらも無い環境で Mod が起動することを `runClientGameTestMinimal` で確かめる
- 設定（`config/ak_blueprints.json`）は `config/ModConfig`（Gson だけで読み書き。YACL に依存させない）。項目名は snake_case。設定を足す時は：`ModConfig` の項目と `clamp`、`ConfigScreen`、言語ファイル 2つ、README の「設定」、`src/dist/README.txt`、設計書（design.md の「設定」）。見本の項目 `example_enabled`・`example_value` は本物に置きかえる
- SavedData の項目名は snake_case
- Mixin は最小限にする。Fabric API にあるイベントで済むならそちらを使う。足したら `ak_blueprints.mixins.json`（クライアント用は `ak_blueprints.client.mixins.json`）に書く
- 表示する文字列はすべて翻訳キーにし、`en_us.json` と `ja_jp.json` の両方に追加する（`LanguageFilesTest` が両方のキーがそろっているか確かめる）。キーはバニラと同じ形 `<種類>.ak_blueprints.<名前>`（例：`message.ak_blueprints.done`）
- 同梱の説明書 `src/dist/README.txt` は、配布ページの説明（`Docs/release/post-*.md`）・README と食い違わないようにする（遊び方・設定・動作環境を変えたら直す）
- データパックで中身を決められるものは、データパック（`data/ak_blueprints/`）にする
- 既存の作品の再現（名前・キャラクター・絵・見た目をまねたもの）にはしない

## 設計書を編集するとき

- 仕様を変えるときは、関係する箇所（requirements.md の要件一覧・用語、design.md の設定項目・コマンド・テスト項目、tasks.md の作業）もそろえる
- 要件番号（R1〜）は requirements.md で付け、design.md・tasks.md からはその番号で指す
- テスト番号は既存の続き番号にする（T1〜）
- まだ決めていない機能の案は [Docs/ideas.md](Docs/ideas.md) に I1〜 の番号で書く（requirements.md の「後で」・design.md・TODO.todo に散らさない）。作ると決めたら requirements.md に R34〜 の新しい番号で書き、ideas.md の「状態」に「→ R34」と残す
- 決めた日・出した版を見出しに残す（例：「（2026-12-01 に決めた。0.2.0 で出した）」）
