package net.harutiro.escpostest.presentation.state

import net.harutiro.escpostest.domain.entity.PaperSize
import net.harutiro.escpostest.domain.entity.PrinterDevice

data class PrinterUiState(
    val connectionState: ConnectionUiState = ConnectionUiState(),
    val devices: DevicesUiState = DevicesUiState(),
    val printSettings: PrintSettingsUiState = PrintSettingsUiState(),
    val printText: String = "",
    val isLoading: Boolean = false,
)

data class ConnectionUiState(
    val isConnected: Boolean = false,
    val connectedDevice: PrinterDevice? = null,
    val statusMessage: String = "",
)

data class DevicesUiState(
    val availableDevices: List<PrinterDevice> = emptyList(),
    val isBluetoothEnabled: Boolean = false,
)

data class PrintSettingsUiState(
    val isBold: Boolean = false,
    val isDoubleSize: Boolean = false,
    val useImageMode: Boolean = true,
    val paperSize: PaperSize = PaperSize.MM58,
)

sealed class PrinterUiEvent {
    object ScanDevices : PrinterUiEvent()

    data class ConnectToDevice(val device: PrinterDevice) : PrinterUiEvent()

    object Disconnect : PrinterUiEvent()

    data class UpdatePrintText(val text: String) : PrinterUiEvent()

    data class UpdateBoldSetting(val isBold: Boolean) : PrinterUiEvent()

    data class UpdateDoubleSizeSetting(val isDoubleSize: Boolean) : PrinterUiEvent()

    data class UpdateImageModeSetting(val useImageMode: Boolean) : PrinterUiEvent()

    data class UpdatePaperSize(val paperSize: PaperSize) : PrinterUiEvent()

    object PrintText : PrinterUiEvent()

    data class PrintQRCode(val text: String, val size: Int = 6) : PrinterUiEvent()

    data class PrintBarcode(val data: String, val height: Int = 100, val width: Int = 3) : PrinterUiEvent()

    data class PrintImage(val imageData: ByteArray) : PrinterUiEvent()
}
