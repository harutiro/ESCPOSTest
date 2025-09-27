package net.harutiro.escpostest.escpos

import android.graphics.Bitmap
import android.graphics.Color

/**
 * ESC/POSコマンドを生成するクラス
 * サーマルプリンターの制御コマンドを提供
 */
object ESCPOSCommands {
    // 制御文字
    private const val ESC: Byte = 0x1B // ESC
    private const val GS: Byte = 0x1D // GS
    private const val LF: Byte = 0x0A // Line Feed
    private const val CR: Byte = 0x0D // Carriage Return

    /**
     * プリンター初期化コマンド (ESC @)
     * @return 初期化コマンドのバイト配列
     */
    fun initialize(): ByteArray {
        return byteArrayOf(ESC, 0x40.toByte())
    }

    /**
     * テキスト印字コマンド
     * @param text 印字するテキスト
     * @return テキストのバイト配列
     */
    fun printText(text: String): ByteArray {
        return text.toByteArray(Charsets.UTF_8)
    }

    /**
     * 改行コマンド (LF)
     * @return 改行コマンドのバイト配列
     */
    fun lineFeed(): ByteArray {
        return byteArrayOf(LF)
    }

    /**
     * 改行＋復帰コマンド (CR + LF)
     * @return 改行＋復帰コマンドのバイト配列
     */
    fun newLine(): ByteArray {
        return byteArrayOf(CR, LF)
    }

    /**
     * 紙送りコマンド (ESC J n)
     * @param lines 送る行数 (0-255)
     * @return 紙送りコマンドのバイト配列
     */
    fun feedPaper(lines: Int): ByteArray {
        val normalizedLines = lines.coerceIn(0, 255)
        return byteArrayOf(ESC, 0x4A.toByte(), normalizedLines.toByte())
    }

    /**
     * 部分カットコマンド (GS V m)
     * @return 部分カットコマンドのバイト配列
     */
    fun partialCut(): ByteArray {
        return byteArrayOf(GS, 0x56.toByte(), 0x01.toByte())
    }

    /**
     * 全カットコマンド (GS V m)
     * @return 全カットコマンドのバイト配列
     */
    fun fullCut(): ByteArray {
        return byteArrayOf(GS, 0x56.toByte(), 0x00.toByte())
    }

    /**
     * 太字ON/OFFコマンド (ESC E n)
     * @param enable true: 太字ON, false: 太字OFF
     * @return 太字設定コマンドのバイト配列
     */
    fun setBold(enable: Boolean): ByteArray {
        val value = if (enable) 0x01.toByte() else 0x00.toByte()
        return byteArrayOf(ESC, 0x45.toByte(), value)
    }

    /**
     * 文字サイズ設定コマンド (GS ! n)
     * @param widthMultiplier 横倍率 (1-8)
     * @param heightMultiplier 縦倍率 (1-8)
     * @return 文字サイズ設定コマンドのバイト配列
     */
    fun setTextSize(
        widthMultiplier: Int,
        heightMultiplier: Int,
    ): ByteArray {
        val width = (widthMultiplier - 1).coerceIn(0, 7)
        val height = (heightMultiplier - 1).coerceIn(0, 7)
        val size = (width shl 4) or height
        return byteArrayOf(GS, 0x21.toByte(), size.toByte())
    }

    /**
     * 文字装飾リセットコマンド
     * @return 文字装飾リセットコマンドのバイト配列
     */
    fun resetTextStyle(): ByteArray {
        return byteArrayOf(
            ESC,
            0x45.toByte(),
            0x00.toByte(),
            GS,
            0x21.toByte(),
            0x00.toByte(),
        )
    }

    /**
     * 中央揃えコマンド (ESC a n)
     * @param alignment 0: 左揃え, 1: 中央揃え, 2: 右揃え
     * @return 揃え設定コマンドのバイト配列
     */
    fun setAlignment(alignment: Int): ByteArray {
        val alignValue = alignment.coerceIn(0, 2)
        return byteArrayOf(ESC, 0x61.toByte(), alignValue.toByte())
    }

