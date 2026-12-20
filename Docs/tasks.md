# AK Evolving Blueprints 作業

[requirements.md](requirements.md)・[design.md](design.md) を、どの順で作るか。段階ごとに、終わったら「（0.2.0 で出した）」のように公開した版を書く。
細かい作業・決めることは `TODO.todo` に書く。

## 今の状態（2026-12-13）

- **公開した版**：0.1.0（2026-12-05、段階0〜9b）・0.2.0（2026-12-06、段階10〜13）・0.3.0（2026-12-12、段階14〜18。Minecraft 26.4 に対応）
- **次の版 0.4.0**：段階19〜22 と、扉の横の窓・屋根裏の明かりの直し（PR #15）が `main` に入っている。出す前にすることは「[0.4.0 の公開](#040-の公開)」
- **残っている作業**：どの段階にも「ゲームの中で確かめる」が残っている（チェックの付いていない項目）。決めること（Q 番号）は `TODO.todo` の「決めること」にまとめてある
- 並びは、段階の番号の順 → 公開（新しい版から）→ 後の版

## 段階0：準備（2026-12-04 にテンプレートから作った。2026-12-05 に終えた。0.1.0 で出した）

- [x] テンプレート `../_ModTemplate` から作る
- [x] Mod の名前・Mod ID が CurseForge・Modrinth で使われていないか確かめる（requirements.md Q1。2026-12-04、使われていない）
- [x] requirements.md の目的・遊びの流れ・要件一覧を書く（2026-12-04、案１５.md から）
- [x] design.md を書く（2026-12-04、最初の版）
- [x] `icon.png`（`src/main/resources/assets/ak_blueprints/icon.png`）を作る（2026-12-05。青い設計図の紙に白い線の家と芽。32×32 の点の絵を 128×128 にした）
- [x] 見本の設定（`example_enabled`・`example_value`）を、design.md 5章の項目に置きかえる（2026-12-05）
- 結果：設定は 12 項目（`favorite_limit`・`sample_loot_chance` は段階7で足す）。机の数（`wild_candidate_chance`・`min_difference`・`history_limit`・`paper_cost`・`max_*`）は使うたびに設定から読む。敷地の上限の最大は種類の `max_site` と設定の小さい方で、画面にはサーバーが送る（design.md 2.6）。設定画面は「机」「建てる」「表示」の3つ

## 段階1：表示の確かめ（Q11・Q12）（2026-12-04 に終えた。0.1.0 で出した）

いちばん心配な所（画面の中の立体、世界の半透明）を、先に小さく試す。重すぎれば、design.md の画面を見直す。

- [x] 画面の中に、決まったブロックの並び（15×15×10 くらい）を4つ、回しながら描く。重さを測る（9つ・高さ 30 も測った）
- [x] 世界に半透明のブロックを描く（Fabric API の描画の入口を確かめる）
- [x] 結果を design.md（1.3・1.5・4章・T21）と requirements.md（Q11・Q12・7.3）に書く
- 結果：重さに困らない。画面の作りは変えない。描く部品（`client/render` の `BlockMesh`・`PreviewRenderer`・`GhostRenderer`）は本番でもそのまま使う

## 段階2：組み立て（`core/`、R11〜R13）（2026-12-04 に終えた。0.1.0 で出した）

- [x] 使い回す部分（`core/shared/`、design.md 1.4）：遺伝子（`GeneSpec`・`KindSpec`・`Genome`）、役割の格子（`Role`・`Cell`・`RoleGrid`・`Rotation`）、直す・確かめる仕組み（`FixRule`・`Fixer`・`CheckRule`・`Checker`）とよく使う確かめ
- [x] 建物の役割（`BuildingRole`）と、小屋の組み立て（`HouseLayout`）
- [x] 小屋・塔の直す決まり（`core/layout/fix`）
- [x] 塔の組み立て（`TowerLayout`）
- [x] 材料の数え方・完成の判定（`core/build`）
- [x] 単体テスト T4〜T6・T12・T20
- 結果：小屋・塔とも、乱数の遺伝子 10,000 通りが確かめをすべて通る（design.md 2.3・2.4）。材料の遺伝子の範囲（今は仮に 0〜7）と、階段の向きの確かめ（Q13）は段階4で

## 段階3：進化（`core/`、R3〜R10）（2026-12-04 に終えた。0.1.0 で出した）

- [x] 突然変異・交叉・似すぎの判定（`core/shared/evolve`）と次の4案（`core/evolve`）
- [x] 単体テスト T7〜T9
- 結果：4案のどの2つも違いが 2 以上になる（乱数 500 通り × 変化の大きさ 3つ）。決めたことは design.md 2.2。設定（`wild_candidate_chance`・`min_difference`）は `NextGeneration.Settings` で受け取る。設定ファイルにつなぐのは段階0の残り（見本の設定の置きかえ）と一緒に。「戻る」で何を覚えるかは段階5で

## 段階4：データとブロックへの置き換え（R14・R15）（2026-12-04 に終えた。0.1.0 で出した）

- [x] データパックの読み込み（種類・材料の組・材料の一式・飾り）と同梱データ（種類 2・材料の組 9・材料 49・飾り 9）
- [x] `PaletteResolver`（役割 → ブロックの状態。階段の向き、Q13）
- [x] 設計図の付加情報（`BlueprintComponent`）と設計図のアイテム（絵・名前・説明）
- [x] コマンド `/ak_blueprints give`・`build`・`check`
- [x] 単体テスト T10・T11・T22、サーバーのテスト T10・T14・T15・T22
- 結果：材料の遺伝子の範囲は、材料の組の候補の数で決める（`MaterialGenes`。design.md 2.5）。階段の向き・角の形は、マスの向きと角の形をそのまま直せばよく、建てた屋根の階段はバニラがまわりから決める形とすべて同じ（Q13）。付加情報に敷地の大きさ `site` を足した（design.md 6.1）。設定の `max_*` につなぐのは段階0の残りで。定義をクライアントに送る（`DefinitionsS2C`）のは段階5で

## 段階5：設計図の机（R1〜R10・R16〜R18）（2026-12-04 に終えた。0.1.0 で出した）

- [x] 机のブロックとブロックエンティティ、レシピ（机の記録と操作は `desk/DeskState`）
- [x] パケット（`DeskStateS2C`・`DeskActionC2S`・`MakeBlueprintC2S`・`DefinitionsS2C`）
- [x] 机の画面（立体の表示・選ぶ・止める・変化の大きさ・戻る・どれもいや・設計図にする・枠）
- [x] 写しのレシピ
- [x] サーバーのテスト T13、クライアントのテスト T16。単体テスト T23・T24
- 結果：画面は中身の枠の無いメニューで開き、開いている人・距離はバニラに任せる。「戻る」は世代・選び方・種類・材料の組を覚え、止めたまとまりと変化の大きさは覚えない。枠の設計図を1つ目の親にすると、種類・材料の組・敷地をその設計図のものにする。定義は JSON の文字のまま送り、クライアントも同じ読み方で読む（design.md 2.6・4.1・4.4）。設定（`history_limit`・`paper_cost` など）は `DeskRules` の既定の値で、つなぐのは段階0の残りで

## 段階6：建てる（R19〜R22）（2026-12-05 に終えた。0.1.0 で出した）

- [x] 設計図を持った時の半透明の表示と向き
- [x] 建築の印のブロックとブロックエンティティ、数え方、完成
- [x] 印の画面（材料の一覧・表示する高さ・一度に建てる）
- [x] クライアントのテスト T17、サーバーのテスト T25
- 結果：見ているブロックを敷地の正面のふちの真ん中にし、建物は向こうへ広がる。向きは空中で使うと変わる（しゃがんでホイールは Mixin が要るので入れない）。印は正面の左の角のすぐ外。サバイバルの「一度に建てる」は残りの材料を使い、違うブロックは壊して落とす。組み立てた結果は覚えておく（design.md 2.5・2.8・4.2・4.3）

## 段階7：仕上げ（R23〜R25）（2026-12-05 に終えた。0.1.0 で出した）

- [x] 見本の設計図（ルートテーブル・データ）
- [x] 設計図帳（SavedData・画面・お気に入り）
- [x] 進捗
- [x] 設定画面（YACL）と言語ファイル
- [x] テスト T26〜T29
- [x] 机のレシピの解禁（製図台か本を持つと、レシピ本に出る。T30。2026-12-05 に足した）
- 結果：見本は別のアイテムにせず、設計図の `sample` で分けた。同梱の見本は6つ。入る宝箱は村の家・地図製作者の家・難破船の地図・要塞の図書室・森の洋館（Q9）。設計図帳は机の画面のボタンと `/ak_blueprints book` で開く。進捗は6つ（design.md 2.9・2.11・4.3・6.3）

## 段階8：Litematica に書き出す（R33、design.md 2.10）（2026-12-05 に終えた。0.1.0 で出した）

2026-12-05 に、段階7の次にし、最初の公開（0.1.0）に入れることにした。

- [x] 26.3 向けの Litematica の `.litematic` の形を確かめる（Q18）。`KEEP` の書き方を決める（Q19）
- [x] 詰め方（`core/export/PackedIndexArray`）と単体テスト T18
- [x] `LitematicWriter`（NBT を作って gzip で書く）
- [x] クライアントの書き出し（机の画面・設計図帳・`/ak_blueprints_client export`。Q20）と言語ファイル
- [x] Litematica を `localRuntime` に入れて、書き出したファイルが読めることを確かめる（`-Plitematica` の時の T19 で自動で確かめる）
- [x] クライアントのテスト T19、README・`src/dist/README.txt` に書く
- [ ] Litematica で書き出した設計図を置き、材料の一覧と「合っていない所」の表示を手で見る
- 結果：Litematica 0.29.2 は `Version` 7・`SubVersion` 1 で、設計書の形のとおりだった。`KEEP` と `AIR` はどちらも空気。サーバーのフォルダへ書くコマンドは作らない。組み立ての結果をブロックの状態の並びにする所（`BlueprintStates`）を、机の画面と書き出しで共通にした

## 段階9：しゃがんでホイールで向きを変える（R34、design.md 2.8）（2026-12-05 に終えた。0.1.0 で出した）

2026-12-05 に決めた。design.md 2.8 の手順1に書いてあって作っていなかった所を、最初の公開（0.1.0）の前に作る【案】（Q24）。

