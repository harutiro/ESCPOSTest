# ESCPOSTest プロジェクト概要

## プロジェクトの目的
ESCPOS（ESC/POS）プリンターのテスト用のAndroidアプリケーションプロジェクト

## 技術スタック
- **プラットフォーム**: Android
- **最小SDK**: 24 (Android 7.0)
- **ターゲットSDK**: 36 
- **言語**: Kotlin
- **UI フレームワーク**: Jetpack Compose
- **ビルドシステム**: Gradle (Kotlin DSL)
- **Java バージョン**: JDK 11
- **アーキテクチャ**: MVVM (ViewModel使用)

## プロジェクト構造
```
ESCPOSTest/
├── app/                         # メインアプリケーションモジュール
│   ├── src/
│   │   ├── main/               # メインソースコード
│   │   │   ├── java/net/harutiro/escpostest/
│   │   │   │   ├── ui/theme/   # UIテーマ関連
│   │   │   │   └── MainActivity.kt
│   │   │   └── res/            # リソースファイル
│   │   ├── test/               # ユニットテスト
│   │   └── androidTest/        # インストルメントテスト
│   └── build.gradle.kts        # アプリモジュールのビルド設定
├── gradle/                      # Gradle関連ファイル
├── build.gradle.kts            # ルートビルド設定
├── settings.gradle.kts         # プロジェクト設定
└── CLAUDE.md                   # プロジェクト方針
```

## 主要コンポーネント
- **MainActivity**: アプリケーションのメインエントリーポイント、Jetpack Composeを使用
- **ESCPOSTestTheme**: アプリケーションのテーマ設定
- **UI Components**: Compose関数で構成（Greeting等）

## 依存ライブラリ
- Androidx Core KTX
- Lifecycle Runtime KTX
- Activity Compose
- Compose BOM (Bill of Materials)
- Material3 Design
- JUnit (テスト用)
- Espresso (UIテスト用)