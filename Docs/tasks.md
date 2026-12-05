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

## 段階9：しゃがんでホイールで向きを変える（R34、design.md 2.8）

2026-12-05 に決めた。design.md 2.8 の手順1に書いてあって作っていなかった所を、最初の公開（0.1.0）の前に作る【案】（Q24）。

- [x] 26.3 の `MouseHandler` のホイールの処理（メソッドの名前と引数）を確かめる（2026-12-05：`onScroll(long window, double xOffset, double yOffset)`。量をためる `ScrollWheelHandler` を中に持つ）
- [x] `BuildGhosts` の向きを変える処理を、回す向き（+1・−1）を受け取る形にする（空中で使う時と共通）
- [x] クライアントの Mixin（`client/mixin/MouseHandlerMixin`）を足し、`ak_blueprints.client.mixins.json` に書く
- [x] 設計図のツールチップ・言語ファイル 2つに「しゃがんでホイール」を書く
- [x] README・`src/dist/README.txt`・投稿ページの下書きの「遊び方」に「しゃがんでホイール」を書く（2026-12-05 に遊び方といっしょに書いた）
- [x] テスト T33。`runClientGameTest`・`runClientGameTestMinimal` を手元で動かす
- 結果：`MouseHandler.onScroll` の入口で止めずに、`getNextScrollWheelSelection` の呼び出しだけを `@WrapOperation` で包んだ。量をためる所・画面・観戦はバニラのまま。2つのテストは 2026-12-05 に通った
- [x] `CHANGES.md`・`CHANGES-short.md` の「未リリース」に書く

## 段階9b：遊んで直す（R38〜R42、design.md 2.14）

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

## 段階10：見た目を良くする・案の説明（R35〜R37・R43〜R48）（2026-12-05 に作った。ゲームの中での確かめが残る）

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
- [ ] 遺伝子の値の名前の翻訳キー（R35 でいっしょに書く）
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

## 段階11：種類を増やす・付ける物（R49〜R52、design.md 2.16）

2026-12-05 に設計を書いた（ideas.md の I1・I2・I5。噴水・水車小屋も足した）。同日に 11a（土台）・11b（小さな種類）・11c（大きな種類）・11d（付ける物）を作った。出す版は【案】0.3.0（Q30）。段階10 のゲームの中での確かめが済んでから始める【案】。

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
- [ ] Q34 を決める（見本・進捗）。見本を足すなら `sample/` に書く
- [ ] README・`src/dist/README.txt`・投稿の下書き・`CHANGES*.md` の「未リリース」に書く
- [ ] スクリーンショット（`PostScreenshots`）に新しい種類と塔つきの家を足すか決める

## 次の公開（0.2.0）のまとめ

段階10 の後すぐには 0.2.0 にしない。0.2.0 にするのはもう少し後（2026-12-05 にユーザーが決めた）。いつ出すか、ほかに何を入れるかは後で決める。下の [x] は段階10 の分。公開する前に、それまでに足したものも書き足す。

- [x] `min_difference` を見直す（遺伝子が増えるため。design.md 2.1）：既定 2 のまま（2026-12-05）
- [x] README・`src/dist/README.txt`・`post-draft.md`・`CHANGES*.md` に書く（R43 で前の設計図の窓が動くことも）（2026-12-05。Modrinth・CurseForge の下書きは 0.1.0 の分からまだ）
- [x] 見本の設計図に、足した遺伝子（`detail` など）を書くか決める：書かない（既定の値。見本の見た目は 0.1.0 と同じ。2026-12-05）
- [ ] スクリーンショット・サムネイルを撮り直す（R48 で既定の敷地が変わるため。公開の前に1回でよい）
- [ ] 段階10 の後に足したものを、README・説明書・投稿の下書き・`CHANGES*.md` に書き足す

## 最初の公開（0.1.0）

2026-12-05 に公開した（GitHub Releases とクラフターズコロニー）。

- [x] README.md・`src/dist/README.txt`・`Docs/release/post-draft.md` の「できること」「遊び方」「設定」を書く（2026-12-05）
- [ ] `Docs/release/post-modrinth.md`・`post-curseforge.md` の英語と日本語、`post-github.md` を書く（英語は Claude に訳してもらう。2026-12-05 にテンプレートから足した）
- [x] `PostScreenshots`（`src/gametest`）を、Mod の見どころを撮るように書きかえる（2026-12-05：机の画面 6案・9案、持った時の半透明、建てる途中、見本の家の並び、設計図帳の 6枚）
- [x] サムネイル（`tools/thumbnail/thumbnail.ps1` → `Docs/release/Screenshot/thumbnail.png`）。版の数字は入れない（版ごとに作り直さなくてよいように。2026-12-05 に決めた）
- [x] `release.bat` で配布用の zip とスクリーンショットを作る（2026-12-05。リポジトリを公開にし、タグ `v0.1.0` で GitHub Releases を作った。クラフターズコロニーに出した）

## 後の版（[ideas.md](ideas.md) の案）

最初の公開の後に、[ideas.md](ideas.md) の案（I1〜。もとの「後で」の要件 R26〜R32 も入っている）からどれを作るか決める。R33（Litematica に書き出す）は段階8にし、最初の公開に入れる（2026-12-05）。I23・I25・I3・I11 は R34〜R37 にし、段階9・段階10 にした（2026-12-05）。I40・I35・I34・I41・I33・I39 は R43〜R48 にし、段階10 に足した（2026-12-05）。I1・I2・I5 は R49〜R52 にし、段階11 にした（2026-12-05）。
