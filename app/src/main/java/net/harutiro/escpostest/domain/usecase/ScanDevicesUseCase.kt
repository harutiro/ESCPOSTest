package net.harutiro.escpostest.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import net.harutiro.escpostest.domain.entity.ConnectionState
import net.harutiro.escpostest.domain.entity.PrinterDevice
import net.harutiro.escpostest.domain.repository.PrinterRepository

class ScanDevicesUseCase(
    private val printerRepository: PrinterRepository,
) {
    suspend fun execute(): Result<Unit> {
        return printerRepository.scanForDevices()
    }

    fun observeDevices(): Flow<List<PrinterDevice>> {
        return printerRepository.getAvailableDevices()
    }

    fun observeConnectionState(): Flow<ConnectionState> {
        return printerRepository.getConnectionState()
    }

    fun observeBluetoothState(): Flow<Boolean> {
        // This would need to be implemented to observe Bluetooth adapter state
        // For now, return a default value
        return printerRepository.getConnectionState().map { true }
    }
}
