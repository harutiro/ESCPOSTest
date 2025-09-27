package net.harutiro.escpostest.domain.entity

data class ConnectionState(
    val isConnected: Boolean = false,
    val connectedDevice: PrinterDevice? = null,
    val statusMessage: String = "",
)

sealed class PrintResult {
    object Success : PrintResult()

    data class Error(val message: String) : PrintResult()
}
