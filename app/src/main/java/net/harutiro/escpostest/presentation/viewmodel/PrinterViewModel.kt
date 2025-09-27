package net.harutiro.escpostest.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import net.harutiro.escpostest.domain.entity.PaperSize
import net.harutiro.escpostest.domain.entity.PrintContent
import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintSettings
import net.harutiro.escpostest.domain.entity.PrinterDevice
import net.harutiro.escpostest.domain.usecase.ConnectToPrinterUseCase
import net.harutiro.escpostest.domain.usecase.DisconnectPrinterUseCase
import net.harutiro.escpostest.domain.usecase.PrintUseCase
import net.harutiro.escpostest.domain.usecase.ScanDevicesUseCase
import net.harutiro.escpostest.presentation.state.ConnectionUiState
import net.harutiro.escpostest.presentation.state.DevicesUiState
import net.harutiro.escpostest.presentation.state.PrinterUiEvent
import net.harutiro.escpostest.presentation.state.PrinterUiState

class PrinterViewModel(
    private val connectToPrinterUseCase: ConnectToPrinterUseCase,
    private val disconnectPrinterUseCase: DisconnectPrinterUseCase,
    private val printUseCase: PrintUseCase,
    private val scanDevicesUseCase: ScanDevicesUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PrinterUiState())
    val uiState: StateFlow<PrinterUiState> = _uiState.asStateFlow()

    init {
        observeConnectionState()
        observeAvailableDevices()
        handleEvent(PrinterUiEvent.ScanDevices)
    }

    fun handleEvent(event: PrinterUiEvent) {
        when (event) {
            is PrinterUiEvent.ScanDevices -> scanDevices()
            is PrinterUiEvent.ConnectToDevice -> connectToDevice(event.device)
            is PrinterUiEvent.Disconnect -> disconnect()
            is PrinterUiEvent.UpdatePrintText -> updatePrintText(event.text)
            is PrinterUiEvent.UpdateBoldSetting -> updateBoldSetting(event.isBold)
            is PrinterUiEvent.UpdateDoubleSizeSetting -> updateDoubleSizeSetting(event.isDoubleSize)
            is PrinterUiEvent.UpdateImageModeSetting -> updateImageModeSetting(event.useImageMode)
            is PrinterUiEvent.UpdatePaperSize -> updatePaperSize(event.paperSize)
            is PrinterUiEvent.PrintText -> printText()
            is PrinterUiEvent.PrintQRCode -> printQRCode(event.text, event.size)
            is PrinterUiEvent.PrintBarcode -> printBarcode(event.data, event.height, event.width)
            is PrinterUiEvent.PrintImage -> printImage(event.imageData)
        }
    }

    private fun observeConnectionState() {
        viewModelScope.launch {
            scanDevicesUseCase.observeConnectionState().collect { connectionState ->
                _uiState.value =
                    _uiState.value.copy(
                        connectionState =
                            ConnectionUiState(
                                isConnected = connectionState.isConnected,
                                connectedDevice = connectionState.connectedDevice,
                                statusMessage = connectionState.statusMessage,
                            ),
                    )
            }
        }
    }

    private fun observeAvailableDevices() {
        viewModelScope.launch {
            combine(
                scanDevicesUseCase.observeDevices(),
                scanDevicesUseCase.observeBluetoothState(),
            ) { devices, isBluetoothEnabled ->
                DevicesUiState(
                    availableDevices = devices,
                    isBluetoothEnabled = isBluetoothEnabled,
                )
            }.collect { devicesState ->
                _uiState.value = _uiState.value.copy(devices = devicesState)
            }
        }
    }

    private fun scanDevices() {
        viewModelScope.launch {
            setLoading(true)
            scanDevicesUseCase.execute()
            setLoading(false)
        }
    }

    private fun connectToDevice(device: PrinterDevice) {
        viewModelScope.launch {
            setLoading(true)
            connectToPrinterUseCase(device).fold(
                onSuccess = {
                    // Connection state will be updated through observeConnectionState
                },
                onFailure = { error ->
                    updateStatusMessage("Connection failed: ${error.message}")
                },
            )
            setLoading(false)
        }
    }

    private fun disconnect() {
        viewModelScope.launch {
            setLoading(true)
            disconnectPrinterUseCase().fold(
                onSuccess = {
                    // Connection state will be updated through observeConnectionState
                },
                onFailure = { error ->
                    updateStatusMessage("Disconnect failed: ${error.message}")
                },
            )
            setLoading(false)
        }
    }

    private fun updatePrintText(text: String) {
        _uiState.value = _uiState.value.copy(printText = text)
    }

    private fun updateBoldSetting(isBold: Boolean) {
        val currentSettings = _uiState.value.printSettings
        _uiState.value =
            _uiState.value.copy(
                printSettings = currentSettings.copy(isBold = isBold),
            )
    }

    private fun updateDoubleSizeSetting(isDoubleSize: Boolean) {
        val currentSettings = _uiState.value.printSettings
        _uiState.value =
            _uiState.value.copy(
                printSettings = currentSettings.copy(isDoubleSize = isDoubleSize),
            )
    }

    private fun updateImageModeSetting(useImageMode: Boolean) {
        val currentSettings = _uiState.value.printSettings
        _uiState.value =
            _uiState.value.copy(
                printSettings = currentSettings.copy(useImageMode = useImageMode),
            )
    }

    private fun updatePaperSize(paperSize: PaperSize) {
        val currentSettings = _uiState.value.printSettings
        _uiState.value =
            _uiState.value.copy(
                printSettings = currentSettings.copy(paperSize = paperSize),
            )
    }

    private fun printText() {
        val text = _uiState.value.printText
        if (text.isEmpty()) {
            updateStatusMessage("No text to print")
            return
        }

        val printJob =
            PrintJob(
                content = PrintContent.Text(text),
                settings = createPrintSettings(),
            )

        executePrintJob(printJob)
    }

    private fun printQRCode(
        text: String,
        size: Int,
    ) {
        if (text.isEmpty()) {
            updateStatusMessage("No text for QR code")
            return
        }

        val printJob =
            PrintJob(
                content = PrintContent.QRCode(text, size),
                settings = createPrintSettings(),
            )

        executePrintJob(printJob)
    }

    private fun printBarcode(
        data: String,
        height: Int,
        width: Int,
    ) {
        if (data.isEmpty()) {
            updateStatusMessage("No data for barcode")
            return
        }

        val printJob =
            PrintJob(
                content = PrintContent.Barcode(data, height, width),
                settings = createPrintSettings(),
            )

        executePrintJob(printJob)
    }

    private fun printImage(imageData: ByteArray) {
        val printJob =
            PrintJob(
                content = PrintContent.Image(imageData),
                settings = createPrintSettings(),
            )

        executePrintJob(printJob)
    }

    private fun executePrintJob(printJob: PrintJob) {
        viewModelScope.launch {
            setLoading(true)
            printUseCase(printJob).fold(
                onSuccess = { result ->
                    updateStatusMessage("Print successful")
                },
                onFailure = { error ->
                    updateStatusMessage("Print failed: ${error.message}")
                },
            )
            setLoading(false)
        }
    }

    private fun createPrintSettings(): PrintSettings {
        val settingsState = _uiState.value.printSettings
        return PrintSettings(
            isBold = settingsState.isBold,
            isDoubleSize = settingsState.isDoubleSize,
            useImageMode = settingsState.useImageMode,
            paperSize = settingsState.paperSize,
        )
    }

    private fun setLoading(isLoading: Boolean) {
        _uiState.value = _uiState.value.copy(isLoading = isLoading)
    }

    private fun updateStatusMessage(message: String) {
        val currentConnectionState = _uiState.value.connectionState
        _uiState.value =
            _uiState.value.copy(
                connectionState = currentConnectionState.copy(statusMessage = message),
            )
    }
}
