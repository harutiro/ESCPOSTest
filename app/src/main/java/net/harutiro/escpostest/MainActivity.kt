package net.harutiro.escpostest

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import net.harutiro.escpostest.presentation.viewmodel.PrinterViewModel
import net.harutiro.escpostest.presentation.viewmodel.PrinterViewModelFactory
import net.harutiro.escpostest.ui.screen.PrinterScreen
import net.harutiro.escpostest.ui.theme.ESCPOSTestTheme

class MainActivity : ComponentActivity() {
    private var printerViewModel: PrinterViewModel? = null

    private val bluetoothPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { permissions ->
            // 権限結果を受け取った後、デバイススキャンを再実行
            printerViewModel?.handleEvent(net.harutiro.escpostest.presentation.state.PrinterUiEvent.ScanDevices)
        }

    private val imagePickerLauncher =
        registerForActivityResult(
            ActivityResultContracts.GetContent(),
        ) { uri ->
            uri?.let { imageUri ->
                try {
                    val inputStream = contentResolver.openInputStream(imageUri)
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    inputStream?.close()

                    if (bitmap != null) {
                        // Bitmap to ByteArray conversion would be needed here
                        // For now, show a message that this needs implementation
                        // printerViewModel?.handleEvent(PrinterUiEvent.PrintImage(imageData))
                    }
                } catch (e: Exception) {
                    // Error handling would be part of the new event system
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Bluetooth権限をリクエスト
        requestBluetoothPermissions()
        setContent {
            ESCPOSTestTheme {
                val factory = PrinterViewModelFactory(this@MainActivity)
                val viewModel: PrinterViewModel = viewModel(factory = factory)
                printerViewModel = viewModel

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PrinterScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding),
                        onImageSelect = { imagePickerLauncher.launch("image/*") },
                    )
                }
            }
        }
    }

    private fun requestBluetoothPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12以降
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        } else {
            // Android 11以前
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_ADMIN)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            bluetoothPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }
}
