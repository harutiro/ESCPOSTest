# ESCPOSTest コードスタイルと規約

## 言語設定
- **プライマリ言語**: Kotlin
- **回答言語**: 日本語（技術用語は英語のまま使用可）

## Kotlinコーディング規約

### ネーミング規則
- **クラス名**: PascalCase（例: MainActivity, ESCPOSTestTheme）
- **関数名**: camelCase（例: onCreate, setContent）
- **変数名**: camelCase
- **定数**: UPPER_SNAKE_CASE
- **パッケージ名**: 小文字、ドット区切り（例: net.harutiro.escpostest）

### プロジェクト固有の規約
- **UI実装**: Jetpack Composeを使用
- **アーキテクチャ**: MVVM with ViewModelを使用
- **State管理**: Compose StateとViewModelを組み合わせて使用

### Composeの規約
- Composable関数は`@Composable`アノテーションを付ける
- Composable関数名は大文字で始める（例: Greeting, GreetingPreview）
- Preview関数には`@Preview`アノテーションを付ける
- Modifierパラメータはデフォルト値を設定（例: `modifier: Modifier = Modifier`）

### ファイル構造
```kotlin
// パッケージ宣言
package net.harutiro.escpostest

// インポート文
import androidx.compose.material3.Scaffold
// ...

// クラス/関数定義
class MainActivity : ComponentActivity() {
    // ...
}
```

### テーマとスタイリング
- Material3 Designシステムを使用
- テーマ関連のコードは`ui/theme/`ディレクトリに配置
- Color.kt, Theme.kt, Type.ktでテーマを定義

### その他の規約
- JVM Targetは11を使用
- 非同期処理にはKotlin Coroutinesを使用することを推奨
- エッジトゥエッジ表示（enableEdgeToEdge）を有効化

## フォーマッター
現在、自動フォーマッターは設定されていません。コードスタイルはAndroid StudioのデフォルトKotlinスタイルに準拠してください。

## テスト
- ユニットテストは`src/test/`に配置
- インストルメントテストは`src/androidTest/`に配置
- テストフレームワーク: JUnit 4