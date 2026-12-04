# Phase 5 — Headless 開発環境

`./gradlew -PheadlessOnly :headless:simulateWasher` で、Minecraft を起動せずに Washer の操作を検証する。Service ボタンを押し、背面スロットにクリックが届かないことを確認する。その後、ウィンドウを移動し、移動先の実スロットに同じ ID で入力が届くことと、背面スロットへの入力が復帰することを確認する。Esc で閉じてから開き直し、位置の保持まで確かめる。成功時には `headless/build/micaui/washer-simulation/` に `screenshot.png` と `layout.json` を出力する。検証失敗時は Gradle タスクが失敗する。

独自の UI では、`Preview.render` のセットアップから `Simulation` を使う。Widget ID でクリックする場合も、クリップ内の座標に対して共通ランタイムのヒット判定を通す。座標クリック、左右ボタン、ウィンドウのドラッグ、Esc、フォーカス移動と決定に対応する。座標は論理 GUI ピクセルで指定する。

```java
var result = Preview.render(427, 240, 2, WasherUi::open, session -> {
    var ui = new Simulation(session, id -> WasherUi.action(session, id));
    ui.click("show-service");
    ui.dragWindow("service", 120, 60);
}, Theme.VANILLA);
result.save(Path.of("build/example"));
```

同じサイズの PNG を比較するには次を実行する。

```sh
./gradlew -PheadlessOnly :headless:run --args='--diff expected.png actual.png diff.png'
```

透過度を含むピクセルが異なる場合はマゼンタで表示し、出力後にコマンドが失敗する。比較条件を揃えるには、両画像を同じアセット、フォント、GUI スケールで生成する。

Headless が検証するのは UI の入力ルーティングとスロットのヒット判定まで。Minecraft の Menu によるアイテム移動や複数プレイヤーの同期は実ゲームで別途検証する。既存のフォント・アセット近似は引き続きレイアウト JSON に記録する。

GitHub Actions は Java 21 で `-PheadlessOnly -PmicauiApproximate build :headless:simulateWasher` を実行し、成功時に PNG と JSON を成果物にする。CI では Minecraft アセットがない環境でも再現できる設定を使う。
