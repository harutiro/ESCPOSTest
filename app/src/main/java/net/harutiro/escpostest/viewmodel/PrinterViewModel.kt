package net.harutiro.escpostest.viewmodel

import android.Manifest
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.harutiro.escpostest.escpos.ESCPOSCommands
import java.io.OutputStream
import java.util.UUID

enum class ConnectionType {
    USB,
    BLUETOOTH,
}

data class PrinterUiState(
    val isConnected: Boolean = false,
    val connectionType: ConnectionType? = null,
    val connectedDevice: String = "",
    val printText: String = "",
    val statusMessage: String = "",
    val availableUsbDevices: List<UsbDevice> = emptyList(),
    val availableBluetoothDevices: List<BluetoothDevice> = emptyList(),
    val isBold: Boolean = false,
    val isDoubleSize: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
)

class PrinterViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PrinterUiState())
    val uiState: StateFlow<PrinterUiState> = _uiState.asStateFlow()

    // USB関連
    private var usbManager: UsbManager? = null
    private var usbDevice: UsbDevice? = null
    private var usbDeviceConnection: UsbDeviceConnection? = null
    private var printerInterface: UsbInterface? = null
    private var outEndpoint: UsbEndpoint? = null

    // Bluetooth関連
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var bluetoothSocket: BluetoothSocket? = null
    private var bluetoothOutputStream: OutputStream? = null

    companion object {
        private const val ACTION_USB_PERMISSION = "net.harutiro.escpostest.USB_PERMISSION"

        // Bluetooth Serial Port Profile UUID
        private val BLUETOOTH_SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private val usbReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    ACTION_USB_PERMISSION -> {
                        synchronized(this) {
                            val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                            if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                                device?.let {
                                    connectToDevice(it)
                                }
                            } else {
                                updateStatusMessage("USB permission denied")
                            }
                        }
                    }
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        device?.let {
                            updateStatusMessage("USB device attached: ${it.deviceName}")
                            scanForDevices(context)
                        }
                    }
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        val device: UsbDevice? = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                        device?.let {
                            if (it == usbDevice) {
                                disconnectDevice()
                            }
                            updateStatusMessage("USB device detached: ${it.deviceName}")
                            scanForDevices(context)
                        }
                    }
                }
            }
        }

    fun initialize(context: Context) {
        // USB初期化
        usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager

        val filter =
            IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(usbReceiver, filter)
        }

        // Bluetooth初期化
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        _uiState.value =
            _uiState.value.copy(
                isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
            )

        scanForDevices(context)

        // Bluetooth診断情報を表示
        diagnoseBluetooth(context)
    }

    private fun diagnoseBluetooth(context: Context) {
        viewModelScope.launch {
            val diagnostics = StringBuilder()

            // Bluetooth基本情報
            diagnostics.append("=== Bluetooth診断 ===\n")
            diagnostics.append("Adapter available: ${bluetoothAdapter != null}\n")
            diagnostics.append("Adapter enabled: ${bluetoothAdapter?.isEnabled}\n")

            // 権限チェック
            val hasPermissions = hasBluetoothPermissions(context)
            diagnostics.append("Permissions granted: $hasPermissions\n")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val connectPerm =
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.BLUETOOTH_CONNECT,
                    ) == PackageManager.PERMISSION_GRANTED
                val scanPerm =
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.BLUETOOTH_SCAN,
                    ) == PackageManager.PERMISSION_GRANTED
                diagnostics.append("BLUETOOTH_CONNECT: $connectPerm\n")
                diagnostics.append("BLUETOOTH_SCAN: $scanPerm\n")
            } else {
                val bluetoothPerm =
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.BLUETOOTH,
                    ) == PackageManager.PERMISSION_GRANTED
                val adminPerm =
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.BLUETOOTH_ADMIN,
                    ) == PackageManager.PERMISSION_GRANTED
                diagnostics.append("BLUETOOTH: $bluetoothPerm\n")
                diagnostics.append("BLUETOOTH_ADMIN: $adminPerm\n")
            }

            // ペアリング済みデバイス確認
            if (bluetoothAdapter?.isEnabled == true && hasPermissions) {
                try {
                    val bondedDevices = bluetoothAdapter?.bondedDevices
                    diagnostics.append("Bonded devices count: ${bondedDevices?.size ?: 0}\n")
                    bondedDevices?.forEachIndexed { index, device ->
                        diagnostics.append("Device $index: ${device.name ?: "No Name"} (${device.address}) Type: ${device.type}\n")
                    }
                } catch (e: Exception) {
                    diagnostics.append("Error accessing bonded devices: ${e.message}\n")
                }
            }

            updateStatusMessage(diagnostics.toString())
        }
    }

    private fun hasBluetoothPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun cleanup(context: Context) {
        try {
            context.unregisterReceiver(usbReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
        disconnectDevice()
    }

    fun scanForDevices(context: Context? = null) {
        viewModelScope.launch {
            // USBデバイススキャン
            usbManager?.let { manager ->
                val usbDeviceList = manager.deviceList.values.toList()

                // Bluetoothデバイススキャン
                updateStatusMessage("Bluetooth adapter: ${bluetoothAdapter != null}, enabled: ${bluetoothAdapter?.isEnabled}")

                val bluetoothDeviceList =
                    if (bluetoothAdapter == null) {
                        updateStatusMessage("Bluetooth adapter not available")
                        emptyList()
                    } else if (!bluetoothAdapter!!.isEnabled) {
                        updateStatusMessage("Bluetooth is disabled")
                        emptyList()
                    } else if (context != null && !hasBluetoothPermissions(context)) {
                        updateStatusMessage("Bluetooth permissions not granted")
                        emptyList()
                    } else {
                        try {
                            val devices = bluetoothAdapter!!.bondedDevices?.toList() ?: emptyList()
                            updateStatusMessage("Found ${devices.size} bonded Bluetooth devices")
                            devices.forEach { device ->
                                updateStatusMessage("BT Device: ${device.name ?: "Unknown"} (${device.address})")
                            }
                            devices
                        } catch (e: SecurityException) {
                            updateStatusMessage("Bluetooth permission not granted: ${e.message}")
                            emptyList()
                        } catch (e: Exception) {
                            updateStatusMessage("Bluetooth scan error: ${e.message}")
                            emptyList()
                        }
                    }

                _uiState.value =
                    _uiState.value.copy(
                        availableUsbDevices = usbDeviceList,
                        availableBluetoothDevices = bluetoothDeviceList,
                        isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
                    )

                // デバッグ情報を表示
                val usbInfo =
                    usbDeviceList.joinToString("\n") { device ->
                        "USB: ${device.deviceName}, VID: ${device.vendorId}, PID: ${device.productId}"
                    }

                val bluetoothInfo =
                    bluetoothDeviceList.joinToString("\n") { device ->
                        "BT: ${device.name} (${device.address})"
                    }

                val allInfo = listOf(usbInfo, bluetoothInfo).filter { it.isNotEmpty() }.joinToString("\n")
                updateStatusMessage("Found ${usbDeviceList.size} USB, ${bluetoothDeviceList.size} BT devices:\n$allInfo")
            }
        }
    }

    fun requestPermissionAndConnect(
        context: Context,
        device: UsbDevice,
    ) {
        val permissionIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(ACTION_USB_PERMISSION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        usbManager?.requestPermission(device, permissionIntent)
    }

    fun connectToBluetoothDevice(device: BluetoothDevice) {
        viewModelScope.launch {
            try {
                updateStatusMessage("Connecting to Bluetooth device: ${device.name}")

                // 既存の接続があれば切断
                disconnectDevice()

                bluetoothSocket = device.createRfcommSocketToServiceRecord(BLUETOOTH_SPP_UUID)
                bluetoothSocket?.let { socket ->
                    socket.connect()
                    bluetoothOutputStream = socket.outputStream

                    _uiState.value =
                        _uiState.value.copy(
                            isConnected = true,
                            connectionType = ConnectionType.BLUETOOTH,
                            connectedDevice = device.name ?: device.address,
                        )
                    updateStatusMessage("Connected to Bluetooth device: ${device.name}")
                }
            } catch (e: Exception) {
                updateStatusMessage("Failed to connect to Bluetooth device: ${e.message}")
                bluetoothSocket?.close()
                bluetoothSocket = null
                bluetoothOutputStream = null
            }
        }
    }

    private fun connectToDevice(device: UsbDevice) {
        usbManager?.let { manager ->
            usbDeviceConnection = manager.openDevice(device)
            if (usbDeviceConnection != null) {
                // プリンターインターフェースを探す
                var printerInterface: UsbInterface? = null
                var outEndpoint: UsbEndpoint? = null

                for (i in 0 until device.interfaceCount) {
                    val intf = device.getInterface(i)
                    updateStatusMessage("Interface $i: Class ${intf.interfaceClass}, Subclass ${intf.interfaceSubclass}")

                    // プリンタークラス (7) またはベンダー固有のクラス (255) または任意のクラス
                    if (intf.interfaceClass == 7 || intf.interfaceClass == 255 || device.interfaceCount == 1) {
                        for (j in 0 until intf.endpointCount) {
                            val endpoint = intf.getEndpoint(j)
                            val direction = if (endpoint.direction == UsbConstants.USB_DIR_OUT) "OUT" else "IN"
                            updateStatusMessage("Endpoint $j: Type ${endpoint.type}, Direction $direction")

                            if (endpoint.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                                endpoint.direction == UsbConstants.USB_DIR_OUT
                            ) {
                                printerInterface = intf
                                outEndpoint = endpoint
                                break
                            }
                        }
                        if (printerInterface != null) break
                    }
                }

                if (printerInterface != null && outEndpoint != null) {
                    val claimed = usbDeviceConnection!!.claimInterface(printerInterface, true)
                    if (claimed) {
                        usbDevice = device
                        this.printerInterface = printerInterface
                        this.outEndpoint = outEndpoint
                        _uiState.value =
                            _uiState.value.copy(
                                isConnected = true,
                                connectionType = ConnectionType.USB,
                                connectedDevice = device.deviceName,
                            )
                        updateStatusMessage("Connected to ${device.deviceName}")
                    } else {
                        updateStatusMessage("Failed to claim interface for ${device.deviceName}")
                        usbDeviceConnection?.close()
                        usbDeviceConnection = null
                    }
                } else {
                    updateStatusMessage("No suitable printer interface found on ${device.deviceName}")
                    usbDeviceConnection?.close()
                    usbDeviceConnection = null
                }
            } else {
                updateStatusMessage("Failed to open device ${device.deviceName}")
            }
        }
    }

    private fun disconnectDevice() {
        // USB接続の切断
        printerInterface?.let { intf ->
            usbDeviceConnection?.releaseInterface(intf)
        }
        usbDeviceConnection?.close()
        usbDeviceConnection = null
        usbDevice = null
        printerInterface = null
        outEndpoint = null

        // Bluetooth接続の切断
        bluetoothOutputStream?.close()
        bluetoothSocket?.close()
        bluetoothOutputStream = null
        bluetoothSocket = null

        _uiState.value =
            _uiState.value.copy(
                isConnected = false,
                connectionType = null,
                connectedDevice = "",
            )
        updateStatusMessage("Device disconnected")
    }

    fun updatePrintText(text: String) {
        _uiState.value = _uiState.value.copy(printText = text)
    }

    fun updateBoldSetting(isBold: Boolean) {
        _uiState.value = _uiState.value.copy(isBold = isBold)
    }

    fun updateDoubleSizeSetting(isDoubleSize: Boolean) {
        _uiState.value = _uiState.value.copy(isDoubleSize = isDoubleSize)
    }

    fun printText() {
        viewModelScope.launch {
            if (!_uiState.value.isConnected) {
                updateStatusMessage("No device connected")
                return@launch
            }

            val text = _uiState.value.printText
            if (text.isEmpty()) {
                updateStatusMessage("No text to print")
                return@launch
            }

            try {
                // ESC/POS Commands
                val escPosCommands =
                    buildString {
                        append("\u001B@") // Initialize printer

                        // Apply text formatting
                        if (_uiState.value.isBold) {
                            append("\u001BE\u0001") // Bold on
                        }

                        if (_uiState.value.isDoubleSize) {
                            append("\u001B!\u0011") // Double size on
                        }

                        append(text)
                        append("\n")

                        // Reset formatting
                        append("\u001B!\u0000") // Reset text formatting
                        append("\u001BE\u0000") // Bold off

                        append("\n\n") // Additional line feeds
                        append("\u001D\u0056\u0041\u0010") // Cut paper
                    }

                val bytes = escPosCommands.toByteArray(Charsets.UTF_8)

                when (_uiState.value.connectionType) {
                    ConnectionType.USB -> {
                        outEndpoint?.let { endpoint ->
                            usbDeviceConnection?.let { connection ->
                                val bytesTransferred =
                                    connection.bulkTransfer(
                                        endpoint,
                                        bytes,
                                        bytes.size,
                                        5000,
                                    )

                                if (bytesTransferred >= 0) {
                                    updateStatusMessage("USB: Printed successfully ($bytesTransferred bytes)")
                                } else {
                                    updateStatusMessage("USB: Print failed (bytesTransferred: $bytesTransferred)")
                                }
                            }
                        } ?: run {
                            updateStatusMessage("No USB output endpoint available")
                        }
                    }
                    ConnectionType.BLUETOOTH -> {
                        bluetoothOutputStream?.let { outputStream ->
                            outputStream.write(bytes)
                            outputStream.flush()
                            updateStatusMessage("Bluetooth: Printed successfully (${bytes.size} bytes)")
                        } ?: run {
                            updateStatusMessage("No Bluetooth output stream available")
                        }
                    }
                    null -> {
                        updateStatusMessage("No device connected")
                    }
                }
            } catch (e: Exception) {
                updateStatusMessage("Print error: ${e.message}")
            }
        }
    }

    fun printImage(bitmap: Bitmap?) {
        viewModelScope.launch {
            if (!_uiState.value.isConnected) {
                updateStatusMessage("No device connected")
                return@launch
            }

            if (bitmap == null) {
                updateStatusMessage("No image to print")
                return@launch
            }

            try {
                val commands = ESCPOSCommands.printBitmap(bitmap)
                sendDataToPrinter(commands)
                updateStatusMessage("Image printed successfully")
            } catch (e: Exception) {
                updateStatusMessage("Image print error: ${e.message}")
            }
        }
    }

    fun printQRCode(
        text: String,
        size: Int = 6,
    ) {
        viewModelScope.launch {
            if (!_uiState.value.isConnected) {
                updateStatusMessage("No device connected")
                return@launch
            }

            if (text.isEmpty()) {
                updateStatusMessage("No text for QR code")
                return@launch
            }

            try {
                val commands = mutableListOf<Byte>()
                commands.addAll(ESCPOSCommands.initialize().toList())
                commands.addAll(ESCPOSCommands.setAlignment(1).toList()) // 中央揃え
                commands.addAll(ESCPOSCommands.printSimpleQRCode(text, size).toList())
                commands.addAll(ESCPOSCommands.lineFeed().toList())
                commands.addAll(ESCPOSCommands.lineFeed().toList())
                commands.addAll(ESCPOSCommands.partialCut().toList())

                sendDataToPrinter(commands.toByteArray())
                updateStatusMessage("QR Code printed successfully")
            } catch (e: Exception) {
                updateStatusMessage("QR Code print error: ${e.message}")
            }
        }
    }

    fun printBarcode(
        data: String,
        height: Int = 100,
        width: Int = 3,
    ) {
        viewModelScope.launch {
            if (!_uiState.value.isConnected) {
                updateStatusMessage("No device connected")
                return@launch
            }

            if (data.isEmpty()) {
                updateStatusMessage("No data for barcode")
                return@launch
            }

            try {
                val commands = mutableListOf<Byte>()
                commands.addAll(ESCPOSCommands.initialize().toList())
                commands.addAll(ESCPOSCommands.setAlignment(1).toList()) // 中央揃え
                commands.addAll(ESCPOSCommands.printSimpleBarcode(data, height, width).toList())
                commands.addAll(ESCPOSCommands.lineFeed().toList())
                commands.addAll(ESCPOSCommands.lineFeed().toList())
                commands.addAll(ESCPOSCommands.partialCut().toList())

                sendDataToPrinter(commands.toByteArray())
                updateStatusMessage("Barcode printed successfully")
            } catch (e: Exception) {
                updateStatusMessage("Barcode print error: ${e.message}")
            }
        }
    }

    private fun sendDataToPrinter(data: ByteArray) {
        when (_uiState.value.connectionType) {
            ConnectionType.USB -> {
                outEndpoint?.let { endpoint ->
                    usbDeviceConnection?.let { connection ->
                        val bytesTransferred =
                            connection.bulkTransfer(
                                endpoint,
                                data,
                                data.size,
                                5000,
                            )
                        if (bytesTransferred < 0) {
                            throw Exception("USB transfer failed")
                        }
                    }
                } ?: throw Exception("No USB endpoint available")
            }
            ConnectionType.BLUETOOTH -> {
                bluetoothOutputStream?.let { outputStream ->
                    outputStream.write(data)
                    outputStream.flush()
                } ?: throw Exception("No Bluetooth output stream available")
            }
            null -> throw Exception("No device connected")
        }
    }

    fun updateStatusMessage(message: String) {
        _uiState.value = _uiState.value.copy(statusMessage = message)
    }
}
