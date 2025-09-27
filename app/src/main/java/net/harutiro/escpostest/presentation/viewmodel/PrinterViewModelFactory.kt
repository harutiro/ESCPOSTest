package net.harutiro.escpostest.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import net.harutiro.escpostest.data.datasource.PrinterDataSourceImpl
import net.harutiro.escpostest.data.repository.PrinterRepositoryImpl
import net.harutiro.escpostest.domain.usecase.ConnectToPrinterUseCase
import net.harutiro.escpostest.domain.usecase.DisconnectPrinterUseCase
import net.harutiro.escpostest.domain.usecase.PrintUseCase
import net.harutiro.escpostest.domain.usecase.ScanDevicesUseCase

class PrinterViewModelFactory(
    private val context: Context,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PrinterViewModel::class.java)) {
            val dataSource = PrinterDataSourceImpl(context)
            val repository = PrinterRepositoryImpl(dataSource)

            val connectToPrinterUseCase = ConnectToPrinterUseCase(repository)
            val disconnectPrinterUseCase = DisconnectPrinterUseCase(repository)
            val printUseCase = PrintUseCase(repository)
            val scanDevicesUseCase = ScanDevicesUseCase(repository)

            return PrinterViewModel(
                connectToPrinterUseCase,
                disconnectPrinterUseCase,
                printUseCase,
                scanDevicesUseCase,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