- [x] 26.3 の `MouseHandler` のホイールの処理（メソッドの名前と引数）を確かめる（2026-12-05：`onScroll(long window, double xOffset, double yOffset)`。量をためる `ScrollWheelHandler` を中に持つ）
- [x] `BuildGhosts` の向きを変える処理を、回す向き（+1・−1）を受け取る形にする（空中で使う時と共通）
- [x] クライアントの Mixin（`client/mixin/MouseHandlerMixin`）を足し、`ak_blueprints.client.mixins.json` に書く
- [x] 設計図のツールチップ・言語ファイル 2つに「しゃがんでホイール」を書く
- [x] README・`src/dist/README.txt`・投稿ページの下書きの「遊び方」に「しゃがんでホイール」を書く（2026-12-05 に遊び方といっしょに書いた）
- [x] テスト T33。`runClientGameTest`・`runClientGameTestMinimal` を手元で動かす
- 結果：`MouseHandler.onScroll` の入口で止めずに、`getNextScrollWheelSelection` の呼び出しだけを `@WrapOperation` で包んだ。量をためる所・画面・観戦はバニラのまま。2つのテストは 2026-12-05 に通った
- [x] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に書く

## 段階9b：遊んで直す（R38〜R42、design.md 2.14）（2026-12-05 に作った。0.1.0 で出した）

2026-12-05 に遊んで気になった所から決めた。最初の公開（0.1.0）の前に作る。

- [x] 机の画面で「ドラッグで回す」「ダブルクリックで大きくする」が効かない不具合を直す（左ボタンの番号。26.x では 1）
- [x] 設定の案の数を変えても、保存してある机が前の数のままだった。机を開いた時に、今の世代の数をそろえる（design.md 2.14。2026-12-05）
- [x] R38：設定 `candidate_count`（4・6・9、既定 6）。机は世代を作る時に読む。画面は 6・9 を3列に並べる。`INPUT_SLOT` を 99 にする
- [x] R39：見た目の違い（`Appearance`・`LayoutAppearance`）を似すぎの判定に入れる。設定 `min_visible_difference`。「少し」「ふつう」の変える数を増やす
- [x] R41・R42：材料の遺伝子 `base_mat`・`trim_mat`・`wall_mix_mat`、遺伝子 `wall_mix`、役割 `WALL_MIX`、`WallMix`。材料の組に無い時は元の候補
- [x] R40：材料の一式を足し、9つの材料の組の候補に入れる（34個。プリズマリンレンガ・薄灰色のテラコッタは、どの組にも合わず入れなかった）
- [x] テスト T37・T38。設定画面・言語ファイル 2つ・README・`src/dist/README.txt`（投稿ページの下書きは、まだ設定の表が無い）
- [x] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に書く（まだ出していない機能なので「追加」を書き直した）
- 結果（2026-12-05）：見た目で比べると、敷地 9×9×12 で親と見た目が同じ子は「少し」19% → 0%（変える数を増やしただけで 19%、前は形だけで 55%）。1回の「次の世代へ」は 9案でも約 1 ms
- [ ] ゲームの中で 6案・9案の画面と、世代ごとの変わり方を見る

## 段階10：見た目を良くする・案の説明（R35〜R37・R43〜R48）（2026-12-05 に作った。0.2.0 で出した）

2026-12-05 に決めた。0.1.0 の感想を聞いてから始める【案】（Q24）。同じ日に R43〜R48（ideas.md の I40・I35・I34・I41・I33・I39）を足した。

順：R43 → R44 → R36＋R45 → R37＋R46 → R47 → R48 → R35。遺伝子が増えないものを先に、同じコードを触るものを一緒にする。遺伝子が増えるものを先に作り、R35（説明の文）を最後にして、翻訳キーを1回で書く。

### R43 窓の並び（design.md 2.15）

- [x] `WindowsAvoid`・`WindowSpacing` を列ごとにずらす・取るようにする（2026-12-05）
- [x] `BuildingChecks` に窓の列の確かめを足す（`BuildingChecks.house()`・`WindowColumns`。2026-12-05）
- [x] テスト T40（2026-12-05）。前の設計図の窓が動くかを見た（下の結果）
- [x] Q26 を決める：そのまま変える（2026-12-05）
- 結果（2026-12-05）：敷地 9×9×12 で乱数の遺伝子 10,000 通りを前の決まりと比べると、窓の場所が変わるのは 26%。変わるのは2階より上のある家だけ（その 45%）。1階だけの家は変わらない

### R44 材料の役割（design.md 2.15）

- [x] `core/layout/DistinctRoles`（`wall` と `frame`・`trim_mat`）（2026-12-05）
- [x] 机で案を作った後に当てる（最初の世代・次の世代へ・どれもいや・材料の組を変える）。`NextGeneration` に仕上げ（`Polish`）を渡し、似すぎの判定より前に当てる（2026-12-05）
- [x] テスト T41（`DistinctRolesTest`・`DeskStateTest`。2026-12-05）

### R36 屋根の形を増やす（design.md 2.3）

- [x] `RoofShape` に入母屋・マンサード・のこぎり屋根・反り屋根・ドームを**後ろに**足し、`Roof.levels` に式を足す（2026-12-05。入母屋と反り屋根は式を直した。design.md 2.3）
- [x] 入母屋の三角の所を壁にする、のこぎり屋根の段の面を窓にする所を作る（`Roof.fill`。2026-12-05）
- [x] `kind/cottage.json` の `roof_shape` を 0〜8、`kind/tower.json` を 0〜3 にする（2026-12-05）
- [x] 遺伝子の値の名前の翻訳キー（R35 でいっしょに書いた）
- [x] 屋根の窓・煙突・縁取り・張り出しの屋根とぶつかる所を、2.4 の直す決まりで直す（T4 の 10,000 通りがそのまま通ったので、足す決まりは無かった。屋根の窓は寄棟・入母屋・マンサードに付ける。2026-12-05）
- [x] テスト T35（`RoofTest`、T22 の `roofStairsMatchVanilla` に小屋 5〜8・塔 3。2026-12-05）
- [ ] 机の画面で4つの材料の組くらいを見て、反り屋根とドームをやめるか決める（Q25）

### R45 軒と出やすさ（design.md 2.15・7.1。R36 といっしょに）

- [x] `GeneSpec` に `weights` を足し、読み込み（`Definitions`）。`DefinitionsS2C` は種類の JSON をそのまま送るので、変えなくてよかった（2026-12-05）
- [x] 自由に選ぶ所（最初の世代・野生の案・「大きく」・入れ替え）で重みを使う（`GeneSpec.pick`・`pickOther`。重みの無い遺伝子は前と同じ乱数の使い方。2026-12-05）
- [x] `kind/cottage.json` の `eaves` を 0〜2 にし、`eaves`・`foundation` に重みを書く（2026-12-05）
- [ ] 片流れ・のこぎり屋根で軒 2 を見て、軒を 1 までにするか決める
- [x] テスト T42（`DefinitionsTest`・`GeneTest`・`MutationTest`・`HouseFixRulesTest`。2026-12-05）

### R37 古び具合（design.md 2.13・7.3）

- [x] `core/layout/Weathering`（場所の決め方）と、種類の `weathering` 遺伝子。古びたマスは役割（`*_AGED`）にした（2026-12-05。design.md 2.13）
- [x] 材料の一式に `weathered` を足す（読み込み。`DefinitionsS2C` は JSON をそのまま送る。同梱の石の材料に書き、ひび割れたブロックの一式を5つ足した。2026-12-05）
- [x] `PaletteResolver` で古びたマスの材料を選ぶ（2026-12-05）
- [x] テスト T36（`WeatheringTest`・`PaletteResolverTest`・`BundledDataTest`。2026-12-05）
- [x] 似すぎの判定の扱い：見た目の違いでは古び具合を数えない（2026-12-05。design.md 2.13）
- [ ] 机で、古び具合の割合（15%・35%）と苔・ひびの見え方を見る

### R46 高さのグラデーション（design.md 2.15。R37 といっしょに）

- [x] `WallMix` に 3（グラデーション）を足し、`kind/cottage.json`・`kind/tower.json` の `wall_mix` を 0〜3 にする（2026-12-05）
- [x] テスト T43（`WallMixTest`。2026-12-05）
- [ ] 割合（60%・15% ずつ）を机で見て直す

### R47 細かい形（design.md 2.15）

- [x] Q29 を決める：1つの遺伝子 `detail`（2026-12-05）
- [x] 役割 `DECOR_SILL`・`DECOR_POST_BASE` と、`HouseLayout` の窓台・軒の下・柱の根元。`PaletteResolver` の向き（2026-12-05）
- [x] `kind/cottage.json` に `detail` を足す（2026-12-05）
- [x] テスト T44（`DetailTest`、T4。2026-12-05）
- [ ] 机で窓台・軒の下・柱の根元の見え方を見る

### R48 大きめの家（design.md 2.15）

- [x] Q28 を決める：11×11（2026-12-05）
- [x] `kind/cottage.json` の `default_site` と、`width`・`depth` の重み（2026-12-05）
- [x] テスト T45（T39 を直す。`DeskStateTest`・`BundledDataTest`。2026-12-05）

### R35 案の説明（design.md 2.12）

- [x] `core/evolve/GenomeDiff`（違いの計算と並べ方）（2026-12-05）
- [x] `Generation` に枠ごとの生まれを足す（机の保存データ `origins`。古い机は「分からない」）（2026-12-05）
- [x] `DeskStateS2C`（`DeskView`）に親の遺伝子と生まれを足す（2026-12-05）
- [x] 文の翻訳キー（`describe.ak_blueprints.*`・`gene.ak_blueprints.*`）を、同梱の種類のすべての遺伝子に、言語ファイル 2つで書く（127個。2026-12-05）
- [x] 机の画面に出す（案の欄の絵の下のはしに1行、マウスを乗せると全部）（2026-12-05）
- [x] テスト T34（`GenomeDiffTest`・`DescribeTest`・`DeskStateTest`）。T16 のスクリーンショット（英語）で見た（2026-12-05）
- [ ] GUI の大きさが最小の時と、9案の時に文が絵に重なるのを、ゲームの中で見る（Q22）。日本語の文の長さも見る

## 段階11：種類を増やす・付ける物（R49〜R52、design.md 2.16。0.2.0 で出した）

2026-12-05 に設計を書いた（ideas.md の I1・I2・I5。噴水・水車小屋も足した）。同日に 11a（土台）・11b（小さな種類）・11c（大きな種類）・11d（付ける物）を作った。出す版は 0.2.0（Q30。2026-12-05 に、段階12 といっしょに 0.2.0 に入れると決めた）。段階10 のゲームの中での確かめが済んでから始める【案】。

順：11a（どの種類にも要る土台）→ 11b（小さな種類）→ 11c（大きな種類）→ 11d（付ける物）→ 11e（仕上げ）。小さな種類を先にするのは、付ける物（11d）がそれを使うため。種類の中では、使い回す所が多いものを先にする。ブランチは種類のまとまりごとに分け、PR にする【案】（`feature/stage11a-kinds` など）。

### 11a 土台（design.md 2.16「どの種類にも効く決まり」・7.1・7.3・7.4）

