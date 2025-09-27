package net.harutiro.escpostest.domain.usecase

import net.harutiro.escpostest.domain.entity.PrintJob
import net.harutiro.escpostest.domain.entity.PrintResult
import net.harutiro.escpostest.domain.repository.PrinterRepository

class PrintUseCase(
    private val printerRepository: PrinterRepository,
) {
    suspend operator fun invoke(printJob: PrintJob): Result<PrintResult> {
        return printerRepository.print(printJob)
    }
}
