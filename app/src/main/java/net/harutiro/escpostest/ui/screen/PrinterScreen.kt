package net.harutiro.escpostest.ui.screen

import android.bluetooth.BluetoothDevice
import android.hardware.usb.UsbDevice
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.ActivityCompat
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.unit.dp
import net.harutiro.escpostest.ui.theme.ESCPOSTestTheme
import net.harutiro.escpostest.domain.entity.PaperSize
import net.harutiro.escpostest.presentation.viewmodel.PrinterViewModel

@Composable
fun PrinterScreen(
    viewModel: PrinterViewModel,
    modifier: Modifier = Modifier,
    onImageSelect: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val scrollState = rememberScrollState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Connection Status
        ConnectionStatusCard(
            isConnected = uiState.connectionState.isConnected,
            connectionType = uiState.connectionState.connectedDevice?.type?.name,
            connectedDevice = uiState.connectionState.connectedDevice?.name ?: "",
        )

        // USB and Bluetooth Devices
        DeviceListCard(
            devices = uiState.devices.availableDevices,
            isBluetoothEnabled = uiState.devices.isBluetoothEnabled,
            onDeviceSelect = { device ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.ConnectToDevice(device))
            },
            onRefresh = {
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.ScanDevices)
            },
        )

        // Print Text Input
        PrintTextCard(
            printText = uiState.printText,
            onTextChange = { text ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.UpdatePrintText(text))
            },
            onPrintClick = {
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.PrintText)
            },
            isConnected = uiState.connectionState.isConnected,
            isBold = uiState.printSettings.isBold,
            isDoubleSize = uiState.printSettings.isDoubleSize,
            useImageMode = uiState.printSettings.useImageMode,
            paperSize = uiState.printSettings.paperSize,
            onBoldChange = { isBold ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.UpdateBoldSetting(isBold))
            },
            onDoubleSizeChange = { isDoubleSize ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.UpdateDoubleSizeSetting(isDoubleSize))
            },
            onImageModeChange = { useImageMode ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.UpdateImageModeSetting(useImageMode))
            },
            onPaperSizeChange = { paperSize ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.UpdatePaperSize(paperSize))
            },
        )

        // Advanced Print Functions
        AdvancedPrintCard(
            isConnected = uiState.connectionState.isConnected,
            onPrintQRCode = { text ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.PrintQRCode(text))
            },
            onPrintBarcode = { data ->
                viewModel.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.PrintBarcode(data))
            },
            onPrintImage = onImageSelect,
        )

        // Status Message
        StatusCard(statusMessage = uiState.connectionState.statusMessage)
    }
}