2026-12-05 に作った（ブランチ `feature/stage11a-kinds`）。

- [x] 種類のデータに `order`・`category`・`min_site` を足す（読み込み・`KindDef`）。机の最初の種類・一覧・コマンドの候補を `order` の順にする（`Definitions.kinds()` が `order` の順を返す。2026-12-05）
- [x] `Site.MIN_SIDE`・`MIN_HEIGHT` を 1・3 にし、机の「−」と設計図の組み立てを種類の `min_site` で収める（`Site.DEFAULT_MIN`・`Site.clamp`。2026-12-05）
- [x] 役割を足す：`FENCE`・`FENCE_GATE`・`WATER`・`WHEEL`・`CHAIN`・`DECOR_LAMP`・`DECOR_LAMP_HANGING`・`DECOR_BEACON`・`HAY`・`SAIL`・`AWNING`・`DECOR_GOODS`（`materialGene()` も。2026-12-05）
- [x] 材料の一式に `fence`・`fence_gate`、飾りに `lamp`・`chain`・`beacon`・`hay`・`sail`・`awning`・`goods` を足し、`PaletteResolver` で置き換える。同梱のデータに書く（鎖は `minecraft:iron_chain`。2026-12-05）
- [x] 確かめ `Contained`（`core/shared/fix/check`）。水の数え方（水源だけ合う）・要る材料（水バケツ。一度に建てる時は空のバケツを返す）（2026-12-05）
- [x] Q32 を決める：案のとおり（2026-12-05）
- [x] 机の絵・半透明の表示で水を描く：薄い青の色付きガラスにした（液体の描き方は試していない。2026-12-05）
- [x] 遺伝子の「使う条件」`active_if`（`GeneSpec`・`KindSpec.active`・読み込み・`Mutation`・`Similarity`・`GenomeDiff`。2026-12-05）
- [x] 机の画面：種類の一覧（3列）。止めるのボタンは前から種類のまとまりだけ出していたので、数の上を 8 にした（2026-12-05）
- [x] Q31 を決める：案のとおり（2026-12-05）
- [ ] GUI の大きさが最小の時に、種類の一覧と止めるのボタンが入るか、ゲームの中で見る
- [x] テスト T46・T48・T49（土台の分。`DefinitionsTest`・`ChecksTest`・`PaletteResolverTest`・`MutationTest`・`GenomeDiffTest`・`ProgressTest`・`BundledDataTest`・`DeskStateTest`。2026-12-05）。T46 の `attachments` は 11d で足す

### 11b 小さな種類（R49）

順：井戸 → 噴水（井戸の水盤を使い回す）→ 街灯 → あずまや → 屋台 → 物見やぐら。2026-12-05 に作った（ブランチ `feature/stage11a-kinds` の続き）。

- [x] 種類ごとに：手順（`*Layout`・`*Layout.Plan`。直す決まりは `Plan.fit()` に1つにまとめた）、`kind/<id>.json`（`order`・`category`・`min_site` も）、手順の既定の一覧（`defaultSpec`）、言語ファイル 2つ（種類の名前・遺伝子の文と値の名前。R35）。使い回す所は `SmallKit`（平面の形・水盤・出発点）。`LayoutBuilder.minSite()` を足した（2026-12-05）
- [x] テスト T47（小さな種類の分。`SmallKindsTest`：種類ごとに乱数の遺伝子 10,000 通りを最小〜最大の敷地で。同じ遺伝子なら同じ格子・4回まわすと元に戻る。既定の遺伝子は既定の敷地で直しが要らない。種類ごとの形）。T52 の `desk_kind_list`・`desk_screen_well` を撮る（`DeskClientGameTest`。2026-12-05）
- [ ] 机で6つを見て、範囲と既定の敷地を直す（ゲームの中で）

### 11c 大きな種類（R50）

順：灯台（塔を使い回す）→ 門（塔を2つ）→ 風車（塔の胴と `Spokes`）→ 納屋（小屋を使い回す）→ 水車小屋（小屋と `Spokes`）→ 橋。2026-12-05 に作った（ブランチ `feature/stage11a-kinds` の続き。案から変えたことは design.md 2.16「大きな建物」の表）。

- [x] 種類ごとに 11b と同じもの（`*Layout`、`kind/<id>.json`、`defaultSpec`、言語ファイル 2つ）。`TowerPlan` に灯室・回廊・しま・階の数の下・余りの下、`HousePlan` に横の余り（水車）を足した（どれも既定でなし）。納屋は小屋の形を組み立ててから、出入口・干し草置き・仕切りを足す。門の塔は `TowerPlan` を使わず箱の塔にした。今の小屋・塔の格子が変わらないことを、乱数の遺伝子 3,000 通りずつ、直す前と後で比べて確かめた（2026-12-05）
- [x] `Spokes`（羽・車の線・車のふち。整数だけ。2026-12-05）
- [ ] Q33 を決める（橋の支えと両はしの高さ）。今は案のとおりに作った（支えは地面の段まで、両はしは同じ高さ）
- [x] テスト T47（大きな種類の分。`LargeKindsTest`：種類ごとに乱数の遺伝子 10,000 通りを、最小〜最大と既定のまわりの敷地で。種類ごとの形）。T52 の `desk_screen_windmill` を撮る。どの種類にも当てるテストは、敷地を `min_site` より小さくしない（2026-12-05）
- [ ] 机で6つを見て、範囲と既定の敷地を直す。大きい敷地（橋 48、灯台 64）で重さを見る（ゲームの中で）

### 11d 付ける物（R51）

2026-12-05 に作った（ブランチ `feature/stage11a-kinds` の続き。案から変えたことは design.md 2.16「付ける物」の表）。

- [x] 小屋の遺伝子にまとまり `attachment`（6つ。`active_if`・重み）を足し、種類のデータに `attachments` を足す（読み込み：無い種類・付けられない付け方は「なし」、`attach_kind` の `max` が並びの数と違う・小屋でない手順は読まない。2026-12-05）
- [x] `Attachable`（塔＝くっつける、小さな種類 6つ＝庭に置く）と、遺伝子の読み方（2.16 の表）。`Attachment`（付ける種類と付け方。2026-12-05）
- [x] `HouseLayout` の組み立て：塔をくっつける（縦の穴・上の部屋・軒を切る）、庭に置く（小さな敷地で組み立てて写す）（2026-12-05）
- [x] 直す決まり：`FitSite`・`FitHeight` に付ける物を入れる、`AttachClear` を足す（`ChimneyClear` の後）、`WindowsAvoid` に塔の壁を足す（2026-12-05）
- [x] 小屋と付けられる種類の掛け合わせ（`Graft`・`NextGeneration`・`DeskState`。2026-12-05）
- [x] 案の説明（「塔が付いた」など）の翻訳キー（`.added`・`.removed`。2026-12-05）
- [x] テスト T50（`AttachmentTest`・`DefinitionsTest`・`DeskStateTest`。2026-12-05）
- [ ] Q35 を決める（重みと敷地）。机で見て決める
- [ ] 机で塔つきの家・庭つきの家を見る（ゲームの中で。塔の高さ・屋根とぶつかる所・庭の物の場所）

### 11e 仕上げ

- [ ] テスト T51（サーバー）・T52（クライアント）。`gradlew runClientGameTest runClientGameTestMinimal` を手元で動かす
- [x] Q34 を決める（見本・進捗）。見本を足すなら `sample/` に書く（案のとおり。段階12i で3つ足した。2026-12-06）
- [x] README・`src/dist/README.txt`・投稿の下書き・`CHANGES*.md` の「未リリース」に書く（12i でいっしょに書いた。2026-12-06）
- [x] スクリーンショット（`PostScreenshots`）に新しい種類と塔つきの家を足すか決める（12i で `kinds`・`styles` を足した。2026-12-06）

## 段階12：形・様式・色・種類を広げる（R53〜R63、design.md 2.17。0.2.0 で出した。R55 は出さない）

2026-12-05 に設計を書いた（ideas.md の I4・I12・I17・I29・I32・I43〜I48。I38 は I47 と一つにした）。ユーザーが「0.2.0 の前に足す」と決めた。段階11 の仕上げ（11e）の後に始める【案】。

順：12a → 12b → 12c → 12c-2 → 12d → 12e → 12f → 12g → 12h → 12i。遺伝子を足すだけで済むもの（12a・12b）を先に、様式（12c）を色（12d）と新しい種類（12g）の前にする（色は様式の `colors`、種類はおすすめの様式を使うため）。区画図（12h）は種類がそろってから。ブランチは小段階のまとまりごとに分け、PR にする【案】（`feature/stage12a-depth` など）。

### 12a 壁の奥行き（R57）

2026-12-06 に作った（ブランチ `feature/stage12-shapes`）。

- [x] Q37 を決める：案のとおり（2026-12-06）
- [x] `kind/cottage.json` に `wall_depth`・`bay_window`（重みも）を足す。手順の既定の一覧（`defaultSpec`）（2026-12-06）
- [x] `HouseLayout`：柱を出す・窓を下げる・出窓。直す決まり（窓を下げない所・柱を出さない所・`FitSite` で縮める。`WallDepthFit` を足した）（2026-12-06）
- [x] 案の説明の翻訳キー（言語ファイル 2つ）（2026-12-06）
- [x] テスト T53（`WallDepthTest`）。柱を出しただけの見た目の違い：22%（3% に届く。2026-12-06）
- [ ] 机で柱・下げた窓・出窓を見る（ゲームの中で）

### 12b 平面の形（R53）

2026-12-06 に作った（ブランチ `feature/stage12-shapes`）。

- [x] Q36 を決める：案のとおり（2026-12-06）
- [x] `wing1_height`・`wing2_height`（`active_if`）・`plan`・`engawa` を足す（2026-12-06）
- [x] 棟の高さの張り出し（L字・T字）と、屋根の段の表を棟ごとに作って高い方を取る（谷）（2026-12-06）
- [x] ロの字：4つの棟・中庭・中庭への扉・中庭の側の窓。`Reachable` に中庭、`Covered` では中庭を外に（2026-12-06）
- [x] 直す決まり：本体が小さい時は箱へ、ロの字の張り出し・屋根の窓・くっつける塔を取る（`PlanFit`。2026-12-06）
- [x] 縁側（`engawa`）（2026-12-06）
- [x] 翻訳キー、テスト T54（`PlanShapeTest`）（2026-12-06）
- [ ] 机で L字・T字・ロの字・縁側を見る（ゲームの中で。屋根の谷の見た目、ロの字の屋根の形ごとの見た目）

### 12c 様式（R62）

2026-12-06 に作った（ブランチ `feature/stage12-shapes`。案から変えたことは design.md 2.17「様式」の表）。

