package net.harutiro.escpostest.domain.usecase

import net.harutiro.escpostest.domain.entity.PrinterDevice
import net.harutiro.escpostest.domain.repository.PrinterRepository

class ConnectToPrinterUseCase(
    private val printerRepository: PrinterRepository,
) {
    suspend operator fun invoke(device: PrinterDevice): Result<Unit> {
        return printerRepository.connectToDevice(device)
    }
}

class DisconnectPrinterUseCase(
    private val printerRepository: PrinterRepository,
) {
    suspend operator fun invoke(): Result<Unit> {
        return printerRepository.disconnect()
    }
}