@Composable
private fun ConnectionStatusCard(
    isConnected: Boolean,
    connectionType: String?,
    connectedDevice: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (isConnected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "接続状態",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isConnected) "接続中" else "未接続",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (isConnected && connectedDevice.isNotEmpty()) {
                Text(
                    text = "デバイス: $connectedDevice",
                    style = MaterialTheme.typography.bodyMedium,
                )
                connectionType?.let { type ->
                    Text(
                        text = "接続方式: $type",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceListCard(
    devices: List<net.harutiro.escpostest.domain.entity.PrinterDevice>,
    isBluetoothEnabled: Boolean,
    onDeviceSelect: (net.harutiro.escpostest.domain.entity.PrinterDevice) -> Unit,
    onRefresh: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "利用可能なデバイス",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Button(onClick = onRefresh) {
                    Text("更新")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (!isBluetoothEnabled) {
                Text(
                    text = "Bluetoothが無効です",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (devices.isEmpty()) {
                Text(
                    text = "デバイスが見つかりません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(150.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(devices) { device ->
                        PrinterDeviceItem(
                            device = device,
                            onSelect = { onDeviceSelect(device) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrinterDeviceItem(
    device: net.harutiro.escpostest.domain.entity.PrinterDevice,
    onSelect: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${device.type} - ${device.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onSelect,
                enabled = !device.isConnected,
            ) {
                Text(if (device.isConnected) "接続済み" else "接続")
            }
        }
    }
}

@Composable
private fun UsbDeviceListCard(
    devices: List<UsbDevice>,
    onDeviceSelect: (UsbDevice) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "利用可能なUSBデバイス",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (devices.isEmpty()) {
                Text(
                    text = "USBデバイスが見つかりません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(150.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(devices) { device ->
                        DeviceItem(
                            device = device,
                            onSelect = { onDeviceSelect(device) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceItem(
    device: UsbDevice,
    onSelect: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = device.deviceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Vendor ID: ${device.vendorId}, Product ID: ${device.productId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onSelect,
            ) {
                Text("接続")
            }
        }
    }
}

@Composable
private fun PrintTextCard(
    printText: String,
    onTextChange: (String) -> Unit,
    onPrintClick: () -> Unit,
    isConnected: Boolean,
    isBold: Boolean,
    isDoubleSize: Boolean,
    useImageMode: Boolean,
    paperSize: PaperSize,
    onBoldChange: (Boolean) -> Unit,
    onDoubleSizeChange: (Boolean) -> Unit,
    onImageModeChange: (Boolean) -> Unit,
    onPaperSizeChange: (PaperSize) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "印刷テキスト",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = printText,
                onValueChange = onTextChange,
                label = { Text("印刷するテキストを入力") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 5,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Print Options
            Text(
                text = "印刷オプション",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = isBold,
                    onCheckedChange = onBoldChange,
                )
                Text(
                    text = "太字",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = isDoubleSize,
                    onCheckedChange = onDoubleSizeChange,
                )
                Text(
                    text = "倍角",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = useImageMode,
                    onCheckedChange = onImageModeChange,
                )
                Text(
                    text = "画像モード（日本語対応）",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }

            // Paper Size Selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "用紙サイズ:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )

                var expanded by remember { mutableStateOf(false) }

                TextButton(
                    onClick = { expanded = true },
                ) {
                    Text(text = paperSize.displayName)
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    PaperSize.entries.forEach { size ->
                        DropdownMenuItem(
                            text = { Text(size.displayName) },
                            onClick = {
                                onPaperSizeChange(size)
                                expanded = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onPrintClick,
                modifier = Modifier.fillMaxWidth(),
                enabled = isConnected && printText.isNotEmpty(),
            ) {
                Text("印刷")
            }
        }
    }
}

@Composable
private fun BluetoothDeviceListCard(
    devices: List<BluetoothDevice>,
    isBluetoothEnabled: Boolean,
    onDeviceSelect: (BluetoothDevice) -> Unit,
    onRefresh: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "利用可能なBluetoothデバイス",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = onRefresh,
                ) {
                    Text("更新")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (!isBluetoothEnabled) {
                Text(
                    text = "Bluetoothが無効です",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (devices.isEmpty()) {
                Text(
                    text = "ペアリング済みのBluetoothデバイスが見つかりません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(150.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(devices) { device ->
                        BluetoothDeviceItem(
                            device = device,
                            onSelect = { onDeviceSelect(device) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothDeviceItem(
    device: BluetoothDevice,
    onSelect: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                val deviceName = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                            device.name ?: "Unknown Device"
                        } else {
                            "Unknown Device (No Permission)"
                        }
                    } else {
                        device.name ?: "Unknown Device"
                    }
                } catch (e: SecurityException) {
                    "Unknown Device (Permission Error)"
                }

                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Address: ${device.address}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onSelect,
            ) {
                Text("接続")
            }
        }
    }
}

@Composable
private fun AdvancedPrintCard(
    isConnected: Boolean,
    onPrintQRCode: (String) -> Unit,
    onPrintBarcode: (String) -> Unit,
    onPrintImage: () -> Unit,
) {
    var qrCodeText by remember { mutableStateOf("") }
    var barcodeData by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "拡張印刷機能",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // QR Code Section
            Text(
                text = "QRコード印刷",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = qrCodeText,
                    onValueChange = { qrCodeText = it },
                    label = { Text("QRコードデータ") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Button(
                    onClick = { onPrintQRCode(qrCodeText) },
                    enabled = isConnected && qrCodeText.isNotEmpty(),
                ) {
                    Text("印刷")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Barcode Section
            Text(
                text = "バーコード印刷",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = barcodeData,
                    onValueChange = { barcodeData = it },
                    label = { Text("バーコードデータ") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Button(
                    onClick = { onPrintBarcode(barcodeData) },
                    enabled = isConnected && barcodeData.isNotEmpty(),
                ) {
                    Text("印刷")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Image Section
            Text(
                text = "画像印刷",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onPrintImage,
                enabled = isConnected,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("画像を選択して印刷")
            }
        }
    }
}

@Composable
private fun StatusCard(statusMessage: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "ステータス",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage.ifEmpty { "準備完了" },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PrinterScreenPreview() {
    ESCPOSTestTheme {
        // Preview is not functional for ViewModels
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ConnectionStatusCard(
                isConnected = false,
                connectionType = null,
                connectedDevice = "",
            )
            StatusCard(statusMessage = "プレビューモード")
        }
    }
}