- [x] Q47 を決める：案のとおり（2026-12-06）
- [x] 材料の組に `group`・`order`・`weights`・`colors`、種類に `default_palette` を足す（`DefinitionsS2C` は JSON のまま送るので変えなくてよかった。2026-12-06）
- [x] 自由に選ぶ時に、様式の重みを種類の重みより先に使う（`PaletteDef.specFor` で重みを代える。2026-12-06）
- [x] 新しい屋根の型（小屋 9 段の破風・10 看板壁、塔 4 玉ねぎ）と `window_shape`（アーチ。小屋だけ）。範囲の後ろに足す（2026-12-06）
- [x] 足す材料の一式（テラコッタの色・コンクリート・竹・干し草・苔など）と、17 の様式の組（`palette/<id>.json`）・飾りの組（2026-12-06）
- [x] 机の材料の組の一覧（種類の一覧と同じ小窓。4列）（2026-12-06）
- [x] 言語ファイル 2つ（様式の名前・列の名前・遺伝子の値の名前）（2026-12-06）
- [x] テスト T55（`DefinitionsTest`・`DeskStateTest`・`BundledDataTest`、サーバーの `roofStairsMatchVanilla`。屋根の谷の階段の形をバニラにそろえた）（2026-12-06）
- [ ] 机で 17 の様式を見て、材料の候補と重みを直す（ゲームの中で）

### 12c-2 机の確かめを小窓にする（design.md 4.1「確かめの出し方」）

2026-12-06 に足した。種類を一覧で選んでも、下の2段目の右に出る「変える」に気づかず、種類が変わらないことがあった（風車を選んでも風車にならなかった）。種類のボタンの文字が、選んだだけで新しい種類になるのも、変わったように見えて紛らわしかった。12d の前に作る（ユーザーが決めた）。画面（`src/client`）だけの変更で、サーバー・保存データは変わらない。

- [x] `DraftingDeskScreen`：種類を変える・「最初へ」の確かめを、画面の真ん中の小窓（文・「変える」（「戻す」）・「やめる」）にする。うしろを暗くし、ほかのボタン・案の欄・一覧を押せなくする
- [x] Enter で「変える」（「戻す」）、Esc で「やめる」（画面は閉じない）。GUI の大きさが最小でも小窓が入る（文を折り返す）
- [x] 種類のボタンの文字は、「変える」を押すまで今の種類のままにする
- [x] 下の2段目の確かめ（名前・設計図にする・書き出すを隠す仕組み）を外す
- [x] 言語ファイル 2つ（確かめの文・「やめる」）
- [x] T16（`DeskClientGameTest`）：種類を選ぶと小窓が出る・ボタンの文字が変わらない・「やめる」で小窓だけ閉じる。スクリーンショット `desk_screen_kind_ask` を足す。`runClientGameTest runClientGameTestMinimal` を動かす
- [ ] 机で、種類を変える・最初へを試す（ゲームの中で。GUI の大きさ最小でも）

作った（2026-12-06）。小窓のボタンは描く物に入れず、ほかの物を描いた後に層を1つ上げて（`nextStratum`）、暗くする幕・小窓・ボタンの順に描く。小窓が出ている間は、うしろをマウスが無いものとして描き（光る・説明が出るを止める）、クリック・ドラッグ・キーは小窓だけが受ける。あわせて、一覧・大きくした案を Esc で閉じる所が、古いキーの番号（256）を見ていて効かず、画面ごと閉じていたのを直した（26.x のキーの番号は SDL の番号。`isEscape()` で見る）

### 12d メインの色・差し色・旗の模様（R63・R54）

- [x] Q38・Q39・Q40 を決める
- [x] 色のデータ `color/<id>.json`（読み込み・13 色の同梱データ・材料の一式を足す）
- [x] `main_color`・`accent_color`・`banner_pattern` を種類に足す（`max` は色の数）
- [x] `PaletteResolver`：色で候補をしぼる・余りで当てる・旗と日よけの色
- [x] `DistinctRoles` に「メインと差し色が同じ色にならない」を足す
- [x] 旗の模様：`BuiltBlueprint` のブロックエンティティの付加、コマンドの `build`・一度に建てる・書き出し（`TileEntities`）
- [x] 机の「色」のボタンと小窓、机の保存データ `fixed_colors`、突然変異で変えない所
- [x] 机の絵・半透明の表示で旗の模様が描けるか確かめる
- [x] 翻訳キー、テスト T56・T57
- [ ] 机で色を選ぶ・旗の模様を、ゲームの中で建てて見る（色の候補の見た目。gradlew runClient）

作った（2026-12-06）。Q38〜Q40 は案のとおり。くわしくは design.md 2.17 の「メインの色・差し色・旗の模様」の表。色の遺伝子の範囲は 0〜13 で決めた（読めた色の数にはしない）。机の絵・半透明の表示では、旗は前から描いていないので、模様も描かない。足した材料の一式：羊毛 16 色、コンクリート 11 色、テラコッタ 7 色、ラピスラズリ・プルプァ・プリズマリン。様式の組 17 に `colors` を書いた

### 12e 案の比較（R56）

2026-12-06 に作った（ブランチ `feature/stage12-shapes`）。

- [x] `GroupDiff`（`GenomeDiff` をまとまりごとに束ねる）（2026-12-06）
- [x] 机の画面：右クリックで比べる表示（親と案を並べる・いっしょに回す・まとまりの行・数の違い・親の切りかえ）。2つ目の親は履歴から `DeskView` に送る（2026-12-06）
- [x] 翻訳キー、テスト T58。GUI の大きさが最小（854×480）で入るかを見た：入らない時は文を減らす（2026-12-06）
- [ ] 机で右クリックして比べる（ゲームの中で）

### 12f 種類を増やす土台（R58〜R61）

2026-12-06 に作った（ブランチ `feature/stage12-shapes`）。

- [x] Q41・Q42・Q45・Q46 を決める：案のとおり（2026-12-06）
- [x] 種類のデータに `tab`。机の種類の一覧にタブ（種類のあるタブが2つ以上の時だけ出る。2026-12-06）
- [x] 新しい役割（`TRUNK`・`LEAVES`・`DECOR_SIGN`・`DECOR_BELL`・`DECOR_CLOCK`・`FARMLAND`・`CROP`・`FURNACE`・`PATH`、石垣の `BASE_STAIR`）と、飾りの新しい項目（`leaves`・`sign`・`clock`・`crop`・`furnace`）・材料の組の `road_mat`（同梱の組・飾りすべてに書いた。2026-12-06）
- [x] 層を重ねる作り（`TieredLayout`）と石垣。種類はまだ無い（12g の五重塔などで使う。2026-12-06）
- [x] テスト T59（2026-12-06）

### 12g 新しい種類（R58〜R61）

順：使い回す所が多いものから。和風（蔵・町家・茅葺きの農家・茶室・鳥居・石灯籠・鐘つき堂 → 宿・五重塔 → 寺・神社 → 和風の城）→ 洋風（酒場・鍛冶屋・パン屋・市場の建物 → 時計塔・教会 → 洋風の城）→ 現代（現代の家・ガレージ・お店・温室 → アパート → マンション・ビル → 学校・駅）→ そのほか（魔法使いの塔・ツリーハウス・港の倉庫）。和風の様式の家が今すぐ見たいなら和風から、が手軽【案】。

- [x] 和風の 12（使い回しの種類 `PresetLayout`、鳥居・石灯籠の手順、`tools/kindgen` で種類のデータを書き出す。2026-12-06）
- [x] 洋風の 7（扉の横の看板・中のかまど・時計の文字盤・1階を柱だけにする仕上げ。2026-12-06）
- [x] 現代の 9（全面ガラス・中の畑・扉の上の時計の仕上げ。2026-12-06）
- [x] そのほかの 3（ツリーハウス `TreehouseLayout`・港の倉庫 `HarborLayout`。元の形を大きな格子へ写す `Embed`。2026-12-06）
- [x] 種類ごとに：手順（`*Layout`）、`kind/<id>.json`（`order`・`tab`・`category`・`min_site`・`default_palette`）、`defaultSpec`、言語ファイル 2つ（名前・遺伝子の文と値の名前）。既定・最小・最大の敷地を design.md 2.17 の表に書き足す
- [x] 納屋の `pens`（家畜小屋。2026-12-06）
- [x] 鳥居・石灯籠を、小屋の `attachments`（庭に置く）に足す（2026-12-06）。鐘つき堂・茶室と、神社・寺に付ける物を持たせるのは後で（TODO.todo）
- [x] テスト T60（`JapaneseKindsTest`・`WesternKindsTest`・`ModernKindsTest`・`OtherKindsTest`）
- [ ] 机で種類ごとに見て、範囲と既定の敷地を直す（ゲームの中で）。高い建物（64）の重さを見る

### 12h 村の区画図（R55）

- [x] Q43・Q44 を決める（案のとおり。2026-12-06）
- [x] 種類 `village`・`VillageLayout`（並べ方・道・広場・建物を写す）・確かめ（道から扉の前へ・重ならない）。`MemberRole`・`VillageResolver`（2026-12-06）
- [x] 机の枠 4つ（`MEMBER_SLOTS`）・保存データ・机を壊した時に落とす・枠が空の時の知らせ（2026-12-06）
- [x] 設計図の付加情報 `members`（6.1。2026-12-06）
- [ ] 印の画面で、建物ごとの進み具合【案】
- [x] テスト T61（`VillagePlanTest`・`BlueprintComponentTest`。2026-12-06）
- [ ] 48×48 の絵を 9案で描く重さを測る（ゲームの中で）
- [x] 見直してから出すため、机の一覧に出さない（種類のデータの `hidden`。T64。README・説明書・変更履歴・スクリーンショットからも外した。2026-12-06）
- [x] 区画図を見直す：ユーザーの想定（道を作り、建物を建てる場所を決める）と違ったので、今の区画図は取りやめ予定にした（2026-12-06。代わりの案は ideas.md の I52）
- [ ] 今の区画図のコード・データ・テスト（`VillageLayout`・`village.json`・T61〜T63 の区画図の所・`PostScreenshots` の `village`）を消す。I52 の形を決めてから（使い回せる所を見る）

### 12i 仕上げ

- [x] テスト T62（サーバー）・T63（クライアント）。`gradlew runClientGameTest runClientGameTestMinimal` を手元で動かす（2026-12-06。様式の一覧の列の幅を、ボタンの列数に合わせて分けるようにした）
- [x] 見本の設計図を足すか決める（Q34 と一緒に）：北欧の灯台・平原の納屋・中世の塔つきの家（2026-12-06）
- [x] README・`src/dist/README.txt`・`CHANGES*.md` の「未リリース」に書く（2026-12-06。説明書の書き出し先の文字化けも直した）
- [x] 投稿の下書き（`post-draft.md`）に書く（2026-12-06。Modrinth・CurseForge はまだ出さないので書かない）
- [x] スクリーンショット（`PostScreenshots`）に、様式の違う家（`styles`）・新しい種類（`kinds`）・区画図（`village`）を足す（2026-12-06。撮る時の描く距離を 8 チャンクにした）
- [x] `min_difference` を見直す（遺伝子が増えるため。design.md 2.1）：既定 2 のまま（2026-12-06）

