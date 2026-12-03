# Phase 1 — UI の基盤

Phase 1 で、Headless と NeoForge が共有するレイアウト・描画・入力に、サイズ制約、Flex、Grid、キーボードフォーカスを追加した。Ore Washer は 9 列の Grid でプレイヤーインベントリを配置し、実スロットの ID と表示座標の対応を維持する。

## Java Builder

```java
UI.Node controls = UI.panel("controls").padding(8).gap(4).children(
    UI.row("actions").width(120).gap(4).children(
        UI.button("start", "Start").minWidth(44).grow(2).shrink(1),
        UI.button("stop", "Stop").minWidth(36).grow(1).shrink(1)
    ),
    UI.grid("items", 2).gap(2).children(
        UI.slot("input", 0),
        UI.slot("output", 1)
    )
).build();
```

- `width` / `height` はパディングを含む希望サイズ。未指定の場合は内容から測る。`minWidth` / `maxWidth` と `minHeight` / `maxHeight` で範囲を指定する。
- Row、Column、Panel の主軸で `grow` / `shrink` が正の子に、その重みに応じて余剰・不足を分配する。上限と下限に達した子の分は残りの子で再配分する。端数は大きい順、同値なら子の宣言順で配分する。
- Grid は指定列数で行を作り、列幅と行高をそれぞれの最大子サイズで決める。子はセルの左上に配置する。
- コンテナの内容領域を超えた描画とクリックはクリップする。実スロットは 18×18 GUI px を維持し、部分的に隠れると描画・入力を無効化する。Headless のレイアウト JSON に各 Widget の `clip` を出力する。
- Tab / Shift+Tab で表示中のボタンを順送り・逆送りする。Enter / Space でマウスと同じアクションを実行する。前面に覆われたボタンや画面外に出たボタンはフォーカス対象から外れる。

## 検証

- Gradle の全体ビルドと JUnit 18 件。サイズ上下限、余剰・不足の再配分、端数割り当て、Grid、クリップされたスロット、フォーカス順と入力遮断を検証した。
- 公式クライアント JAR を使った Headless PNG は、Phase 0 最終版とバイト単位で一致した。Grid への移行後も Ore Washer の表示位置を維持できた。
- Minecraft 1.21.1 / NeoForge 21.1.268 の統合サーバーで、Tab と Shift+Tab の白いフォーカス枠、Enter の長押しでの Service の表示、Esc、Space での Info の表示を確認した。Grid 上の実アイテムの Shift 移動、覆われた入力スロットのクリック遮断、ドラッグ後の Service スロットへのアイテム配置も再確認した。
- 実ゲームの操作は開発クライアントで検証した。専用サーバーでの複数接続とタッチ操作は未検証。

## 次の実装

機械の実データを扱うため、Furnace 相当の Menu、型付き Binding、流体・エネルギーの Capability 表示と同期を追加する。柔軟な Grid トラック、フォーカスの拡張、ゲーム内テストの継続的な自動実行も今後の対象。
