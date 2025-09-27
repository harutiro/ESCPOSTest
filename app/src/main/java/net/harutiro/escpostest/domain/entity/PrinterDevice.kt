package net.harutiro.escpostest.domain.entity

data class PrinterDevice(
    val id: String,
    val name: String,
    val type: DeviceType,
    val isConnected: Boolean = false,
)

enum class DeviceType {
    USB,
    BLUETOOTH,
}
