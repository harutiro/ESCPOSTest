package net.harutiro.escpostest.domain.repository

import kotlinx.coroutines.flow.Flow
import net.harutiro.escpostest.domain.entity.ConnectionState
import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintResult
import net.harutiro.escpostest.domain.entity.PrinterDevice

interface PrinterRepository {
    fun getConnectionState(): Flow<ConnectionState>

    fun getAvailableDevices(): Flow<List<PrinterDevice>>

    suspend fun connectToDevice(device: PrinterDevice): Result<Unit>

    suspend fun disconnect(): Result<Unit>

    suspend fun print(printJob: PrintJob): Result<PrintResult>

    suspend fun scanForDevices(): Result<Unit>
}
