# MicaUI

Minecraft 1.21.1 / NeoForge 向け宣言的 GUI ライブラリです。Ore Washer デモは、共通の Java Builder 定義からゲーム内のコンテナ画面と Headless プレビューを作ります。

## 実行

JDK 21 が必要です。Windows では `gradlew.bat` を使います。初回に Gradle と依存関係を取得します。

```sh
./gradlew build
./gradlew -PheadlessOnly :core:test :headless:test :headless:preview
./gradlew -PheadlessOnly :headless:previewWasherFixture
./gradlew -PheadlessOnly :headless:previewFurnace
./gradlew -PheadlessOnly :headless:previewResources
./gradlew -PheadlessOnly :headless:previewRelayout
./gradlew :neoforge:runClient
```

- プレビューは `headless/build/micaui/washer/screenshot.png` と `layout.json` に出力します。JSON の `windows` は奥から手前の順です。Widget の `visible` は描画対象かどうかを示します。スロットでは入力可能かどうかにも対応します。
- 既定の Washer プレビューは、空のインベントリと閉じた追加ウィンドウで始まります。仮アイテムと開いたウィンドウを確認するときは `:headless:previewWasherFixture` を使います。
- Gradle のプレビューは、NeoForge のキャッシュまたは通常の Minecraft インストールに 1.21.1 のクライアント JAR があれば、そこから標準ボタン・かまどの矢印・ASCII フォントを読み取ります。`-PminecraftClientJar=/path/to/1.21.1.jar` で明示的にも指定できます。見つからない場合は近似描画し、`-PmicauiApproximate` でも近似描画を選べます。ASCII 以外はシステムフォントによる近似です。
- Java から `Preview.render` を使う場合は、最後の引数にクライアント JAR の `Path` を渡すオーバーロードで同じアセットを利用できます。省略した場合は近似描画です。独自 UI のスロットには、プレビュー用のアイテムを自動挿入しません。
- Minecraft ではワールドに入り、チャットで `/micaui_demo` を実行します。手持ちのアイテムを入力・サービススロットに移せます。`Service`、`Info` と右側の `S` タブでウィンドウを開き、タイトルバーで移動し、`x` または Esc で閉じます。Service は右下をドラッグしてサイズを変更でき、タイトルバーの `p` で位置を固定できます。`Dialog` と `Menu` は Modal と Popup を試せます。
- 通常のかまどを見ながら `/micaui_furnace` を実行すると、実際の精錬と連動する MicaUI の画面が開きます。
- `/micaui_resources` は、サーバー上のサンプルタンク、蓄電量、独自リソースの蒸気を表示します。
- `/micaui_relayout` は独自 Widget のサイズ変更に合わせて実スロットが移動するデモです。`Resize meter` を押して確認できます。同じ定義は `:headless:previewRelayout` で、変更後は `:headless:previewRelayoutExpanded` でプレビューできます。
- Tab / Shift+Tab でボタン間のフォーカスを移動し、Enter または Space で操作します。
- デモの機械インベントリは画面ごとの一時領域です。閉じると内容物をプレイヤーに返します。加工の進捗と Headless のアイテムは固定の表示用データです。

## ソース

- `core` — Java Builder、共通レイアウト、ウィンドウと入力判定、描画契約、Ore Washer の定義
- `headless` — Java2D プレビュー、PNG と JSON 出力、Headless テスト
- `neoforge` — Minecraft の描画、動的スロット、サーバー側のデモ Menu とコマンド。ビルドした Mod JAR には `core` のクラスを同梱
- `kotlin-dsl` — 同じ Core の UI 定義を生成する Kotlin DSL。Java 向けモジュールとは独立

サイズ制約・Flex・Grid の使い方と動作確認は [Phase 1](docs/PHASE-1.md) を参照してください。対象バージョンの根拠とスロット統合の制約は [Phase 0 技術検証](docs/PHASE-0.md) に記録しています。

実かまどの Menu と読み取り専用 Binding の使い方は [Phase 2](docs/PHASE-2.md) に記録しています。

ウィンドウ管理の対応範囲と検証状況は [Phase 3](docs/PHASE-3.md) を参照してください。

独自 Widget、レイアウト、テーマ、Kotlin DSL とプレビュー API は [Phase 4](docs/PHASE-4.md) を参照してください。

操作シミュレーションと PNG の差分比較は [Phase 5](docs/PHASE-5.md) を参照してください。Washer の回帰シナリオは `./gradlew -PheadlessOnly :headless:simulateWasher` で実行できます。
