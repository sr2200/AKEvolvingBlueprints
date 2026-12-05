==============================================================
 AK Evolving Blueprints  バージョン @VERSION@
 Minecraft Java Edition 26.3 / Fabric
==============================================================

選んで育てる、建物の設計図の Mod

 - TODO：できることを箇条書きで書く（配布ページ・README と同じ内容にする）


■ 動作環境
 - Minecraft Java Edition 26.3
 - Fabric Loader 0.20.1 以上
 - Fabric API（必須）
 - Java 25 以上（Minecraft のランチャーに含まれています）
 - Mod Menu と YetAnotherConfigLib（YACL）（任意。入れるとゲーム内の設定画面が使えます）
 - Litematica（任意。この Mod で書き出した設計図ファイル .litematic を読み込めます。書き出すだけなら要りません）
 - シングルプレイ・マルチプレイ（サーバーとクライアントの両方に入れてください）


■ 導入方法
 1. Fabric Loader をインストールし、Minecraft 26.3 の Fabric の起動構成を作る
 2. Fabric API を mods フォルダに入れる
 3. この zip の中の ak_blueprints-@VERSION@.jar を mods フォルダに入れる
    （古いバージョンの jar（ak_blueprints-*.jar）が mods フォルダにあれば、先に消してください）
 4. （任意）Mod Menu と YACL を mods フォルダに入れる
 5. Fabric の起動構成で Minecraft を起動する

 mods フォルダの場所（Windows の既定）：%APPDATA%\.minecraft\mods


■ 遊び方（かんたんに）
 - TODO：遊び方を書く


■ 設定
 - 設定ファイル：.minecraft\config\ak_blueprints.json
   （初回起動時に全項目が書き出されます。サーバーではサーバーの config フォルダ）
 - Mod Menu と YACL を入れていれば、Mod 一覧の「設定」ボタンから変更できます

   candidate_count            （既定 6）    1つの世代の案の数（4・6・9）
   wild_candidate_chance      （既定 0.1）  次の案のうち1つが野生の案になる確率（0〜1。0 で出ない）
   min_difference             （既定 2）    案どうしの違いの最小（値の違う遺伝子の数。0〜10）
   min_visible_difference     （既定 3）    案どうしの見た目の違いの最小（違うブロックの割合 %。0〜30。0 で比べない）
   history_limit              （既定 50）   机が覚える世代の数（「戻る」「最初へ」。0〜200）
   max_width・max_depth       （既定 15）   机で選べる敷地の幅・奥行きの最大（5〜31）
   max_height                 （既定 30）   机で選べる敷地の高さの最大（8〜64）
   paper_cost                 （既定 1）    設計図にする時の紙の数（0〜16）
   completion_ratio           （既定 1.0）  完成とする、合っているブロックの割合（0.5〜1）
   keep_marker_after_complete （既定 false）完成した後も建築の印を残す
   allow_instant_build        （既定 false）サバイバルでも「一度に建てる」を使える（材料は使う）
   favorite_limit             （既定 30）   設計図帳のお気に入りの数（0〜200。0 で使わない）
   sample_loot_chance         （既定 0.15） 宝箱に見本の設計図が入る確率（0〜1。0 で入らない）
   ghost_opacity              （既定 0.5）  半透明の形の濃さ（0.1〜1。自分の画面だけ）
   ghost_distance             （既定 48）   印のまわりの半透明を出す距離（8〜128。自分の画面だけ）


■ 注意
 - ワールドのバックアップを取ってから導入してください
 - 開発中のバージョンです。不具合があれば配布ページでお知らせください


■ ライセンス
 GNU Lesser General Public License v2.1（LGPL-2.1-only）
 全文は同梱の LICENSE を参照してください。

 このファイルの内容は、配布ページの説明と同じです。最新の情報は配布ページを確認してください。
