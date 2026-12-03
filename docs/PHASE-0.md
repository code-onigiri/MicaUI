# Phase 0 技術検証

## 対象の決定

Minecraft **1.21.1**、NeoForge **21.1.268**、JDK **21**、Gradle **9.2.1**、ModDevGradle **2.0.148**。NeoForge の非 beta 版を公式 1.21.1 MDK に合わせた。Wrapper の配布 ZIP は SHA-256 を固定した。Mojang マッピングを使用する。将来の Minecraft バージョンに移行する場合は、Slot の変換とコンテナの入力・描画経路を再確認する。特に 1.21.9 以降は GUI 描画が変わっているため、今回の統合をそのまま移す前提にしない。 [公式 MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle) · [NeoForge 配布](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/) · [1.21.9 移行資料](https://docs.neoforged.net/primer/docs/1.21.9/)

1.21.1 には Mekanism 10.7.19.85、Immersive Engineering 12.4.2-194、EMI 1.1.24、JEI 19.76.1 系の NeoForge 配布がある。配布元で対象ゲームと Loader を照合した。JEI の確認例は beta。Phase 0 の基準をこの組み合わせに絞り、各 Mod を使った連携テストは後続フェーズに置く。 [Mekanism](https://modrinth.com/mod/mekanism/versions?g=1.21.1&l=neoforge) · [Immersive Engineering](https://modrinth.com/mod/immersiveengineering/versions?g=1.21.1&l=neoforge) · [EMI](https://modrinth.com/mod/emi/versions?g=1.21.1&l=neoforge) · [JEI](https://modrinth.com/mod/jei/versions?g=1.21.1&l=neoforge)

## ソースと既存実装で確認したこと

- **Screen と描画**。NeoForm が生成した 1.21.1 の `Screen`、`AbstractContainerScreen`、`GuiGraphics` と NeoForge のパッチを確認した。コンテナは背景、スロット、カーソル上のアイテムを描画する。標準ボタンは `GuiGraphics.blitSprite` で GUI アトラスを参照し、スプライトのメタデータで stretch、tile、nine-slice が指定できる。サンプルは標準ボタン、Minecraft フォント、共通の矩形描画を組み合わせる。 [NeoForge Screens](https://docs.neoforged.net/docs/1.21.1/gui/screens/) · [コンテナパッチ](https://github.com/neoforged/NeoForge/blob/1.21.1/patches/net/minecraft/client/gui/screens/inventory/AbstractContainerScreen.java.patch)
- **Slot とクリック**。生成ソースの `Slot`、`AbstractContainerScreen`、`AbstractContainerMenu`、`ServerGamePacketListenerImpl` を確認した。`findSlot` は private で `Slot.isActive()` と座標を使い、16 px のアイテム面に左右上下 1 px を加えて判定する。Menu が付ける `Slot.index` は描画座標から独立している。サーバーは現在の Menu ID、`stillValid`、スロット範囲を確認し、実処理は `clicked` が実行する。Quick Move は Menu 側の `quickMoveStack` が移動順を決める。 [NeoForge Menus](https://docs.neoforged.net/docs/1.21.1/gui/menus/)
- **Capability と同期**。NeoForge 1.21.1 の `Capabilities.ItemHandler`、`FluidHandler`、`EnergyStorage` を拡張時の接続先とする。Menu の標準スロット同期をアイテムに使い、機械固有の状態や操作を追加する際は `RegisterPayloadHandlersEvent`、`PayloadRegistrar`、`StreamCodec` を使う。制限付きの操作はサーバーの現在の Menu、対象、所有者、権限、数値を検証する。 [Capabilities](https://docs.neoforged.net/docs/1.21.1/inventories/capabilities/) · [Payload 登録](https://docs.neoforged.net/docs/1.21.1/networking/payload/)
- **Mekanism**。MIT ライセンスの 1.21.x ソースを閲覧した。`GuiWindow` は位置とドラッグを管理し、`IVirtualSlot` は表示座標の供給元と所属ウィンドウを参照する。`GuiMekanism` は最前面と仮想スロットの所有関係を確認して操作先を解決し、`GuiVirtualSlot` は仮想位置に描画を行う。MicaUI ではこれと独立に、単一の座標スナップショットを Vanilla の描画と入力へ反映する方式を試した。 [GuiWindow](https://github.com/mekanism/Mekanism/blob/4255aa7156dace1dd379c8bc6d52ab0275bd659c/src/main/java/mekanism/client/gui/element/window/GuiWindow.java) · [GuiMekanism](https://github.com/mekanism/Mekanism/blob/4255aa7156dace1dd379c8bc6d52ab0275bd659c/src/main/java/mekanism/client/gui/GuiMekanism.java) · [GuiVirtualSlot](https://github.com/mekanism/Mekanism/blob/4255aa7156dace1dd379c8bc6d52ab0275bd659c/src/main/java/mekanism/client/gui/element/slot/GuiVirtualSlot.java) · [IVirtualSlot](https://github.com/mekanism/Mekanism/blob/4255aa7156dace1dd379c8bc6d52ab0275bd659c/src/main/java/mekanism/common/inventory/container/slot/IVirtualSlot.java) · [ライセンス](https://github.com/mekanism/Mekanism/blob/4255aa7156dace1dd379c8bc6d52ab0275bd659c/LICENSE)

| 候補 | 1.21.1 と保守状況 | 参考にする点 |
| --- | --- | --- |
| owo-ui | MIT。NeoForge 用 `1.21-Neo` ブランチと 1.21.1 向け beta 配布を確認 | コンポーネントを組み合わせる API とゲーム画面への接続。 [ソース](https://github.com/wisp-forest/owo-lib/tree/1.21-Neo) · [配布](https://modrinth.com/mod/owo-lib/versions?g=1.21.1&l=neoforge) |
| LDLib2 | LGPL-3.0。NeoForge 向け 1.21.1 リリースと更新中の `1.21` ブランチを確認 | Taffy ベースのレイアウト、スタイル、同期と任意の Compose モジュール。実クライアントでの UI テストも参考になる。 [ソース](https://github.com/Low-Drag-MC/LDLib2/tree/1.21) · [配布](https://modrinth.com/mod/ldlib/versions?g=1.21.1&l=neoforge) |
| ModularUI | LGPL-3.0。CleanroomMC の元リポジトリはアーカイブ済み。Modern には更新中の `1.21.1` ブランチがある | Widget ツリーと、コンテナ同期を伴う FluidSlot 等の宣言。元プロジェクトと現代版は対象を区別した。 [元ソース](https://github.com/CleanroomMC/ModularUI) · [現代版ソース](https://github.com/GregTechCEu/ModularUI-Modern/tree/1.21.1) |
| FactoryAPI | MIT。1.21.1 向け NeoForge リリースを確認 | リソースパックとコードから既存画面に適用できる UI Definitions。 [ソース](https://github.com/Wilyicaro/FactoryAPI) · [配布](https://modrinth.com/mod/factory-api/version/1.21.1-2.2.9-neoforge) |

試作は外部 GUI エンジンへの依存を置かなかった。ゲームなしで実行する最小経路を固定でき、座標・描画・入力の一致を直接検証できる。自前レイアウトでは Flex や Grid のエッジケースとテストを継続して保守するコストがかかる。Phase 1 でサイズ制約と余剰領域の分配を追加し、外部エンジンを採用するなら JVM 単体実行、配布条件、クロスプラットフォーム性を再評価する。

## 実装と責任境界

| 試作 | 実装 |
| --- | --- |
| A — Headless | Panel、Label、Button、Row、Column、Slot、ProgressArrow。整数座標で Measure と Arrange を実行し、システムフォントとアイテムの代替絵で PNG を生成。Widget ID、親、ウィンドウ、座標、表示状態、スロット ID を JSON に出力。 |
| B — NeoForge | `/micaui_demo` でサーバーの Menu を開く。Minecraft のフォントと標準ボタンスプライトで描画し、`AbstractContainerScreen` でカーソル・ツールチップ・アイテム操作を処理する。サーバー上の Quick Move はプレイヤー在庫から入力、機械スロットからプレイヤー在庫の順。 |
| C — Floating Slot | ドラッグ可能な浮動ウィンドウを表示。スクリーン上のスロット枠から `leftPos/topPos` を引き、枠の内側 1 px を `Slot.x/y` に投影する。前面の矩形がスロットに部分的に重なった場合、スロット全体の描画・入力を遮断する。 |
| D — 共通定義 | `WasherUi` と `UiSession.Frame` を両環境で共有する。Core がレイアウトとヒット領域、`Painter` が共通の描画契約、NeoForge 側がネイティブのアイテム表示とネットワーク同期を担当する。 |

- 座標フィールドが `final` なので Access Transformer で `Slot.x/y` の 2 箇所を変更した。クライアント Menu のスロット座標だけを書き換える。候補だった `findSlot` の公開化や Mixin は、Vanilla の 18 px ヒット領域と試作の枠が一致するため不要になった。スロット ID、サーバーのインベントリ、パケット形式は Vanilla に従う。
- アイテムドラッグとウィンドウドラッグは別の入力所有者を持つ。アイテムジェスチャー中はウィンドウ操作を受け付けず、リサイズや Esc でジェスチャーを取り消せる。ウィンドウの上での操作を画面外のドロップとして扱わない。
- シフト・ダブルクリックの全スロット走査はクライアント側で非表示スロットへのクリックを除外する。通常のダブルクリック収集はサーバー側で別スロットも走査するため、試作のサービススロットは Menu のポリシーで一括収集対象外にした。直接クリックによる操作は可能。可視性はローカル UI 情報であり、サービススロットの操作権限は Menu が所有者に付与する。
- 対象スロットの表示位置だけを変えるため、移動時に再登録や ID の振り直しは発生しない。描画には Vanilla のスロット処理を再利用できる。部分クリップ、スクロール内の実スロット、半透明オーバーレイ、任意のネイティブ描画の順序制御が必要になった時点で、描画とヒット判定のフックを再評価する。
- `core`、`headless`、`neoforge` の 3 モジュールに絞った。共通描画には命令バッファを持たず `Painter` を使う。Widget・Layout の公開 SPI と独立した Kotlin DSL は後続で設計する。現時点の Java API は試作であり、ライブラリの公開ライセンスは未決定。Minecraft や他 Mod のコード・テクスチャは同梱していない。

## ビルド・Headless 検証

- 進捗矢印は Minecraft 1.21.1 のかまど GUI の下地と進捗スプライトに対応する。幅 24、高さ 16 GUI px で、塗り幅は左から切り上げる。ゲーム内はリソースマネージャー経由で描画する。Headless でも、指定されたローカルの公式クライアント JAR から同じ画像を読み取れる。未指定時は近似描画を使い、JSON に記録する。45% の描画が左から 11 px になることを回帰テストに加え、Headless と実ゲームの両方で矢印の画像が公式テクスチャの合成結果とピクセル単位で一致することを確認した。
- Headless の見本では Info と Service をメインウィンドウの右側に置き、39 個すべてのスロットを表示する。ローカルのクライアント JAR を指定した場合、ASCII フォントの字幅と描画位置を Minecraft に合わせる。保存済みの実ゲーム画像を比較し、見出し・インベントリラベル・ボタンの文字位置の一致を確認した。アイテム個数は右下に揃え、1 個の場合は数字を省く。スロットが実際に重なった場面での入力遮断は共通レイアウトで処理する。 比較画像では実ゲームの Info と Service を同じ座標に移動し、854×480・GUI 倍率 2 で 3 ウィンドウと 39 スロットの位置が一致することを照合した。
- Headless の標準ボタンは、ローカルのクライアント JAR を指定すると 1.21.1 のボタンスプライトを使う。3 px の縁を確保し、中央と辺をタイル描画する。保存済みゲーム画像との比較で、両ボタンの縁と下地は一致した。文字の位置も一致していたが、ゲーム内はライトマップで文字と影がわずかに暗くなる。Headless に明るいオーバーワールドのライトマップ値を適用すると、両ボタン、見出し、入力の個数表示「32」が一致した。ウィンドウ内 150,356 ピクセルのうち、差が残る 1,408 ピクセルはアイテムのサンプル表示がある 3 スロットに収まる。
- 全モジュールの `build` と `:headless:preview` が成功した。`-PheadlessOnly` でも JUnit とプレビュー生成を再実行した。JAR に Mod メタデータ、Access Transformer、NeoForge 側の画面、共有 Core を含むことを検査した。
- JUnit は 8 件成功。行レイアウトとキャッシュ、ウィンドウの重なりと Esc、部分的に覆われたスロットの入力遮断、ドラッグ中の座標とスロット ID、リサイズ、重複スロット拒否を検証した。Headless テストは同じ環境で 2 回実行した PNG と JSON のバイト一致を検証した。
- Java2D の 854×480 PNG を目視し、JSON をパースした。論理サイズは 427×240、倍率 2、ウィンドウ 3 件、Widget 56 件。システムフォント、ボタン、アイテムの差は `PREVIEW_APPROXIMATION` として出力する。
- Cloud に最初からあった Java 21 ランタイムには通常の JDK ツールが揃っておらず、NeoForm の再コンパイルが失敗した。Temurin JDK 21 を一時領域に展開し、Gradle に Cloud の HTTP プロキシと OS の CA ストアを設定して解消した。Gradle の依存設定と開発ランのソースセット設定も修正した。環境固有の設定はリポジトリに含めていない。

## 実ゲーム検証

NeoForge 開発クライアントを Xvfb と Mesa llvmpipe で起動し、ローカルの統合サーバーで検証した。初回は試験ワールドでコマンドが無効だったため、作業用ワールドだけで有効にした。最初の収集テストはモブの影響で中断したため、クリエイティブで操作を再実行した。外部認証サービスへ接続できないログと初回の音声デバイスエラーが出た。ローカルの描画と操作は実行できた。

1. `/micaui_demo` で開き、プレイヤーのホットバーのインゴット 32 個を Shift クリックで入力に移した。
2. Service を開いて入力スロットを覆い、背面の位置をクリックした。Service をドラッグして移動すると、入力に同じ 32 個が表示された。背面のボタン文字が透ける不具合を発見し、ネイティブ描画の深度をウィンドウごとに設定した。再起動後、文字が漏れていた領域のピクセルが均一な背景色になることを確認した。
3. Info と Service を同時表示し、入力を右クリックで 16 個ずつに分け、移動後の Service に 16 個を置いた。数字キーで第 2 ホットバーと往復交換した。854×480 から 910×550 にリサイズしても実アイテムは Service に追従した。Service を閉じて旧位置をクリックし、開き直して 16 個が残っていることを確認した。
4. Esc で二つの浮動ウィンドウを閉じた。16 個をインベントリの二つの枠へ 8 個ずつドラッグ分配し、ダブルクリックで 16 個に戻した。一括収集で隠れた Service の 16 個は移動しなかった。画面を閉じて再度開き、プレイヤーに合計 32 個が返っていることを確認した。
5. 分配のドラッグ中に Esc を押して取り消すと、分配先は空のままでカーソル上に 32 個が残った。続けて Esc で Service を閉じ、32 個をホットバーに戻せた。

専用サーバーでの複数接続、切断時の回収、タッチスクリーン、他 Mod との同時動作、配布 JAR の通常ランチャーへの導入は未検証。流体移送と独自の同期は後続フェーズで実装して検証する。

## Phase 1 への移行

共通レイアウト、Headless 描画、Vanilla の実スロットを使った複数ウィンドウで Phase 1 に進める根拠を得た。現状の遮蔽規則は不透明な矩形ウィンドウと全体表示のスロットに対応する。部分クリップやスクロール、レイヤーをまたぐ描画を導入した時点で、同じ座標・可視性が描画、ヒット判定、Vanilla の操作継続に適用されるかを再検証する。

1. UI 定義の公開境界を安定化し、幅・高さ制約、Flex の伸縮と丸め、基本 Grid、フォーカスとキーボード操作を追加する。
2. テーマ寸法とフォント計測を分離し、同一論理サイズで Minecraft と Headless の座標差分を調べる。標準 Widget と同じ拡張口からサンプル Widget を実装する。
3. 今回の動的スロットの操作手順を反復可能なゲーム内テストへ移し、専用サーバーの複数プレイヤー、切断と再接続を加える。
4. Furnace 相当の実 Menu、型付き Binding、Capability 読み取りへ進む。その後、Java API と同じ UI 定義を生成する Kotlin DSL を独立モジュールに実装する。
