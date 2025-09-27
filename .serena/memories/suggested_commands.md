# ESCPOSTest 開発用コマンド集

## ビルドとコンパイル
```bash
# デバッグビルド
./gradlew assembleDebug

# リリースビルド
./gradlew assembleRelease

# 全バリアントのビルド
./gradlew assemble

# クリーンビルド
./gradlew clean build

# ビルドディレクトリのクリーンアップ
./gradlew clean
```

## テスト実行
```bash
# ユニットテスト実行
./gradlew test
./gradlew testDebugUnitTest

# インストルメントテスト実行（接続デバイス必要）
./gradlew connectedAndroidTest
./gradlew connectedDebugAndroidTest

# 全テスト実行
./gradlew check
```

## インストールと実行
```bash
# デバイスへのインストール
./gradlew installDebug

# アンインストール
./gradlew uninstallDebug

# 全アプリケーションのアンインストール
./gradlew uninstallAll
```

## Lintチェック
```bash
# Lint実行
./gradlew lint
./gradlew lintDebug

# Lint修正の自動適用
./gradlew lintFix

# Lintベースラインの更新
./gradlew updateLintBaseline
```

## その他の便利なコマンド
```bash
# 利用可能なタスク一覧
./gradlew tasks

# 詳細なタスク一覧
./gradlew tasks --all

# 依存関係の確認
./gradlew dependencies

# Android依存関係の確認
./gradlew androidDependencies

# 署名情報の確認
./gradlew signingReport
```

## macOS (Darwin) システムコマンド
```bash
# ファイル・ディレクトリ操作
ls -la              # ファイル詳細リスト表示
find . -name "*.kt" # Kotlinファイル検索
grep -r "pattern"   # パターン検索

# Git操作
git status          # ステータス確認
git add .           # 変更をステージング
git commit -m "msg" # コミット
git push            # プッシュ
git pull            # プル

# プロセス管理
ps aux | grep gradle    # Gradleプロセス確認
kill -9 PID            # プロセス強制終了
```

## 注意事項
- Kotlinフォーマッターは現在設定されていません。必要に応じてktlintやspotlessの追加を検討してください
- テストは`./gradlew test`でユニットテストを実行できます
- ビルドは`./gradlew build`で実行し、エラーがないことを確認してください