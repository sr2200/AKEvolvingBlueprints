# AK Evolving Blueprints 作業

[requirements.md](requirements.md)・[design.md](design.md) を、どの順で作るか。段階ごとに、終わったら「（0.2.0 で出した）」のように公開した版を書く。
細かい作業・決めることは `TODO.todo` に書く。

## 段階0：準備（2026-12-04 にテンプレートから作った。2026-12-05 に終えた）

- [x] テンプレート `../_ModTemplate` から作る
- [x] Mod の名前・Mod ID が CurseForge・Modrinth で使われていないか確かめる（requirements.md Q1。2026-12-04、使われていない）
- [x] requirements.md の目的・遊びの流れ・要件一覧を書く（2026-12-04、案１５.md から）
- [x] design.md を書く（2026-12-04、最初の版）
- [x] `icon.png`（`src/main/resources/assets/ak_blueprints/icon.png`）を作る（2026-12-05。青い設計図の紙に白い線の家と芽。32×32 の点の絵を 128×128 にした）
- [x] 見本の設定（`example_enabled`・`example_value`）を、design.md 5章の項目に置きかえる（2026-12-05）
- 結果：設定は 12 項目（`favorite_limit`・`sample_loot_chance` は段階7で足す）。机の数（`wild_candidate_chance`・`min_difference`・`history_limit`・`paper_cost`・`max_*`）は使うたびに設定から読む。敷地の上限の最大は種類の `max_site` と設定の小さい方で、画面にはサーバーが送る（design.md 2.6）。設定画面は「机」「建てる」「表示」の3つ

## 段階1：表示の確かめ（Q11・Q12）（2026-12-04 に終えた）

いちばん心配な所（画面の中の立体、世界の半透明）を、先に小さく試す。重すぎれば、design.md の画面を見直す。

- [x] 画面の中に、決まったブロックの並び（15×15×10 くらい）を4つ、回しながら描く。重さを測る（9つ・高さ 30 も測った）
- [x] 世界に半透明のブロックを描く（Fabric API の描画の入口を確かめる）
- [x] 結果を design.md（1.3・1.5・4章・T21）と requirements.md（Q11・Q12・7.3）に書く
- 結果：重さに困らない。画面の作りは変えない。描く部品（`client/render` の `BlockMesh`・`PreviewRenderer`・`GhostRenderer`）は本番でもそのまま使う

## 段階2：組み立て（`core/`、R11〜R13）（2026-12-04 に終えた）

- [x] 使い回す部分（`core/shared/`、design.md 1.4）：遺伝子（`GeneSpec`・`KindSpec`・`Genome`）、役割の格子（`Role`・`Cell`・`RoleGrid`・`Rotation`）、直す・確かめる仕組み（`FixRule`・`Fixer`・`CheckRule`・`Checker`）とよく使う確かめ
- [x] 建物の役割（`BuildingRole`）と、小屋の組み立て（`HouseLayout`）
- [x] 小屋・塔の直す決まり（`core/layout/fix`）
- [x] 塔の組み立て（`TowerLayout`）
- [x] 材料の数え方・完成の判定（`core/build`）
- [x] 単体テスト T4〜T6・T12・T20
- 結果：小屋・塔とも、乱数の遺伝子 10,000 通りが確かめをすべて通る（design.md 2.3・2.4）。材料の遺伝子の範囲（今は仮に 0〜7）と、階段の向きの確かめ（Q13）は段階4で

## 段階3：進化（`core/`、R3〜R10）（2026-12-04 に終えた）

- [x] 突然変異・交叉・似すぎの判定（`core/shared/evolve`）と次の4案（`core/evolve`）
- [x] 単体テスト T7〜T9
- 結果：4案のどの2つも違いが 2 以上になる（乱数 500 通り × 変化の大きさ 3つ）。決めたことは design.md 2.2。設定（`wild_candidate_chance`・`min_difference`）は `NextGeneration.Settings` で受け取る。設定ファイルにつなぐのは段階0の残り（見本の設定の置きかえ）と一緒に。「戻る」で何を覚えるかは段階5で

## 段階4：データとブロックへの置き換え（R14・R15）（2026-12-04 に終えた）

- [x] データパックの読み込み（種類・材料の組・材料の一式・飾り）と同梱データ（種類 2・材料の組 9・材料 49・飾り 9）
- [x] `PaletteResolver`（役割 → ブロックの状態。階段の向き、Q13）
- [x] 設計図の付加情報（`BlueprintComponent`）と設計図のアイテム（絵・名前・説明）
- [x] コマンド `/ak_blueprints give`・`build`・`check`
- [x] 単体テスト T10・T11・T22、サーバーのテスト T10・T14・T15・T22
- 結果：材料の遺伝子の範囲は、材料の組の候補の数で決める（`MaterialGenes`。design.md 2.5）。階段の向き・角の形は、マスの向きと角の形をそのまま直せばよく、建てた屋根の階段はバニラがまわりから決める形とすべて同じ（Q13）。付加情報に敷地の大きさ `site` を足した（design.md 6.1）。設定の `max_*` につなぐのは段階0の残りで。定義をクライアントに送る（`DefinitionsS2C`）のは段階5で

