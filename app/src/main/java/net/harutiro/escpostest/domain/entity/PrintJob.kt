package net.harutiro.escpostest.domain.entity

data class PrintJob(
    val content: PrintContent,
    val settings: PrintSettings,
)

sealed class PrintContent {
    data class Text(val text: String) : PrintContent()

    data class Image(val data: ByteArray) : PrintContent()

    data class QRCode(val text: String, val size: Int = 6) : PrintContent()

    data class Barcode(val data: String, val height: Int = 100, val width: Int = 3) : PrintContent()
}

data class PrintSettings(
    val isBold: Boolean = false,
    val isDoubleSize: Boolean = false,
    val useImageMode: Boolean = true,
    val paperSize: PaperSize = PaperSize.MM58,
)

enum class PaperSize(val displayName: String, val widthPixels: Int) {
    MM58("58mm", 384),
    MM80("80mm", 576),
}
