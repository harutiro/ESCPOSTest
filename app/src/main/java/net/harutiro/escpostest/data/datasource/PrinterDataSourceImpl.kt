package net.harutiro.escpostest.data.datasource

import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import net.harutiro.escpostest.domain.entity.ConnectionState
import net.harutiro.escpostest.domain.entity.DeviceType
import net.harutiro.escpostest.domain.entity.PrintContent
import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintResult
import net.harutiro.escpostest.domain.entity.PrinterDevice
import net.harutiro.escpostest.escpos.ESCPOSCommands
import java.io.OutputStream
import java.util.UUID

class PrinterDataSourceImpl(
    private val context: Context,
) : PrinterDataSource {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter

    private val _connectionState = MutableStateFlow(ConnectionState())
    private val _availableUsbDevices = MutableStateFlow<List<UsbDevice>>(emptyList())
    private val _availableBluetoothDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())

    // USB Connection variables
    private var usbDeviceConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var outEndpoint: UsbEndpoint? = null

    // Bluetooth Connection variables
    private var bluetoothSocket: BluetoothSocket? = null
    private var bluetoothOutputStream: OutputStream? = null

    private val ACTION_USB_PERMISSION = "net.harutiro.escpostest.USB_PERMISSION"

    private val usbReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    ACTION_USB_PERMISSION -> {
                        synchronized(this) {
                            val device: UsbDevice? =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                                } else {
                                    @Suppress("DEPRECATION")
                                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                                }

                            if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                                device?.let { connectToUsbDeviceInternal(it) }
                            } else {
                                updateConnectionState("USB permission denied")
                            }
                        }
                    }
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                        val device: UsbDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                            }
                        device?.let { scanForUsbDevicesInternal() }
                    }
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        val device: UsbDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                            }
                        device?.let {
                            if (it == getCurrentConnectedUsbDevice()) {
                                disconnectInternal()
                            }
                            scanForUsbDevicesInternal()
                        }
                    }
                }
            }
        }

    init {
        registerUsbReceiver()
    }

    override fun getConnectionState(): Flow<ConnectionState> = _connectionState.asStateFlow()

    override fun getAvailableUsbDevices(): Flow<List<UsbDevice>> = _availableUsbDevices.asStateFlow()

    override fun getAvailableBluetoothDevices(): Flow<List<BluetoothDevice>> = _availableBluetoothDevices.asStateFlow()

    override suspend fun connectToUsbDevice(device: UsbDevice): Result<Unit> {
        return try {
            if (usbManager.hasPermission(device)) {
                connectToUsbDeviceInternal(device)
                Result.success(Unit)
            } else {
                requestUsbPermission(device)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun connectToBluetoothDevice(device: BluetoothDevice): Result<Unit> {
        return try {
            disconnectInternal()
            val uuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            bluetoothSocket = device.createRfcommSocketToServiceRecord(uuid)
            bluetoothSocket?.connect()
            bluetoothOutputStream = bluetoothSocket?.outputStream

            val printerDevice =
                PrinterDevice(
                    id = device.address,
                    name = device.name ?: "Unknown Device",
                    type = DeviceType.BLUETOOTH,
                    isConnected = true,
                )

            _connectionState.value =
                ConnectionState(
                    isConnected = true,
                    connectedDevice = printerDevice,
                    statusMessage = "Bluetooth connected: ${device.name}",
                )

            Result.success(Unit)
        } catch (e: Exception) {
            updateConnectionState("Bluetooth connection failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun disconnect(): Result<Unit> {
        return try {
            disconnectInternal()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPrintJob(printJob: PrintJob): Result<PrintResult> {
        return try {
            if (!_connectionState.value.isConnected) {
                return Result.failure(Exception("No device connected"))
            }

            val commands =
                when (printJob.content) {
                    is PrintContent.Text -> {
                        if (printJob.settings.useImageMode) {
                            val fontSize = if (printJob.settings.isDoubleSize) 32f else 24f
                            val paperWidth = printJob.settings.paperSize.widthPixels
                            ESCPOSCommands.printTextAsImage(
                                printJob.content.text,
                                fontSize,
                                printJob.settings.isBold,
                                paperWidth,
                            )
                        } else {
                            // Traditional ESC/POS text commands
                            createTextCommands(printJob.content.text, printJob.settings)
                        }
                    }
                    is PrintContent.Image -> printJob.content.data
                    is PrintContent.QRCode -> ESCPOSCommands.printSimpleQRCode(printJob.content.text, printJob.content.size)
                    is PrintContent.Barcode ->
                        ESCPOSCommands.printSimpleBarcode(
                            printJob.content.data,
                            printJob.content.height,
                            printJob.content.width,
                        )
                }

            sendDataToPrinter(commands)
            val mode = if (printJob.settings.useImageMode) "Image Mode" else "Text Mode"
            updateConnectionState("Print successful ($mode)")
            Result.success(PrintResult.Success)
        } catch (e: Exception) {
            updateConnectionState("Print error: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun scanForUsbDevices(): Result<Unit> {
        return try {
            scanForUsbDevicesInternal()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun scanForBluetoothDevices(): Result<Unit> {
        return try {
            scanForBluetoothDevicesInternal()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun registerUsbReceiver() {
        val filter =
            IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }

        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Context.RECEIVER_NOT_EXPORTED
            } else {
                0
            }

        context.registerReceiver(usbReceiver, filter, flags)
    }

    private fun requestUsbPermission(device: UsbDevice) {
        val permissionIntent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(ACTION_USB_PERMISSION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        usbManager.requestPermission(device, permissionIntent)
    }

    private fun connectToUsbDeviceInternal(device: UsbDevice) {
        try {
            disconnectInternal()

            usbDeviceConnection = usbManager.openDevice(device)
            if (usbDeviceConnection == null) {
                updateConnectionState("Failed to open USB device")
                return
            }

            // Find the correct interface and endpoint for printer
            for (i in 0 until device.interfaceCount) {
                val intf = device.getInterface(i)
                if (intf.interfaceClass == UsbConstants.USB_CLASS_PRINTER) {
                    usbInterface = intf
                    break
                }
            }

            if (usbInterface == null && device.interfaceCount > 0) {
                usbInterface = device.getInterface(0)
            }

            usbInterface?.let { intf ->
                if (usbDeviceConnection?.claimInterface(intf, true) == true) {
                    for (i in 0 until intf.endpointCount) {
                        val endpoint = intf.getEndpoint(i)
                        if (endpoint.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                            endpoint.direction == UsbConstants.USB_DIR_OUT
                        ) {
                            outEndpoint = endpoint
                            break
                        }
                    }

                    if (outEndpoint != null) {
                        val printerDevice =
                            PrinterDevice(
                                id = device.deviceName,
                                name = device.deviceName,
                                type = DeviceType.USB,
                                isConnected = true,
                            )

                        _connectionState.value =
                            ConnectionState(
                                isConnected = true,
                                connectedDevice = printerDevice,
                                statusMessage = "USB connected: ${device.deviceName}",
                            )
                    } else {
                        updateConnectionState("No suitable USB endpoint found")
                    }
                } else {
                    updateConnectionState("Failed to claim USB interface")
                }
            }
        } catch (e: Exception) {
            updateConnectionState("USB connection error: ${e.message}")
        }
    }

    private fun disconnectInternal() {
        // USB cleanup
        usbDeviceConnection?.releaseInterface(usbInterface)
        usbDeviceConnection?.close()
        usbDeviceConnection = null
        usbInterface = null
        outEndpoint = null

        // Bluetooth cleanup
        bluetoothOutputStream?.close()
        bluetoothSocket?.close()
        bluetoothOutputStream = null
        bluetoothSocket = null

        _connectionState.value =
            ConnectionState(
                isConnected = false,
                connectedDevice = null,
                statusMessage = "Disconnected",
            )
    }

    private fun scanForUsbDevicesInternal() {
        val deviceList = usbManager.deviceList.values.toList()
        _availableUsbDevices.value = deviceList
    }

    private fun scanForBluetoothDevicesInternal() {
        try {
            if (bluetoothAdapter?.isEnabled == true) {
                val devices = bluetoothAdapter.bondedDevices?.toList() ?: emptyList()
                _availableBluetoothDevices.value = devices
                updateConnectionState("Found ${devices.size} bonded Bluetooth devices")
            } else {
                updateConnectionState("Bluetooth is disabled")
                _availableBluetoothDevices.value = emptyList()
            }
        } catch (e: SecurityException) {
            updateConnectionState("Bluetooth permission not granted")
            _availableBluetoothDevices.value = emptyList()
        }
    }

    private fun sendDataToPrinter(data: ByteArray) {
        val connectionState = _connectionState.value
        when (connectionState.connectedDevice?.type) {
            DeviceType.USB -> {
                outEndpoint?.let { endpoint ->
                    usbDeviceConnection?.let { connection ->
                        val bytesTransferred = connection.bulkTransfer(endpoint, data, data.size, 5000)
                        if (bytesTransferred < 0) {
                            throw Exception("USB transfer failed")
                        }
                    }
                } ?: throw Exception("No USB endpoint available")
            }
            DeviceType.BLUETOOTH -> {
                bluetoothOutputStream?.let { outputStream ->
                    outputStream.write(data)
                    outputStream.flush()
                } ?: throw Exception("No Bluetooth output stream available")
            }
            null -> throw Exception("No device connected")
        }
    }

    private fun createTextCommands(
        text: String,
        settings: net.harutiro.escpostest.domain.entity.PrintSettings,
    ): ByteArray {
        return buildString {
            append("\u001B@") // Initialize printer

            if (settings.isBold) {
                append("\u001BE\u0001") // Bold on
            }

            if (settings.isDoubleSize) {
                append("\u001B!\u0011") // Double size on
            }

            append(text)
            append("\n")

            // Reset formatting
            append("\u001B!\u0000") // Reset text formatting
            append("\u001BE\u0000") // Bold off

            append("\n\n") // Additional line feeds
            append("\u001D\u0056\u0041\u0010") // Cut paper
        }.toByteArray(Charsets.UTF_8)
    }

    private fun getCurrentConnectedUsbDevice(): UsbDevice? {
        return _availableUsbDevices.value.find { device ->
            _connectionState.value.connectedDevice?.id == device.deviceName
        }
    }

    private fun updateConnectionState(message: String) {
        _connectionState.value = _connectionState.value.copy(statusMessage = message)
    }

    fun cleanup() {
        try {
            context.unregisterReceiver(usbReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
        disconnectInternal()
    }
}
