package net.harutiro.escpostest.data.datasource

import android.bluetooth.BluetoothDevice
import android.hardware.usb.UsbDevice
import kotlinx.coroutines.flow.Flow
import net.harutiro.escpostest.domain.entity.ConnectionState
import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintResult

interface PrinterDataSource {
    fun getConnectionState(): Flow<ConnectionState>

    fun getAvailableUsbDevices(): Flow<List<UsbDevice>>

    fun getAvailableBluetoothDevices(): Flow<List<BluetoothDevice>>

    suspend fun connectToUsbDevice(device: UsbDevice): Result<Unit>

    suspend fun connectToBluetoothDevice(device: BluetoothDevice): Result<Unit>

    suspend fun disconnect(): Result<Unit>

    suspend fun sendPrintJob(printJob: PrintJob): Result<PrintResult>

    suspend fun scanForUsbDevices(): Result<Unit>

    suspend fun scanForBluetoothDevices(): Result<Unit>
}