## 段階13：遊んで直す その2（R64〜R73、design.md 2.18。R64〜R72 は 0.2.0 で出した）

2026-12-06 に、ユーザーが段階12 まで作った版を遊んで出した気になった所から決めた。R73（見た目の見直し）のほかは同じ日に作った。R64〜R72 は 0.2.0 に入れる（Q48）。R73 は 0.3.0。

- [x] R64・R65：次の世代の割り振り（1つ選ぶと必ず野生の案、2つ選ぶと掛け合わせは半分・残りは両方の親を交互に変えた案。掛け合わせは両方の親から受け継ぐ）。`Origin.MUTATED_SECOND`。T65
- [x] R66：種類を変えると止めるの印と屋根の形を外す。T66
- [x] R66・R72 の直し（2026-12-06、遊んで気になった所）：種類を変えると色もおまかせに戻す。屋根の形が無い種類でも、小窓に屋根の列と「この種類では選べない」を出す。現代の家の屋根を平ら・片流れ・切妻・寄棟から選べるようにした
- [x] R67・R72：「色・屋根」のボタンを1段目に移し、小窓で選んで「決める」「戻る」。屋根の形を決められる。T67・T68
- [x] R68：比べる表示に「戻る」と、まとまりごとの「1つ目から」「2つ目から」。2つ目の親を変えた案は2つ目の親と比べる。T68
- [x] 一覧・小窓・比べる表示を開いている間は、世代のボタンを押せない
- [x] R69：設計図帳に、マウスで持っている設計図と机の枠の設計図も入れられる
- [x] R70：建築の印の画面で半透明の濃さを変える
- [x] R71：数えて調べた（偏りは小さい）。今は直さない（Q53）
- [ ] ゲームの中で遊んで確かめる（9案で掛け合わせの数・小窓の見え方・設計図帳に入れる・印の画面の濃さ）
- [ ] R73（0.3.0）：寺・神社・和風の城・洋風の城の「それらしく見える決め手」を design.md 2.18 に書き、ユーザーと決めてから作る（Q49）

## 段階14：遊んで直す その3（R74、design.md 2.19。0.3.0 で出した）

2026-12-07 にユーザーが決めた。

- [x] R74：印で完成しても設計図帳に自動で載せない。「建てた設計図」のページに「持っている設計図を載せる」と行ごとの「外す」（`built_add`・`built_remove`）。T27・T28・T29 を直した（2026-12-07）
- [ ] ゲームの中で、建てた設計図を載せる・外すを確かめる

## 段階15：選んで好みに近づける（R75〜R80、design.md 2.20。0.3.0 で出した）

2026-12-07 にユーザーが決めた。初めは 26.4 の後に作る予定だったが、同じ日に **26.3 で先に作る** と決め直して作った。26.4 に移して（段階16）、0.3.0 で出した。

### 15a らしさ（R75・R73）

- [x] 小屋と現代の家のらしさ（Q61 の 1つ目）：小屋は切妻・煙突が出やすく、現代の家は平らな屋根・大きな窓・正面の壁のガラス（`glassWalls`）。種類のデータの `weights` と `Presets` をそろえた（2026-12-07）
- [x] 見分けの確かめ（T69、`KindLooksTest`）：ガラスの割合は小屋 0.11・現代の家 0.25、屋根の段は小屋 2.6・現代の家 1.8（前は現代の家 0.20・3.0 で、屋根は小屋より高かった）（2026-12-07）
- [x] 現代の家の屋上の手すり（`Presets.roofRail`。平らな屋根のふちの塀をそろえ、上にガラスの手すり。高さが足りなければ塀をガラスの手すりにする）（2026-12-08）
- [x] 小屋の形を使い回す種類と、R73 の寺・神社・城などの決め手の案を design.md 2.20 の表に書く（今の小屋との違いを測った表も）（2026-12-08）
- [ ] 上の案をユーザーと決めて作る（Q61 の 2つ目・3つ目）。作る順の案：神社 → 蔵 → 鍛冶屋 → パン屋 → 町家 → 茶室 → 寺・和風の城・洋風の城
- [x] 遊んで気づいた：小屋の「窓を下げる」でガラス板が部屋の側に出て、ずれて見える。ガラスは壁の面のまま、外に額縁（`WINDOW_FRAME`）を付ける形にした。遺伝子の名前も「窓に額縁」に（design.md 2.17 の壁の奥行き、T53 を直した）（2026-12-08）
- [ ] 見分けられない種類をどうするか決める（Q63）

### 15b テーマの枠と効き目（R76・R77）

- [x] `GeneSpec` に `impact`（1〜3）、`Mutation` で選ぶ重みに使う。種類のデータの `impact` は省けば `GeneImpacts` の既定。小屋の張り出しの遺伝子に `active_if`（Q60）。T71（2026-12-07）
- [x] テーマの枠の割り振り・テーマの中だけ変える・親との見た目の違い（Q54・Q55）。`Origin` は増やさず、世代にテーマの一覧を持たせた。5回作り直しても違いが出ない時はテーマを変え、出す名前は実際に変わったまとまりにした。T70（2026-12-07）
- [x] 案の説明の1行目にテーマ（「屋根を変えた」）を出す（2026-12-07）

### 15c 評価と好みの記録（R78〜R80）

- [x] 評価（−2〜+2）を机の記録・保存・パケット（`rate`）に足す。前の版の `selected` を +1 として読む。T72（2026-12-07）
- [x] 机の画面に評価の操作と印を出す（Q56）：「−」・数字（0 と +1 の切りかえ）・「＋」、案の上でホイール、−の案は赤い枠（2026-12-07）
- [x] 真ん中の数字を押せない表示にする（「＋」と同じ働きのため）。0 の時は「＋好き／−いや」の案内を出す（2026-12-10）
- [x] `core/shared/evolve` に `Preference`（好みの記録）。テーマの枠の重み・向き・値の重みに使う（Q57・Q58）。T73（2026-12-07）
- [x] 「どれもいや」を「どれも嫌」にし、全部に −1 として進める。＋の案が無い時は前の親から作り直し、親とも比べる。T74（2026-12-07）
- [x] README・`src/dist/README.txt`・`post-draft.md`・`CHANGES*.md` の遊び方を書きかえる（「選ぶ」→「評価」、「どれも嫌」）（2026-12-07）
- [x] `build.bat`・`runClientGameTest` が通る（2026-12-07）
- [ ] ゲームの中で遊び、好みに近づくかを確かめる。重み・薄め方・±2 を直す（Q57・Q58）
- [x] 26.4 に移してから、0.3.0 で出す（段階16・「0.3.0 の公開」。2026-12-12）

## 段階16：Minecraft 26.4 に上げる（2026-12-09 に作った。0.3.0 で出した）

2026-12-07 にユーザーが決めた。段階15 を 26.3 で作った後、26.4 の正式版が出てから上げ（2026-12-09、ブランチ `feature/mc26.4`、PR #10）、0.3.0 で出した。直す所は `../Minecraft26.4移行ガイド.md` の 2章（ビルド設定）と 12章（この Mod で直す所。2026-12-06 に 26.4-rc-1 で調べた）。正式版で版の番号だけ確かめ直す。

### 16a 始める前に

- [x] 段階14・15 をコミットし、ブランチ `feature/stage15-preference` を PR にして、CI が ✔ になってから `main` にマージする（26.3 の最後の形を `main` に残す）。2026-12-09：まだ。`feature/mc26.4` は `feature/stage15-preference` から作った。2026-12-12：26.3 の形は別に残さず、`feature/mc26.4` と一緒に PR #10 で `main` に入れた
- [x] 26.4 のテンプレート（`../_ModTemplate`）と、26.4 正式版用の Fabric API・Mod Menu・YACL・Litematica・MaLiLib の版を確かめる（2026-12-09：Fabric API `0.169.2+26.4`・YACL `3.9.11+26.4-fabric`・Mod Menu `22.0.0-beta.2`。Litematica・MaLiLib の 26.4 版は Modrinth にまだ無い）
- [x] ブランチ `feature/mc26.4` を作る（2026-12-09）

### 16b ビルド設定

- [x] `gradle.properties`：`minecraft_version`・`fabric_api_version`・`modmenu_version`・`yacl_version`（2026-12-09）。`litematica_version`・`malilib_version` は 26.4 版が出てから
- [x] `fabric.mod.json`：`"minecraft": "~26.3"` → `~26.4`（2026-12-09）
- [x] `gradlew compileJava compileClientJava compileGametestJava` で、直す所を洗い出す（2026-12-09）

### 16c コードを直す（移行ガイド 12.2）

| ファイル | 直すこと |
| --- | --- |
| `GhostRenderer` | `LevelRenderContext` → `LevelSubmitContext` |
| `ModBlocks` | `SoundType.WOOD` → `BlockSoundSets.WOOD`（2か所） |
| `PlaceMarkerC2S` | `SoundEvents.WOOD_PLACE` → `SoundEvents.WOOD.placeSound()` |
| `BlueprintsCommand` | `SuggestionContext`・`CommandPermissionLevels`・`getBiome` の引数 |
| `DraftingDeskBlockEntity` | `getBiome` の引数 |
| `BuildMarkerBlockEntity` | `getUpdateTag` の引数の型 |
| `BlueprintComponent` | `ByteBufCodecs.fromCodec` を上限付きにする（`fromCodecTrusted` にしない。大きな設計図が通る上限にする） |
| `BookView` | `fromCodecTrusted` |
| `DraftingDeskScreen`・`MarkerScreen`・`BookScreen`・`PreviewProbeScreen` | `extract〜` の引数、`.visible` → `setVisible` / `isVisible()`（机 11・印 3・帳 4 か所。段階15 の評価のボタンも入る）。机の `mouseScrolled`（段階15 で足した評価のホイール）が今までどおり動くか |
| `DeskClientGameTest` ほか | `new KeyEvent` の引数、`b.visible` |

移行ガイドに無かった所（2026-12-09 に正式版で直した）：

