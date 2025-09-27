package net.harutiro.escpostest.data.repository

import android.bluetooth.BluetoothDevice
import android.hardware.usb.UsbDevice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import net.harutiro.escpostest.data.datasource.PrinterDataSource
import net.harutiro.escpostest.domain.entity.ConnectionState
import net.harutiro.escpostest.domain.entity.DeviceType
import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintResult
import net.harutiro.escpostest.domain.entity.PrinterDevice
import net.harutiro.escpostest.domain.repository.PrinterRepository

class PrinterRepositoryImpl(
    private val printerDataSource: PrinterDataSource,
) : PrinterRepository {
    override fun getConnectionState(): Flow<ConnectionState> {
        return printerDataSource.getConnectionState()
    }

    override fun getAvailableDevices(): Flow<List<PrinterDevice>> {
        return combine(
            printerDataSource.getAvailableUsbDevices(),
            printerDataSource.getAvailableBluetoothDevices(),
        ) { usbDevices, bluetoothDevices ->
            val allDevices = mutableListOf<PrinterDevice>()

            // Convert USB devices
            allDevices.addAll(
                usbDevices.map { usbDevice ->
                    PrinterDevice(
                        id = usbDevice.deviceName,
                        name = usbDevice.deviceName,
                        type = DeviceType.USB,
                        isConnected = false,
                    )
                },
            )

            // Convert Bluetooth devices
            allDevices.addAll(
                bluetoothDevices.map { bluetoothDevice ->
                    PrinterDevice(
                        id = bluetoothDevice.address,
                        name = bluetoothDevice.name ?: "Unknown Device",
                        type = DeviceType.BLUETOOTH,
                        isConnected = false,
                    )
                },
            )

            allDevices
        }
    }

    override suspend fun connectToDevice(device: PrinterDevice): Result<Unit> {
        return when (device.type) {
            DeviceType.USB -> {
                val usbDevice = findUsbDeviceById(device.id)
                if (usbDevice != null) {
                    printerDataSource.connectToUsbDevice(usbDevice)
                } else {
                    Result.failure(Exception("USB device not found"))
                }
            }
            DeviceType.BLUETOOTH -> {
                val bluetoothDevice = findBluetoothDeviceById(device.id)
                if (bluetoothDevice != null) {
                    printerDataSource.connectToBluetoothDevice(bluetoothDevice)
                } else {
                    Result.failure(Exception("Bluetooth device not found"))
                }
            }
        }
    }

    override suspend fun disconnect(): Result<Unit> {
        return printerDataSource.disconnect()
    }

    override suspend fun print(printJob: PrintJob): Result<PrintResult> {
        return printerDataSource.sendPrintJob(printJob)
    }

    override suspend fun scanForDevices(): Result<Unit> {
        val usbResult = printerDataSource.scanForUsbDevices()
        val bluetoothResult = printerDataSource.scanForBluetoothDevices()

        return if (usbResult.isSuccess && bluetoothResult.isSuccess) {
            Result.success(Unit)
        } else {
            val errors =
                listOfNotNull(
                    usbResult.exceptionOrNull(),
                    bluetoothResult.exceptionOrNull(),
                )
            if (errors.isNotEmpty()) {
                Result.failure(Exception("Scan errors: ${errors.joinToString { it.message ?: "Unknown" }}"))
            } else {
                Result.success(Unit)
            }
        }
    }

    private suspend fun findUsbDeviceById(id: String): UsbDevice? {
        return printerDataSource.getAvailableUsbDevices().first().find { it.deviceName == id }
    }

    private suspend fun findBluetoothDeviceById(id: String): BluetoothDevice? {
        return printerDataSource.getAvailableBluetoothDevices().first().find { it.address == id }
    }
}
