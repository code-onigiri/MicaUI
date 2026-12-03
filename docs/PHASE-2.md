# Phase 2 — 機械の状態と実スロット

## かまど

ワールドで通常のかまどを見ながら `/micaui_furnace` を実行すると、MicaUI の画面が開く。サーバーは視線の先、到達距離、ブロックへの操作可否、かまどの存在を確認する。`/micaui_demo` は従来の Ore Washer 試作を開く。

`MicaFurnaceMenu` は `AbstractFurnaceMenu` を拡張する。精錬、燃料判定、燃料容器の扱い、出力の経験値、Shift 移動、Menu の有効性は Vanilla に従う。進捗と残燃料は、かまどが持つ `ContainerData` を Vanilla の Menu 同期で受け取る。接続には `AbstractFurnaceBlockEntity.dataAccess` の Access Transformer を追加した。

`MicaContainerScreen<T>` に共通処理を移し、Vanilla の燃料・出力スロットもクライアントの座標へ投影できるようにした。描画できないスロットはヒット範囲外へ移し、描画とクライアントからの操作を抑止する。サーバー側のスロット ID や処理は Menu が担当する。

## Binding と表示部品

`Binding<T>` は読み取り専用。ゲーム内では同期された値、Headless では固定値やテスト値を渡せる。レイアウト構築後も、描画時に現在の値を読む。

```java
Binding<Double> progress = () -> (double) menu.getBurnProgress();
UI.progressArrow("smelting", progress);
UI.progressBar("progress", progress);
UI.energyBar("power", CapabilityBindings.energy(clientEnergy, 0xfff0a030));
Binding<ResourceAmount> water = CapabilityBindings.fluid(clientFluid, 0, 0xff367ad0);
UI.fluidTank("tank", water).tickMarks(4);
UI.resourceLabel("tank-amount", water);
```

`ResourceAmount` は数量・容量・単位・表示色を持つ。流体ゲージは下から、エネルギーバーは左から塗る。Capability アダプターは同期済みのクライアント側データを読み取る用途。Mod ごとの流体・エネルギー転送、独自リソース同期プロトコル、実際の流体加工機のデモは今後の対象。

`tickMarks(4)` を指定した流体タンクには、内側の右端に容量の 25%、50%、75% の目盛りが入る。指定を省くか `tickMarks(0)` を使うと目盛りは表示されない。残量モニターの水タンクでこの指定を使っている。

## 流体とエネルギーの同期デモ

`/micaui_resources` はサーバーが所有する NeoForge の `FluidTank` と `EnergyStorage` を表示する。サンプルは 6,000 / 8,000 mB、80,000 / 100,000 FE で開始し、20 ゲームティックごとに減る。NeoForge 1.21.1 の整数 Menu 同期でクライアントへ数値を送り、`Binding<ResourceAmount>` が画面へ反映する。

`:headless:previewResources` は同じ画面の初期状態を `headless/build/micaui/resources` に PNG と JSON で出力する。

## 検証

`:headless:previewFurnace` は `headless/build/micaui/furnace` に PNG とレイアウト JSON を出力する。公式 Minecraft 1.21.1 のクライアント JAR を指定すると、かまどと同じ矢印と炎を描画する。アイテムはサンプルデータの近似表示。

- 統合サーバーで原鉄と石炭を Shift クリックで投入した。進捗矢印の変化、炎、実出力を撮影した。出力を Shift クリックした後、サーバー側のインベントリ照会で鉄インゴットが 1 個あることを確認した。最終ビルドでもかまどを開き、共通画面を使う Ore Washer の Shift 移動と覆われたスロットの入力遮断を再確認した。
- 同期デモの実ゲームキャプチャで、6,000 → 5,500 mB と 80,000 → 76,000 FE を照合した。表示された容量は 8,000 mB と 100,000 FE。符号付き 16 ビットの上限を超える値は NeoForge 側の整数 Menu 同期で届くことを確認した。
- 全体ビルドと JUnit 22 件。Headless の Ore Washer 画像は従来版とバイト単位で一致し、かまどと残量モニターの PNG・JSON も生成した。
- 専用サーバーの複数プレイヤー、外部 Mod の実 Capability、流体・エネルギーの転送は未検証。