| ファイル | 直したこと |
| --- | --- |
| `BlueprintsCommand` | AKGardenBreeding で 26.4 の起動時に落ちると分かった書き方を直した：`requires` に `Commands.hasPermission(...)` をそのまま渡す、引数を `StringArgument`・`LongArgument`（`net.minecraft.commands.arguments`）、補完を `SuggestionProviders.serverOnly` で包む。`getBiome(pos)` はそのまま通る |
| `SampleBlueprintFunction` | `Validatable.validate(ValidationContext)` に既定の中身が無くなったので、空の `validate` を足した |
| `AkBlueprintsClient` | `MenuScreens.register` → `BuiltInClientRegistries.MENU_SCREEN` への登録 |
| `BlockMesh` | `QuadInstance.getColor(int)` → `getColor()`（面ごとに色が1つになった） |
| `DraftingDeskScreen` | 確かめの小窓の後ろを `extractRenderState(g, -1, -1, …)` で描いていた所 → `g.extractWithoutMouse(() -> super.extractRenderState(g))` |
| `BlueprintComponent` | 上限は 26.3 の `fromCodec` と同じ `NbtAccounter::defaultQuota`（2MB）にした |

- [x] 上の表を直し、`build.bat` が通る（2026-12-09）
- [x] 段階15 で足したコード（評価のボタン・ホイール）も、同じ直し方で直っているか見る（2026-12-09）

### 16d 確かめる

- [x] `build.bat gametest`（単体テスト・サーバーのゲーム内テスト）（2026-12-09。17 件通った）
- [x] `gradlew runClientGameTest runClientGameTestMinimal`（画面を全部直すので、両方動かす）（2026-12-09。両方通った。机・小窓・評価の絵とゴーストの描画も見た）
- [ ] `gradlew runClientGameTest -Plitematica`（26.4 用の Litematica で書き出しを読めるか。T19）。26.4 用の Litematica・MaLiLib が出てから
- [ ] ゲームの中で：半透明の建物（ゴースト）が出る・しゃがんでホイールで回る（Mixin）・机と印の木の音・机の材料の組がバイオームで選ばれる・大きな設計図をクリエイティブの持ち物で動かしても切られない・`/ak_blueprints` の補完・机の評価（「−」「＋」・ホイール）

### 16e 文書の「26.3」を直す

- [x] `CLAUDE.md`（プロジェクト概要・コマンド・版の付け方の例）（2026-12-09）
- [x] `README.md`・`src/dist/README.txt`・`Docs/release/post-*.md`（動く環境・ファイル名）（2026-12-09）
- [x] `.github/ISSUE_TEMPLATE/bug_report.yml`・`.github/workflows/build.yml`・`build.bat`・`tools/version/bump.ps1`（例の版）（2026-12-09）
- [x] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に「Minecraft 26.4 に対応した（26.3 では動かない）」と書く（2026-12-09）
- [ ] 移行ガイドに、この Mod で新しく分かったことがあれば足す

## 段階17：遊んで直す その4（R81、design.md 2.21。0.3.0 で出した）

2026-12-10 にユーザーが決めた。

- [x] R81：大きくした案の欄に「設計図にする」「書き出す」を出し、その案を使う。下の2段目の同じボタンを無くす。`MakeBlueprintC2S` に案の番号を足す。T75（2026-12-10）
- [ ] ゲームの中で、大きくした案から設計図にする・書き出すを確かめる。分かりにくければ形を見直す（Q64）

## 段階18：ドーマーとガゼボ（R82・R83、design.md 2.22。0.3.0 で出した）

2026-12-11 にユーザーが決めた。

- [x] R82：遺伝子 `dormer_style` を足し、1 で出っ張るドーマーを作る（`HouseLayout`）。種類のデータ（小屋・パン屋・酒場・鍛冶屋・市場）と言語ファイル。T76（2026-12-11）
- [x] R83：洋風のガゼボ `garden_gazebo`（`Presets`。梁の下の飾り・てっぺんの飾り）。種類のデータ・言語ファイル・テストの種類の一覧。T77（2026-12-11）
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md` に書く（2026-12-11）
- [ ] ゲームの中で、ドーマーとガゼボの見た目を確かめる

## 段階19：使う材料を選ぶ・はじまりの様式（R84・R87、design.md 2.23。0.4.0 で出す予定）

2026-12-12 にユーザーが決めた。

- [x] `data/MaterialPicks`（所 → 材料の並び・保存の形）と、`PaletteDef` のしぼり方（色より優先）。T78（2026-12-12）
- [x] 机：`DeskState` に選んだ材料を持たせ、保存・設計図への写し・`pick`・`pick_clear` の操作。T79（2026-12-12）
- [x] 設計図：`BlueprintComponent` に `material_picks`、組み立て（`BuiltBlueprint`）で当てる。T80（2026-12-12）
- [x] 画面：「見た目」の小窓に「使う材料」のタブ（所のタブ・ブロックの絵の一覧・ページ・おまかせ・決める・戻る）。`DeskView` で送る。机の絵と案の説明も選んだ材料で組み立てる。クライアントのゲーム内テスト（`DeskClientGameTest`）に足した（2026-12-12）
- [x] 言語ファイル・README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md`（2026-12-12）
- [ ] ゲームの中で、材料を選んで建てられるか・小窓の見た目を確かめる
- [x] R87：はじまりの様式（`palette/starter.json`・`decoration/starter.json`・言語ファイル）。T10 の様式の一覧に足した（2026-12-13）
- [ ] ゲームの中で、はじまりの様式の見た目を確かめる

## 段階20：材料の箱から自動で建てる・印の場所（R85・R86、design.md 2.24。0.4.0 で出す予定）

2026-12-12 にユーザーが決めた。ブランチ `feature/r85-auto-build`。

- [x] R85：`core/build/AutoBuild`（置く順）と T81（2026-12-12）
- [x] R85：印の自動で建てる（箱を探す・材料を取る・壊して箱に入れる・まとめて置く・保存）。設定 `auto_build_speed`、`allow_instant_build` を外す。`MarkerView` と印の画面。T82（2026-12-12）
- [x] R86：印の場所 `marker_position`。T83（2026-12-12）
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md`・投稿の下書きに書く（2026-12-12）
- [ ] ゲームの中で、自動で建てるのと印の場所を確かめる

## 段階21：机で要る材料を見る・使わない材料（R88・R89、design.md 2.25・2.26。0.4.0 で出す予定）

2026-12-13 にユーザーが決めた。

- [x] `DeskMeshes` で要る材料を覚える。案に乗せた時の説明に5つまで、大きくした案の右に一覧（ホイールで送る）。言語ファイル。T84（`DeskClientGameTest`）（2026-12-13）
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md`（2026-12-13）
- [ ] ゲームの中で、一覧の見た目（GUI の大きさを変えた時も）を確かめる
- [x] R89：`MaterialPicks` に使わない材料（保存は `avoid_<所>`）、`PaletteDef` で外す（色の候補からも）、机の `avoid` の操作、`DeskView` で送る、画面（押すたびに使う → 使わない → 選ばない）。T85・T86。言語ファイル・README・`CHANGES.md`（2026-12-13）
- [ ] ゲームの中で、使わない材料の見た目と、押して変わる順が分かりやすいかを確かめる

## 段階22：AK Trade Expansion との連携（R90〜R92、design.md 8.1。0.4.0 で出す予定）

2026-12-13 にユーザーが ideas.md の I21 から決めた（ブランチ `feature/trade-expansion`）。Trade Expansion 側（村の建物を設計図の見た目で建てる仕組み `FacilityLook`、その設計書 N-13・S-9）は、Trade Expansion のブランチ `feature/blueprints-link` で作った。

- [x] `build.gradle`・`gradle.properties`：Trade Expansion の API を `compileOnly`（`trade_expansion_version`）。`-PtradeExpansion` で本体も読み込む。CI（`build.yml`・`release.yml`）は Trade Expansion の GitHub Release から API の jar を落とす
- [x] R90：見本の設計図の商品 9つ（`ak_trade_expansion/goods/sample_*.json`）
- [x] R91：設計士の事務所の定義（`ak_trade_expansion/facility/architect.json`）と構造物 5つ（`tools/structures/genarchitect.js`）、言語ファイル
- [x] R92：`world/BlueprintStructure`（設計図 → 構造物）、`compat/trade/TradeCompat`・`TradeIntegration`（`FacilityLook` の登録。事務所の無い市場では断る）
- [x] T87（`BlueprintServerTests`）・T88（`TradeDataTest`）・T89（`TradeServerTests`、`-PtradeExpansion` の時だけ中身を確かめる）。2026-12-13 に `runGameTest` を Trade Expansion ありとなしで流し、どちらも 20 件通った
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md`
- [x] Trade Expansion のこの仕組みの入った版を出して、`trade_expansion_version` をその版にする（0.6.0、2026-12-13。CI はその版の GitHub Release の API の jar を使う）
- [ ] ゲームの中で確かめる（`gradlew runClient -PtradeExpansion`）：事務所を建てる・見本の設計図を買う・設計図の見た目で倉庫などを建てる（看板の場所・扉の向き・大きい家）

## 段階23：屋根の形に幅を出す（R93〜R97・R104・R105、design.md 2.27。版は未定、0.4.0 の後）

2026-12-18 にユーザーが ideas.md の I67〜I71 から決めた。同じ日に、丸い屋根（I79・I80 → R104・R105）も足した。ゲームの中で見て「建物がシンプルすぎる」と感じたため。始める時に `main` からブランチ（例 `feature/stage23-roof`）を作る。Q65〜Q68・Q73 は【案】で作り、遊んで直す。

2026-12-18 に、ブランチ `feature/stage23-roof` で 23a〜23c を作った（単体テスト `RoofVarietyTest`）。作る時に決め直したこと（棟をずらす量・上限を付ける順・現代の家に丸い屋根を出さない）は design.md 2.27 の「作った時」。残りはゲームの中での確かめと、クライアントのゲーム内テスト。

### 23a 傾き・高さ・妻側の出（R93〜R95。手間 小）

- [x] R93：`Roof` の傾きの式を1つにまとめ、`pitch` 0 を「急」（2段で1マス）にする。`levels`・`leanTo`、とんがり・腰折れ・マンサードの扱い。T91
- [x] R93：`HousePlan`・`TowerPlan` などの `roof_pitch` の下を 0 にする（`gene` の下・`GeneSpec`・種類のデータの `min`）。らしさの出やすさ（Q65）
- [x] R94：遺伝子 `roof_cap` と、高さの表を切る所（`HousePlan.mergedRoof`）。T92
- [x] R95：遺伝子 `gable_eaves` と、屋根の長方形・横の余りの計算（`HousePlan`）。段の破風では 0。T93
- [x] 敷地の高さに入らない時、傾きを 1 に戻す・上限を付けるを先に試す（`fit_height`。上限は前の版の形を変えないよう、階を減らした後にした）

### 23b 棟をずらす・屋根の付け根（R96・R97。手間 中）

- [x] R96：遺伝子 `ridge_offset`。高さの表を寄せた棟から作る（切妻・反り屋根・段の破風、辺が 7 以上）。長い側の壁の上を短くする。窓にかかる時は寄せる量を減らす。T94
- [x] R97：遺伝子 `knee_wall`。`roofBase()` を上げ、間を壁にする。四隅の柱を伸ばす。T95

### 23b-2 丸い屋根（R104・R105。2026-12-18 に足した）

- [x] R104：`RoofShape.VAULT` と高さの表（切り口を円に。`roof_pitch` で弧の高さ）。妻側の壁。使わない遺伝子（上限・棟をずらす・ドーマー）を組み立てで無視する。T102
- [x] R104：小屋の作り（`roof_shape` 11）・納屋とガレージ（`roof_shape` 3）・温室の値を足す。出やすさ（Q73）
- [x] R105：ドームの高さの表を楕円にする（正方形では前と同じ）。小屋の作りの `roof_shape` に 12。棟の張り出しにもかける。T103
- [x] 机の屋根の形の一覧（R72）に2つを出す。屋根の形の名前を言語ファイルに足す（一覧は遺伝子の範囲から作るので、名前を足しただけ）

### 23c 仕上げ

- [x] 種類のデータ（小屋の作りを使う種類）に、足した遺伝子と、らしさ・効き目（design.md 2.27 の表）を書く
- [x] 案の説明の言語ファイル（`en_us.json`・`ja_jp.json`）
- [x] 前の版の設計図（足した遺伝子が無い）が、同じ格子になるのを確かめる（T93・T95）
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md` に書く
- [x] クライアントのゲーム内テスト `runClientGameTest runClientGameTestMinimal` を手元で動かす（屋根の形の一覧が長くなったため）（2026-12-18。通った）
- [ ] ゲームの中で、急な屋根・台形の屋根・妻側の出・ずらした棟・付け根を上げた屋根・かまぼこ屋根・建物のドームの見た目を確かめる。Q65〜Q68・Q73 を決める