    /**
     * QRコード印字コマンド (GS ( k)
     * @param data QRコードに含めるデータ
     * @param moduleSize モジュールサイズ (1-16)
     * @return QRコード印字コマンドのバイト配列
     */
    fun printQRCode(
        data: String,
        moduleSize: Int = 3,
    ): ByteArray {
        val dataBytes = data.toByteArray(Charsets.UTF_8)
        val size = moduleSize.coerceIn(1, 16)

        val commands = mutableListOf<Byte>()

        // QRコードモデル設定
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x04.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x41.toByte(),
                0x32.toByte(),
                0x00.toByte(),
            ),
        )

        // QRコードサイズ設定
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x43.toByte(),
                size.toByte(),
            ),
        )

        // QRコードエラー訂正レベル設定
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x45.toByte(),
                0x30.toByte(),
            ),
        )

        // QRコードデータ格納
        val dataLength = dataBytes.size + 3
        val lengthLow = (dataLength and 0xFF).toByte()
        val lengthHigh = ((dataLength shr 8) and 0xFF).toByte()
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                lengthLow,
                lengthHigh,
                0x31.toByte(),
                0x50.toByte(),
                0x30.toByte(),
            ),
        )
        commands.addAll(dataBytes.toList())

        // QRコード印字
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x51.toByte(),
                0x30.toByte(),
            ),
        )

        return commands.toByteArray()
    }

    /**
     * バーコード印字コマンド (GS k)
     * @param data バーコードデータ
     * @param type バーコードタイプ (0-6: CODE39, ITF, CODABAR, CODE93, CODE128等)
     * @return バーコード印字コマンドのバイト配列
     */
    fun printBarcode(
        data: String,
        type: Int = 4,
    ): ByteArray {
        val dataBytes = data.toByteArray(Charsets.UTF_8)
        val barcodeType = type.coerceIn(0, 6)

        val commands = mutableListOf<Byte>()
        commands.addAll(listOf(GS, 0x6B.toByte(), barcodeType.toByte()))
        commands.addAll(dataBytes.toList())
        commands.add(0x00.toByte()) // NUL終端

        return commands.toByteArray()
    }

    /**
     * 印字完了を待つコマンド
     * @return 印字完了待ちコマンドのバイト配列
     */
    fun waitForCompletion(): ByteArray {
        return byteArrayOf(ESC, 0x40.toByte()) // 初期化で代用
    }

    /**
     * 画像印刷コマンド (GS v 0)
     * ビットマップを印刷用データに変換
     * @param bitmap 印刷するビットマップ
     * @param maxWidth プリンターの最大印刷幅（通常384または576ピクセル）
     * @return 画像印刷コマンドのバイト配列
     */
    fun printBitmap(
        bitmap: Bitmap,
        maxWidth: Int = 384,
    ): ByteArray {
        val commands = mutableListOf<Byte>()

        // 画像を適切なサイズに調整
        val width = minOf(bitmap.width, maxWidth)
        val scaledBitmap =
            if (bitmap.width > maxWidth) {
                val aspectRatio = bitmap.height.toFloat() / bitmap.width.toFloat()
                val newHeight = (maxWidth * aspectRatio).toInt()
                Bitmap.createScaledBitmap(bitmap, maxWidth, newHeight, true)
            } else {
                bitmap
            }

        // 画像を白黒に変換してバイト配列に変換
        val height = scaledBitmap.height
        val bytesPerLine = (width + 7) / 8
        val imageData = mutableListOf<Byte>()

        for (y in 0 until height) {
            val line = ByteArray(bytesPerLine)
            for (x in 0 until width) {
                val pixel = scaledBitmap.getPixel(x, y)
                val gray = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
                if (gray < 128) { // 黒と判定
                    val byteIndex = x / 8
                    val bitIndex = 7 - (x % 8)
                    line[byteIndex] = (line[byteIndex].toInt() or (1 shl bitIndex)).toByte()
                }
            }
            imageData.addAll(line.toList())
        }

        // ESC/POSビットマップ印刷コマンド (GS v 0)
        commands.addAll(listOf(GS, 0x76.toByte(), 0x30.toByte(), 0x00.toByte()))

        // 幅（バイト単位）
        val widthInBytes = bytesPerLine
        commands.add((widthInBytes and 0xFF).toByte())
        commands.add(((widthInBytes shr 8) and 0xFF).toByte())

        // 高さ（ドット単位）
        commands.add((height and 0xFF).toByte())
        commands.add(((height shr 8) and 0xFF).toByte())

        // 画像データ
        commands.addAll(imageData)

        return commands.toByteArray()
    }

    /**
     * 簡易QRコード印刷（文字列ベース）
     * @param text QRコードに含めるテキスト
     * @param size サイズ（1-16）
     * @return QRコード印刷コマンドのバイト配列
     */
    fun printSimpleQRCode(
        text: String,
        size: Int = 6,
    ): ByteArray {
        val commands = mutableListOf<Byte>()
        val sizeValue = size.coerceIn(1, 16)

        // QRコードモデル設定（モデル2）
        commands.addAll(
            listOf(
                GS, 0x28.toByte(), 0x6B.toByte(), 0x04.toByte(), 0x00.toByte(),
                0x31.toByte(), 0x41.toByte(), 0x32.toByte(), 0x00.toByte(),
            ),
        )

        // QRコードサイズ設定
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x43.toByte(),
                sizeValue.toByte(),
            ),
        )

        // エラー訂正レベル設定（レベルM）
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x45.toByte(),
                0x31.toByte(),
            ),
        )

        // QRコードデータ格納
        val data = text.toByteArray(Charsets.UTF_8)
        val dataLength = data.size + 3
        val lengthLow = (dataLength and 0xFF).toByte()
        val lengthHigh = ((dataLength shr 8) and 0xFF).toByte()
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                lengthLow,
                lengthHigh,
                0x31.toByte(),
                0x50.toByte(),
                0x30.toByte(),
            ),
        )
        commands.addAll(data.toList())

        // QRコード印刷
        commands.addAll(
            listOf(
                GS,
                0x28.toByte(),
                0x6B.toByte(),
                0x03.toByte(),
                0x00.toByte(),
                0x31.toByte(),
                0x51.toByte(),
                0x30.toByte(),
            ),
        )

        return commands.toByteArray()
    }

    /**
     * 簡易バーコード印刷（CODE128）
     * @param data バーコードデータ
     * @param height 高さ（1-255）
     * @param width 幅（2-6）
     * @return バーコード印刷コマンドのバイト配列
     */
    fun printSimpleBarcode(
        data: String,
        height: Int = 100,
        width: Int = 3,
    ): ByteArray {
        val commands = mutableListOf<Byte>()

        // バーコード高さ設定
        commands.addAll(listOf(GS, 0x68.toByte(), height.coerceIn(1, 255).toByte()))

        // バーコード幅設定
        commands.addAll(listOf(GS, 0x77.toByte(), width.coerceIn(2, 6).toByte()))

        // HRI文字印字位置（バーコード下部）
        commands.addAll(listOf(GS, 0x48.toByte(), 0x02.toByte()))

        // HRIフォント設定
        commands.addAll(listOf(GS, 0x66.toByte(), 0x00.toByte()))

        // CODE128印刷（タイプ73）
        val barcodeData = data.toByteArray(Charsets.UTF_8)
        commands.addAll(listOf(GS, 0x6B.toByte(), 73.toByte(), barcodeData.size.toByte()))
        commands.addAll(barcodeData.toList())

        return commands.toByteArray()
    }
}
