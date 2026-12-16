# Simple Launcher (Glass + Pixel Cat)

Jetpack Compose製のAndroidホームランチャー。

## 機能
- リキッドガラス / すりガラスを設定で切り替え（⚙ 設定 から）
- 背景ぼかしの強さを調整（Android 12+の対応端末）
- ドット絵の黒猫が画面を歩き回り、アイコン・ウィジェット・検索バーに飛び乗ったり、画面をよじ登ったり、座ったり、寝たりする
- 時計 / バッテリーウィジェット、アプリ検索、長押しメニュー

## APKの作り方

### A. GitHub Actions（Android Studio不要）
1. このフォルダをGitHubの新規リポジトリにpush
2. Actionsタブ → "Build APK" の実行完了を待つ
3. Artifacts の `SimpleLauncher-debug-apk` をダウンロード → 解凍すると `app-debug.apk`

### B. Android Studio
Open → このフォルダ → Build > Build APK(s)
（`app/build/outputs/apk/debug/app-debug.apk` ができます）

## インストール
APKを端末に入れ、ホームボタン → 「Simple Launcher」 → 「常時」