## 段階24：家の平面の形を広げる（R98〜R103・R106・R107、design.md 2.28。版は未定、0.4.0 の後）

2026-12-18 にユーザーが ideas.md の I73〜I78 から決めた（I42 の一部も入れた）。L字・T字は R53 で出るが、出にくく、本当のL字にならないため。段階23 の後に作る（棟の屋根に段階23 の遺伝子を使うため）。Q69〜Q72 は【案】で作り、遊んで直す。

### 24a 位置・出・出やすさ（R98〜R100。手間 小）

- [x] R98：遺伝子 `wing*_pos`。`HousePlan` の張り出しの場所（角にそろえる）、重なる時に動かす・取る、塔・煙突とぶつかる時。T96
- [x] R99：遺伝子 `wing*_reach`。出の計算・`fit_site` で1つずつ下げる。長い棟の中の窓・明かり。T97
- [x] R100：`wing_count`・`wing*_height` の重みと、種類のデータの `weights`（らしさ）。T98

### 24b 正面の棟・棟の高さ（R101・R102。手間 中）

- [x] R101：`wing*_side` の 3（正面）。棟の屋根の向き、扉の読みかえ（Q69）、ポーチ・縁側・出窓を取る、印の場所、正面の余り。T99
- [x] R102：`wing*_height` の 2（1階低い）・3（1階高い）。直す決まり（1階建て・敷地・塔。Q72）、棟の中のはしご。T100

### 24c 机の「形」のタブ・平面の形を選ぶ（R103・R106・R107）

2026-12-18 に R106・R107 を足した（「形は止めたくないが、階の数は止めたい」）。24a・24b より先に作ってもよい（平面の形の列だけ、24a・24b の後）。

- [x] `KindSpec.withRanges`（範囲を狭める。出やすさは値ごとに残す）。T104（`GeneTest`）
- [x] 机の保存データ `fixed_shape`（列 → 番号）。列ごとの範囲の計算（階の数・大きさ・張り出しの数・煙突・ポーチ。design.md 2.28 の表）。新しい案を作る所（`fitToSite` を使う所）で範囲を狭める。選んだ時に今の案と親を範囲に収める。おまかせ・種類を変えた時に外す。T104（`DeskStateTest`）
- [x] `plan_shape` も `fixed_shape` に。形ごとの遺伝子のそろえ方（design.md 2.28 の表）、新しい案で変えない。平面の形を選んでいる時は張り出しの数を押せない。T101（`DeskStateTest`）
- [x] パケット：`DeskActionC2S` に `shape`、`DeskView` に `fixed_shape`
- [x] 画面：「見た目」の小窓のタブを「色・屋根」「形」「使う材料」にする。「形」のタブの列。選べない列は「この種類では選べない」。`DeskClientGameTest` に足す（T101・T105）
- [ ] 入らなくて箱にした時の案の説明

### 24d 仕上げ

2026-12-18 に 24a〜24d を作った（ブランチ `feature/stage23-roof`。テストは `WingShapeTest`・`DeskStateTest`・`GeneTest`）。残り：入らなくて箱にした時の案の説明、クライアントのゲーム内テストを手元で動かす、ゲームの中で確かめる。

