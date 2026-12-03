# Phase 4 — 拡張 API

## 実装した範囲

- `CustomWidget` は mount / unmount / tick / dispose、サイズ計測、`Painter` による共通描画、ポインター押下・キャプチャー・ドラッグ・解放・キャンセル、任意のフォーカスとキー入力を提供する。`UI.custom` で標準 Widget と同じツリーに配置できる。ウィジェットの状態はインスタンスごとに持つため、セッションごとに新しいインスタンスを作る。
- `CustomLayout` は子の計測サイズを受け取り、画面座標の矩形を返す。入力と描画は同じ配置結果を使う。実スロットはサイズを変更できず、後から描かれる独自 Widget に重なる場合はスロット全体の操作・描画を無効にする。
- `Theme` はパネル、スロット、ラベル、ボタン、ウィンドウ、リサイズハンドルの描画を部分的に上書きできる。ゲーム側は `MicaContainerScreen.theme()`、プレビュー側は `Preview.render` に渡す。ゲージなど他の標準部品はまだテーマ化していない。
- `MinecraftPainter` はゲーム内描画へのアクセスを提供する。共通 Widget の描画時に `painter instanceof MinecraftPainter` で分岐し、それ以外では通常の `Painter` による目に見える代替描画を行う。代替描画は開発者の責任であり、完全な自動検出はない。
- `Component` は再利用する Java Builder の生成、`ExtensionPoint<T>` は Mod が明示的に公開する拡張箇所への登録を提供する。異なる Component インスタンスでは Widget ID が重ならないようにする。
- `kotlin-dsl` は Core と独立したモジュールで、Java Builder と同じ UI ツリーを生成する。Kotlin のランタイムは Core や NeoForge の利用者には必須ではない。DSL で直接扱わない Builder は `add(UI....)` を使える。
- 独自リソースには固定 enum を要求しない。`Binding<T>` と独自 Widget を使って表示専用モデルを受け取る。NeoForge 側の `ResourceSnapshot.codec(valueCodec)` は Mod 独自の `StreamCodec` に Menu ID を付ける。`playToClient` で登録し、ハンドラーから `snapshot.apply(player, Menu.class, Menu::acceptReading)` を呼ぶと、現在開いている Menu の型と ID が一致したクライアントにだけ反映する。デモの蒸気は 32 ビットを超える数量と温度を一つのスナップショットで送り、表示は Binding から読む。送信する状態と操作権限は Mod のサーバー側が管理する。
- `Preview.render` は任意の `UiSession`、サイズ、Scale、Theme を受け取り PNG とレイアウト JSON を生成する。Minecraft 1.21.1 クライアント JAR を渡すオーバーロードは、CLI と同じ標準 GUI テクスチャと ASCII フォントを使う。JAR がない場合や非 ASCII の文字は近似表示になる。任意の UI には仮アイテムを自動で挿入しない。
- 内容の寸法が変化したときは `session.requestLayout()` を呼ぶ。NeoForge Screen は安全なタイミングで再計測し、描画とスロット入力を同じ結果に更新する。Native スロットや Widget のドラッグ中は反映を保留し、リリース後に適用する。Headless の手動操作では安全な時点で `session.applyPendingLayout()` を呼ぶ。再計測に失敗しても途中のウィンドウだけが更新されることはない。要素を追加・削除する場合は `session.replaceRoot(windowId, node)` で新しい定義を予約する。ドラッグ中は保留し、複数ウィンドウの変更は同じタイミングで検証する。同じウィンドウで ID とインスタンスを保った独自 Widget は状態を保持する。取り除いたインスタンスは破棄し、再追加には新しいインスタンスを作る。実スロットを再表示する場合は既存 Menu のスロット ID を使う。
- 独自 Widget の `previewSupport()` で `FULL`、`APPROXIMATE`、`NATIVE_ONLY` を宣言できる。未宣言の場合も診断を出す。Native 専用の Widget は Headless でプレースホルダーを描画し、`layout.json` に Widget ID と診断を出力する。再現度は開発者の宣言に基づき、描画の一致を自動証明するものではない。

```java
CustomWidget status = new CustomWidget() {
    public Size measure(java.util.function.ToIntFunction<String> textWidth) {
        return new Size(32, 12);
    }
    public void render(Painter painter, Rect bounds) {
        painter.fill(bounds, 0xff588da0);
    }
};
var root = UI.panel("root").children(UI.custom("status", status)).build();
```

```kotlin
val root = panel("root") {
    padding = 8
    label("title", "Ore Washer")
    row("machine") {
        gap = 6
        itemSlot("input", 0)
        progressArrow("progress")
        itemSlot("output", 1)
    }
}.build()
```

## 検証と残る課題

Core の自動テストで独自描画・入力・キャプチャー、独自レイアウト、スロットとの重なり、Theme、ExtensionPoint を検証する。Headless テストは任意 UI の PNG とレイアウト JSON を検証する。Kotlin のテストは Java Builder と同じツリーを生成することを確認する。NeoForge モジュールのコンパイルを確認する。

`/micaui_relayout` と `:headless:previewRelayout` は共通定義を使う検証画面。実ゲームではアイテムをスロットに入れ、独自 Widget の幅を変更した後、移動先からアイテムを取り出せることを確認した。画像は `neoforge/build/micaui/relayout-before.png` と `relayout-after.png`。実アイテムのドラッグを保持している間に再計測要求が発生した場合は Core のテストで保留を検証したが、実ゲームでは未検証。

Headless の文字と配置を修正後、同じ 854×480 / GUI Scale 2、同じ空インベントリ状態の実ゲーム画像と比較した。クライアント JAR の標準アセット使用時、GUI パネル内 118,192 ピクセルがすべて一致した。半透明の重ね合わせは `headless/build/micaui/relayout/overlay.png`。ゲーム背景は比較対象外。非 ASCII のフォントと JAR 不在時の描画は近似であり、一致は未検証。

Washer の既定プレビューも実画面の初期状態に合わせ、追加ウィンドウを閉じ、仮アイテムを表示しない。両ウィンドウと仮アイテムを使う従来の状態は `:headless:previewWasherFixture` で選べる。Minecraft のアセットがある Gradle 実行環境ではクライアント JAR を自動検出し、他の環境では近似の診断を出す。非 ASCII と ASCII が混ざる文字列では、ASCII 部分のみ Minecraft フォントを使う。

動的な追加・削除と Widget のライフサイクル、入力中の更新保留、無効なスロット ID 重複の拒否を Core で検証する。Kotlin で記述した Component とリソース表示を Headless で実行し、動的な更新後の座標と JSON を検証する。`previewRelayoutExpanded` は Minecraft 専用部品の代替表示も出力する。

全モジュールのビルドと自動テスト 53 件、および蒸気画面と動的レイアウトの展開後プレビューの生成に成功した。Minecraft 1.21.1 の統合サーバーでは、展開時に銅インゴットのネイティブ描画を追加し、折りたたむと消えることを確認した。展開中の実スロットに入れたアイテムは折りたたみ後も同じスロットに保持された。リソース画面では、32 ビットを超える蒸気量と温度の継続更新を確認した。画像は `neoforge/build/micaui/phase4/` に出力した。

Phase 4 の実装項目は完了。外部 Mod への組み込み、Kotlin 定義の実ゲーム実行、専用サーバーでの複数プレイヤー検証は未実施。
