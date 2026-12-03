# MicaUI

- Minecraft Java Edition と NeoForge 向けの GUI ライブラリ。初期対応は Minecraft 1.21.1 と Java 21。
- Simple、Extensible、Vanilla-first、Headless-first を維持する。実用性、安定性、拡張性、保守性を優先する。
- Java Builder を基盤にし、Kotlin DSL は同じ定義と実行環境を使う。Java 利用者に Kotlin ランタイムを要求しない。
- Core に Minecraft、NeoForge、LWJGL、OpenGL を持ち込まない。共通の定義・レイアウト・入力ヒット領域を Headless とゲーム内で再利用する。
- Flex、Grid、絶対配置、アンカー、重ね合わせ、独自レイアウトと複数ウィンドウを公開 API で表現できる設計を保つ。
- アイテムは実スロットと既存の Menu 処理を再利用する。流体・エネルギーは NeoForge の既存型や Capability を使う。独自リソースの表示・同期を拡張できるようにする。
- スロット ID と表示座標を分離する。描画と入力は同一のレイアウト結果を使う。前面ウィンドウによる遮断、ドラッグの所有権、閉じたスロットを検証する。
- 機械とインベントリの状態変更はサーバーが検証する。ウィンドウの表示状態を権限の根拠にしない。
- テーマ、Widget、レイアウト、描画、入力を外部実装で拡張できる設計を保つ。Minecraft や外部 Mod のアセット・ソースを複製して配布しない。
- Headless の PNG、構造化された座標と入力情報、操作シミュレーションを開発・CI・AI エージェントから利用できるようにする。近似と未対応を明示する。
- ビルドに成功した項目、Headless テスト、実ゲームテスト、未検証事項を区別して記録する。Phase 0 の技術検証は [docs/PHASE-0.md](docs/PHASE-0.md)、Phase 1 の機能と検証は [docs/PHASE-1.md](docs/PHASE-1.md)、Phase 2 は [docs/PHASE-2.md](docs/PHASE-2.md) に記録する。