- [x] 種類のデータ（小屋の作りを使う種類）に、足した遺伝子・値と、らしさ・効き目を書く
- [x] 言語ファイル（案の説明・小窓の名前）
- [x] 前の版の設計図（足した遺伝子が無い）が、同じ格子になるのを確かめる
- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md` に書く
- [x] クライアントのゲーム内テスト `runClientGameTest runClientGameTestMinimal` を手元で動かす（画面を変えたため）（2026-12-18。通った）
- [ ] ゲームの中で、L字・T字・コの字・十字・正面L字・高さの違う棟の見た目と、机で形・階の数・大きさなどを選ぶのを確かめる。Q69〜Q72・Q74 を決める

## 段階25：Litematica の設計図から始める（R108〜R110、design.md 2.29。版は未定、段階24 の後）

2026-12-18 にユーザーが決めた。「Litematica でゲームの中から取った建物の設計図をもとに、建物を育てたい」。取り込んだ建物にいちばん近い遺伝子を探し、そこから育てる。始める時に `main` からブランチ（例 `feature/stage25-import`）を作る。Q75〜Q79 は【案】で作り、遊んで直す。段階23・24 で遺伝子が増えた後に作る（当てられる形が増えるため）。

### 25a 読む（R108。手間 小）

- [x] `export/LitematicReader`：`LitematicWriter` の逆。領域をまとめる・負の `Size`・`Version` 6。知らないブロック。空気だけの外まわりと地面の段を外す（Q79）。T107

### 25b 比べる・探す（R109。手間 大）

- [x] `core/fit/ShapeClass`・`FitScore`：形の種類と点の付け方。外から見える面と、そのすぐ内側だけを数える。4つの向き
- [x] `fit/BlockShapes`：ブロック → 形の種類（タグと形で決める）。役割 → 形の種類
- [x] `core/fit/Measure`：敷地・`width`・`depth`・`foundation`・`floors`・`floor_height`・`roof_shape`・`roof_pitch`・`door_pos` を測る
- [x] `core/fit/GeneSearch`：始めの 16 案・山登り・3000 回か 98% で終わる（Q78）・似すぎをまとめて上位 4つ。乱数の種はファイルの中身から作る
- [x] T106：遺伝子の分かっている形を探し直して、どれだけ当たるか。まずここで、案A がうまく当たるかを確かめる（当たらなければ、比べ方・測り方を直してから先へ進む）（2026-12-18。小屋は平均 90%・塔は 97.5%。重ね方・扉の向き・探し方を直した。design.md 2.29「作ってみて決めたこと」。小屋の張り出しの多い家はまだ外れやすい）

### 25c 材料（R110。手間 中）

- [x] `fit/MaterialGuess`：役割ごとにいちばん多いブロック → 材料の組と材料の遺伝子、色（R63）。T108

### 25d 机につなぐ（R108〜R110。手間 中）

- [x] パケット `DeskImportC2S` とサーバーの確かめ（範囲に収める・`hidden` を断る）。「戻る」の記録（Q77）・親の記録・生まれ `imported`
- [x] 画面：「取り込む」ボタン・ファイルの一覧・種類を選ぶ（Q75）・探している間の進み具合と「やめる」・断る訳。裏の糸で探す（`LitematicImport`）
- [x] 案の説明に似ている度（`desc.ak_blueprints.origin.imported`）
- [x] 言語ファイル（`en_us.json`・`ja_jp.json`）
- [x] T109（`ImportClientGameTest`・サーバーのテスト `deskImportClamps`）（2026-12-18。どちらも通った）

### 25e 仕上げ

- [x] README・`src/dist/README.txt`・`CHANGES.md`・`CHANGES-short.md` に書く（作れないこと：元と同じ形にはならない・中や丸い形は写らない、も書く）
- [x] クライアントのゲーム内テスト `runClientGameTest runClientGameTestMinimal` を手元で動かす（画面を変えたため）（2026-12-18。通った）
- [ ] ゲームの中で、自分で建てた家・村の家・見本を Litematica で取って取り込み、似ている度と見た目を確かめる。大きい建物で遅すぎないか。Q75〜Q79 を決める

## 段階26：使う材料を範囲で選ぶ（R113、design.md 2.31。0.4.0 で出す予定）

ブランチ `feature/material-range-select`。

- [x] `MaterialPicks.withState`・`stateOf`（並びの順に当て、上限で止める）と T110 の単体テスト（2026-12-20）
- [x] 画面：左ドラッグ・右ドラッグ・Shift＋左クリック・ドラッグ中の色・「全部外す」・マスの説明。言語ファイル（2026-12-20）
- [x] `DeskClientGameTest` に足す（T110）
- [ ] ゲームの中で、ドラッグと Shift＋クリックが思ったとおりに動くか、GUI の大きさを変えても上の段のボタンが重ならないか確かめる

## 段階27：内装・部屋割り・斜面（R114〜R118、design.md 2.32。版は未定）

2026-12-20 にユーザーが ideas.md の I6〜I10 を進めると決めた。ブランチ `feature/stage27-interior`。最初は小屋だけ。Q80〜Q85 は【案】で作り、遊んで直す。

- [x] 27a：床の模様・中の明かり（R114）。遺伝子 `floor_pattern`・`inner_light`、役割 `FLOOR_ACCENT`・`CARPET`
- [x] 27b：内装の段階と家具（R115）。まとまり `interior`、遺伝子 `interior_level`、家具の役割、`Interior.furnish`
- [x] 27c：部屋の役割と家具の組（R116）。飾りの `furniture`・`bed`・`carpet`・`pot`、遺伝子 `room_theme`、同梱の飾りに書く
- [x] 27d：部屋割りと階段の形（R117）。遺伝子 `rooms`・`partition_dir`・`stair_shape`、仕切り、折り返し階段
- [x] 27e：斜面に合わせる（R118）。`GroundFill`、印に覚える、持った時の半透明、遺伝子 `ground_fill`、設定 `ground_fill_depth`
- [x] 言語ファイル・案の説明・README・`src/dist/README.txt`・`CHANGES*.md`
- [x] 単体テスト T111〜T116（`InteriorTest`・`GroundFillTest`）
- [ ] ゲームの中で、家具・部屋割り・折り返し階段・斜面と高床を見て直す（`gradlew runClient`）。Q80〜Q85 を決める

## 段階28：改築・世界に生える家・暗い床・村づくり（R119〜R122、design.md 2.33・2.34。版は未定）

2026-12-20 にユーザーが ideas.md の I15・I24・I37・I52 を進めると決めた。ブランチ `feature/stage28-village`。Q86〜Q93 は【案】で作り、遊んで直す。

- [x] 28a：暗い床に明かりを足す（R119）。`SealedLights.darkInside`、`Interior.fillDark`・`fillDarkInside`、机の説明
- [x] 28b：改築（R120）。`Renovation.merge`、印を設計図で右クリック、「元に戻す」、`HouseRecords`
- [x] 28c：世界に生える家（R121）。構造物・部品・`WorldHouses`、設計図帳の「生」ボタン、設定 `world_houses`
- [x] 28d：村づくり（R122）。道の印、`RoadNetwork`・`VillageGenes`・`VillagePlanner`・`VillageEvolver`、`VillagePlans`・`VillageService`、村づくりの画面、道の半透明の形
- [x] 言語ファイル・README・`src/dist/README.txt`・`CHANGES*.md`
- [x] 単体テスト T117・T118・T121〜T123、サーバーのゲーム内テスト T119・T120・T124
- [ ] ゲームの中で、改築の表示・世界に生える家（地形へのなじみ・出る数）・村づくり（道・並べ方・画面）を見て直す（`gradlew runClient`）。Q86〜Q93 を決める
- [ ] 村づくりを確かめたら、机の区画図（R55）と村の設計図を消す（Q93）

## 0.4.0 の公開

入るもの：段階19（R84・R87）・段階20（R85・R86）・段階21（R88・R89）・段階26（R113）・段階22（R90〜R92、AK Trade Expansion 0.6.0 以上との連携）と、扉のすぐ横に窓を置かない・屋根裏など入れない所に明かりを置く直し（PR #15）。版は中を上げる（`release.bat minor`）。設定 `allow_instant_build` は無くなった（段階20）。

- [ ] 段階19〜22 の「ゲームの中で確かめる」を済ませる（Trade Expansion との連携は `gradlew runClient -PtradeExpansion`）
- [ ] 0.3.0 のワールド（設計図・机・印がある）を開いて、壊れずに読めるか確かめる
- [ ] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に、段階19〜22 と直しがそろっているか確かめる
- [ ] `post-draft.md` に Trade Expansion との連携と、使う材料・使わない材料・要る材料の一覧を書く（自動で建てるは書いてある。`TODO.todo`）。README の「最新は 0.3.0」は公開してから直す
- [ ] クライアントのゲーム内テスト `gradlew runClientGameTest runClientGameTestMinimal` を手元で動かす（画面を変えたため）
- [ ] `release.bat minor` で 0.4.0 にし、zip とスクリーンショットを作る（ユーザーに確かめてから）
- [ ] 版・変更履歴・スクリーンショットをコミットして `main` に push し、タグ `v0.4.0` を push する（ユーザーに確かめてから）
- [ ] GitHub Releases を確かめ、クラフターズコロニーに出す

## 0.3.0 の公開（2026-12-12）

入るもの：段階14（R74）・段階15（R75〜R80）・段階16（Minecraft 26.4 への対応）・段階17（R81）・段階18（R82・R83）。版は中を上げる（`release.bat minor`。ワールド・設定・データパックの形はそのまま使える。机の前の版の「選ぶ」は +1 として読む）。Modrinth・CurseForge には、まだ出さない（0.2.0 の時の決まりのまま。出すならユーザーが決める）。

- [ ] ゲームの中で段階15 を遊び、好みに近づくか確かめる。重み・薄め方・±2 を直すか決める（Q57・Q58）。直すのは出す前でも後でもよい（ユーザーが決める）
- [ ] 0.2.0 のワールド（机に前の版の記録がある）を開いて、机が壊れずに開くか確かめる
- [x] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に、段階14・15・26.4 の分がそろっているか確かめる（2026-12-12。段階17・18 の分もある）
- [x] `post-draft.md`（版・対応・ファイル名・できること）、`README.md`・`src/dist/README.txt` の食い違いが無いか見る（2026-12-12。下書きの版を 0.3.0 にした。README の「最新は 0.2.0」は公開してから直す）
- [ ] 机の画面が変わった（評価のボタン）ので、`shots.bat` のスクリーンショットを見直す。評価を付けた机の絵を足すか決める。サムネイルを作り直すか決める
- [x] 段階16 の作業をコミットし、PR にして、CI が ✔ になってから `main` にマージする（2026-12-12、PR #10。段階17・18 も入った）
- [x] `release.bat minor` で 0.3.0 にし、zip とスクリーンショットを作る（ユーザーに確かめてから）（2026-12-12。スクリーンショットは Vulkan だと窓の大きさを変えた所で VK_ERROR_DEVICE_LOST で落ちたので、撮影だけ OpenGL にして撮り直した）
- [x] 版・変更履歴・スクリーンショットをコミットして `main` に push し、タグ `v0.3.0` を push する（2026-12-12）
- [x] GitHub Releases ができたのを確かめる（2026-12-12、「AK Evolving Blueprints 0.3.0」）
- [ ] クラフターズコロニーに出す（`post-draft.md`・`CHANGES-short.md`。`TODO.todo` の「0.3.0 を公開する」）

## 0.2.0 の公開（2026-12-06）

段階10 の後すぐには 0.2.0 にしない。0.2.0 にするのはもう少し後（2026-12-05 にユーザーが決めた）。同じ日に、段階11 と段階12 も 0.2.0 に入れると決めた（段階12 まで終えてから 0.2.0 にする）。2026-12-06 に段階13（R64〜R72）も入れると決め（Q48）、同じ日に公開の準備を始めた。

入るもの：段階10（R35〜R37・R43〜R48）・段階11（R49〜R52）・段階12（R53・R54・R56〜R63。R55 の村の区画図は `hidden` で出さない）・段階13（R64〜R72）。R73 は 0.3.0。Modrinth・CurseForge にはまだ出さない（2026-12-06 にユーザーが決めた）。

- [x] `min_difference` を見直す（遺伝子が増えるため。design.md 2.1）：既定 2 のまま（2026-12-05。段階12 の後も 2 のまま）
- [x] 見本の設計図に、足した遺伝子（`detail` など）を書くか決める：書かない（既定の値。見本の見た目は 0.1.0 と同じ。2026-12-05）
- [x] README・`src/dist/README.txt`・`post-draft.md`・`CHANGES*.md` に、段階10〜13 の分を書く（2026-12-06。変更履歴は「追加」「変更」「修正」に並べ直した）
- [x] `Docs/release/post-draft.md` に操作方法（机の画面・設計図と建築の印）を書き足し、版を 0.2.0 にした（2026-12-06）
- [x] `build.bat`（単体テスト・jar）が通る（2026-12-06）
- [x] 段階13 の作業をコミットし、ブランチ `feature/stage12-shapes` を PR にして、CI が ✔ になってから `main` にマージする（2026-12-06。PR #9。使い終わったブランチは消した）
- [x] クライアントのゲーム内テスト `runClientGameTest runClientGameTestMinimal` を手元で動かす（2026-12-06。通った）
- [ ] ゲームの中で一通り遊んで確かめる（段階13 の「ゲームの中で遊んで確かめる」）
- [x] `release.bat minor` で 0.2.0 にし、zip とスクリーンショットを作る（2026-12-06。スクリーンショットは撮り直した物を使う）
- [ ] サムネイルを作り直すか決める（見本の家や机の画面が変わった時だけ。`tools/thumbnail/thumbnail.ps1`。0.2.0 では 0.1.0 の物のまま）
- [x] 版・変更履歴・スクリーンショットをコミットして `main` に push し、タグ `v0.2.0` を push する（2026-12-06）
- [x] `gh release view v0.2.0` で GitHub Releases と付いたファイルを確かめる。クラフターズコロニーに出す（`post-draft.md`・`CHANGES-short.md`）（2026-12-06）

## 最初の公開（0.1.0）

2026-12-05 に公開した（GitHub Releases とクラフターズコロニー）。

- [x] README.md・`src/dist/README.txt`・`Docs/release/post-draft.md` の「できること」「遊び方」「設定」を書く（2026-12-05）
- [ ] `Docs/release/post-modrinth.md`・`post-curseforge.md` の英語と日本語、`post-github.md` を書く（英語は Claude に訳してもらう。2026-12-05 にテンプレートから足した）
- [x] `PostScreenshots`（`src/gametest`）を、Mod の見どころを撮るように書きかえる（2026-12-05：机の画面 6案・9案、持った時の半透明、建てる途中、見本の家の並び、設計図帳の 6枚）
- [x] サムネイル（`tools/thumbnail/thumbnail.ps1` → `Docs/release/Screenshot/thumbnail.png`）。版の数字は入れない（版ごとに作り直さなくてよいように。2026-12-05 に決めた）
- [x] `release.bat` で配布用の zip とスクリーンショットを作る（2026-12-05。リポジトリを公開にし、タグ `v0.1.0` で GitHub Releases を作った。クラフターズコロニーに出した）

## 後の版（[ideas.md](ideas.md) の案）

最初の公開の後に、[ideas.md](ideas.md) の案（I1〜。もとの「後で」の要件 R26〜R32 も入っている）からどれを作るか決める。R33（Litematica に書き出す）は段階8にし、最初の公開に入れる（2026-12-05）。I23・I25・I3・I11 は R34〜R37 にし、段階9・段階10 にした（2026-12-05）。I40・I35・I34・I41・I33・I39 は R43〜R48 にし、段階10 に足した（2026-12-05）。I1・I2・I5 は R49〜R52 にし、段階11 にした（2026-12-05）。I4・I12・I17・I29・I32・I38・I43〜I48 は R53〜R63 にし、段階12 にした（2026-12-05）。I59・I60 は R82・R83 にし、段階18 にした（2026-12-11）。I21（AK Trade Expansion との連携）は R90〜R92 にし、段階22 にした（2026-12-13）。I67〜I71（屋根の形に幅を出す）は R93〜R97 にし、段階23 にした（2026-12-18）。I73〜I78（家の平面の形を広げる）は R98〜R103 にし、段階24 にした（2026-12-18）。Litematica の設計図から始める（R108〜R110）は、ideas.md を通さずに決め、段階25 にした（2026-12-18。形や飾りを部品にする案は I82）。