## 段階5：設計図の机（R1〜R10・R16〜R18）（2026-12-04 に終えた）

- [x] 机のブロックとブロックエンティティ、レシピ（机の記録と操作は `desk/DeskState`）
- [x] パケット（`DeskStateS2C`・`DeskActionC2S`・`MakeBlueprintC2S`・`DefinitionsS2C`）
- [x] 机の画面（立体の表示・選ぶ・止める・変化の大きさ・戻る・どれもいや・設計図にする・枠）
- [x] 写しのレシピ
- [x] サーバーのテスト T13、クライアントのテスト T16。単体テスト T23・T24
- 結果：画面は中身の枠の無いメニューで開き、開いている人・距離はバニラに任せる。「戻る」は世代・選び方・種類・材料の組を覚え、止めたまとまりと変化の大きさは覚えない。枠の設計図を1つ目の親にすると、種類・材料の組・敷地をその設計図のものにする。定義は JSON の文字のまま送り、クライアントも同じ読み方で読む（design.md 2.6・4.1・4.4）。設定（`history_limit`・`paper_cost` など）は `DeskRules` の既定の値で、つなぐのは段階0の残りで

## 段階6：建てる（R19〜R22）（2026-12-05 に終えた）

- [x] 設計図を持った時の半透明の表示と向き
- [x] 建築の印のブロックとブロックエンティティ、数え方、完成
- [x] 印の画面（材料の一覧・表示する高さ・一度に建てる）
- [x] クライアントのテスト T17、サーバーのテスト T25
- 結果：見ているブロックを敷地の正面のふちの真ん中にし、建物は向こうへ広がる。向きは空中で使うと変わる（しゃがんでホイールは Mixin が要るので入れない）。印は正面の左の角のすぐ外。サバイバルの「一度に建てる」は残りの材料を使い、違うブロックは壊して落とす。組み立てた結果は覚えておく（design.md 2.5・2.8・4.2・4.3）

## 段階7：仕上げ（R23〜R25）（2026-12-05 に終えた）

- [x] 見本の設計図（ルートテーブル・データ）
- [x] 設計図帳（SavedData・画面・お気に入り）
- [x] 進捗
- [x] 設定画面（YACL）と言語ファイル
- [x] テスト T26〜T29
- [x] 机のレシピの解禁（製図台か本を持つと、レシピ本に出る。T30。2026-12-05 に足した）
- 結果：見本は別のアイテムにせず、設計図の `sample` で分けた。同梱の見本は6つ。入る宝箱は村の家・地図製作者の家・難破船の地図・要塞の図書室・森の洋館（Q9）。設計図帳は机の画面のボタンと `/ak_blueprints book` で開く。進捗は6つ（design.md 2.9・2.11・4.3・6.3）

## 段階8：Litematica に書き出す（R33、design.md 2.10）（2026-12-05 に終えた）

2026-12-05 に、段階7の次にし、最初の公開（0.1.0）に入れることにした。

- [x] 26.3 向けの Litematica の `.litematic` の形を確かめる（Q18）。`KEEP` の書き方を決める（Q19）
- [x] 詰め方（`core/export/PackedIndexArray`）と単体テスト T18
- [x] `LitematicWriter`（NBT を作って gzip で書く）
- [x] クライアントの書き出し（机の画面・設計図帳・`/ak_blueprints_client export`。Q20）と言語ファイル
- [x] Litematica を `localRuntime` に入れて、書き出したファイルが読めることを確かめる（`-Plitematica` の時の T19 で自動で確かめる）
- [x] クライアントのテスト T19、README・`src/dist/README.txt` に書く
- [ ] Litematica で書き出した設計図を置き、材料の一覧と「合っていない所」の表示を手で見る
- 結果：Litematica 0.29.2 は `Version` 7・`SubVersion` 1 で、設計書の形のとおりだった。`KEEP` と `AIR` はどちらも空気。サーバーのフォルダへ書くコマンドは作らない。組み立ての結果をブロックの状態の並びにする所（`BlueprintStates`）を、机の画面と書き出しで共通にした

## 最初の公開（0.1.0）

- [ ] README.md・`src/dist/README.txt`・`Docs/release/post-draft.md` の「できること」「設定」を書く
- [ ] `Docs/release/post-modrinth.md`・`post-curseforge.md` の英語と日本語、`post-github.md` を書く（英語は Claude に訳してもらう。2026-12-05 にテンプレートから足した）
- [ ] `PostScreenshots`（`src/gametest`）を、Mod の見どころ（机の画面の4案・建てる途中の半透明・建てた家）を撮るように書きかえる
- [ ] `release.bat` で配布用の zip とスクリーンショットを作る

## 後の版（[ideas.md](ideas.md) の案）

最初の公開の後に、[ideas.md](ideas.md) の案（I1〜。もとの「後で」の要件 R26〜R32 も入っている）からどれを作るか決める。R33（Litematica に書き出す）は段階8にし、最初の公開に入れる（2026-12-05）。
