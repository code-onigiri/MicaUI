# Phase 4 — 拡張 API

## 実装した範囲

- `CustomWidget` は mount / unmount / tick / dispose、サイズ計測、`Painter` による共通描画、ポインター押下・キャプチャー・ドラッグ・解放・キャンセル、任意のフォーカスとキー入力を提供する。`UI.custom` で標準 Widget と同じツリーに配置できる。ウィジェットの状態はインスタンスごとに持つため、セッションごとに新しいインスタンスを作る。
- `CustomLayout` は子の計測サイズを受け取り、画面座標の矩形を返す。入力と描画は同じ配置結果を使う。実スロットはサイズを変更できず、後から描かれる独自 Widget に重なる場合はスロット全体の操作・描画を無効にする。
- `Theme` はパネル、スロット、ラベル、ボタン、ウィンドウ、リサイズハンドルの描画を部分的に上書きできる。ゲーム側は `MicaContainerScreen.theme()`、プレビュー側は `Preview.render` に渡す。ゲージなど他の標準部品はまだテーマ化していない。
- `MinecraftPainter` はゲーム内描画へのアクセスを提供する。共通 Widget の描画時に `painter instanceof MinecraftPainter` で分岐し、それ以外では通常の `Painter` による目に見える代替描画を行う。代替描画は開発者の責任であり、完全な自動検出はない。
- `Component` は再利用する Java Builder の生成、`ExtensionPoint<T>` は Mod が明示的に公開する拡張箇所への登録を提供する。異なる Component インスタンスでは Widget ID が重ならないようにする。
- `kotlin-dsl` は Core と独立したモジュールで、Java Builder と同じ UI ツリーを生成する。Kotlin のランタイムは Core や NeoForge の利用者には必須ではない。DSL で直接扱わない Builder は `add(UI....)` を使える。
- 独自リソースには固定 enum を要求しない。`Binding<T>` と独自 Widget を使って表示専用モデルを受け取る。保存・同期・操作のサーバー側実装は Mod が担当する。
- `Preview.render` は任意の `UiSession`、サイズ、Scale、Theme を受け取り PNG とレイアウト JSON を生成する。Minecraft アセットを渡す既存 CLI プレビューとは異なり、この API のフォント・スプライトは近似表示である。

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

外部 Mod からの Native Rendering と Kotlin DSL の実ゲーム表示はまだ検証していない。状態変化に応じた再計測、Native Widget のプレビュー対応度の自動診断、独自リソースの同期用 Codec は未実装。`CustomLayout` は固定の計測結果を使うため、動的コンテンツを変更する API は今後必要になる。完全な拡張 API として安定版を宣言するには、これらと外部 Mod の実使用を検証する必要がある。
