# Phase 3 — ウィンドウ管理

## 実装

`UiSession` は共通のレイアウト結果から、メイン画面、Floating Window、Modal、Popup、メイン画面に追従するヘッダーなしの Side Tab を描画・入力の両方に提供する。Floating Window はタイトルバーのドラッグで移動し、前面化、閉じる操作と Esc に対応する。ウィンドウの移動中はポインターを保持し、終了・リサイズ時にキャプチャーを解除する。Tab / Shift+Tab と Enter / Space によるフォーカス操作も利用できる。

Modal は背面の入力とフォーカスを遮断する。Popup は Modal より前面に開くことができ、外側クリックを消費して閉じる。Esc は Popup、最前面の Floating Window、画面の順に処理する。新しい Modal を開くと既存の Popup は閉じる。Side Tab はメイン画面からの固定相対位置で、画面外にはみ出した部分をクリップする。

実スロットは Menu の ID を保ったまま、共通レイアウトの位置をクライアント側の Slot に投影する。隠れたスロットや他のウィンドウに一部でも重なるスロットは描画と操作の両方から外す。Vanilla のコンテナ操作を再利用し、ウィンドウ操作とアイテムのドラッグの所有権を分離する。

通常の Floating Window の位置はメイン画面からの相対座標として取得・復元できる。Ore Washer のデモでは `config/micaui/washer-windows.properties` に保存する。開閉、フォーカス、ドラッグ状態、Modal と Popup の位置は復元しない。保存は一時ファイルから置換し、不正な値は無視する。

`configureWindow` で Floating Window の右下からのサイズ変更とタイトルバーのピン留めを有効にできる。ピン留め中は移動を防ぐ。デモは位置・サイズ・ピン状態を保存する。所有者付き Popup は親の移動に追従し、親を閉じると子孫も閉じる。閉じた親から Popup を開くことはできない。

## 確認状況と制約

- Core と Headless の自動テストは、移動後の描画・入力位置とスロット ID、部分的な重なり、キャプチャー、Modal、Popup と Modal の組み合わせ、キーボードフォーカス、Side Tab、位置復元を検証する。
- 実ゲームで以前、Service Window の移動と画面再表示後の位置復元を確認した。`neoforge/build/micaui/phase3-restored.png` に記録がある。
- 更新後の実ゲームで Side Tab による Service の起動、Modal の背面遮断、Modal 上の Popup と外側クリックによる Popup の終了を確認した。Service にアイテムを入れてウィンドウを移動し、移動先のスロットから取り出せることも確認した。画像は `neoforge/build/micaui/phase3-modal-popup.png` と `phase3-floating-slot.png`。
- Service を移動して画面を閉じ、Minecraft クライアントを再起動してから開き直し、同じ位置に復元されることを確認した。
- 実ゲームで Service のサイズ変更、ピン留め、固定中の移動防止と、画面の再表示および Minecraft クライアント再起動後のサイズ・ピン状態の復元を確認した。
- 複数プレイヤー、Vanilla の全クリック・ドラッグ操作の網羅、Popup と Modal のすべての組み合わせは未検証。
- Side Tab の位置は固定相対座標であり、親ウィンドウの任意の辺への自動アンカーには未対応。スクロールコンテナとスクロール位置保存は未実装。Popup の所有者付き開閉は Core で検証したが、所有者付き Popup の実ゲーム検証は未実施。
- Headless は Minecraft の描画を完全再現しない。Phase 4 の拡張 API と制約は [PHASE-4.md](PHASE-4.md) を参照。
