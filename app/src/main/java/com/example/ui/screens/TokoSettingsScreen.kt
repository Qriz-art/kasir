package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bluetooth.BluetoothPrinterManager
import com.example.bluetooth.PairedBluetoothDevice
import com.example.bluetooth.SavedPrinter
import com.example.data.model.StoreSettings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.ProfitGreen

@Composable
fun TokoSettingsScreen(
  storeSettings: StoreSettings,
  savedPrinter: SavedPrinter,
  userEmail: String,
  printerManager: BluetoothPrinterManager,
  isProcessing: Boolean,
  onSaveStoreSettings: (String, String, String, String) -> Unit,
  onSelectPrinter: (String, String) -> Unit,
  onClearPrinter: () -> Unit,
  onTestPrint: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var storeName by remember(storeSettings.storeName) { mutableStateOf(storeSettings.storeName) }
  var storeAddress by remember(storeSettings.storeAddress) { mutableStateOf(storeSettings.storeAddress) }
  var storePhone by remember(storeSettings.storePhone) { mutableStateOf(storeSettings.storePhone) }
  var receiptFooter by remember(storeSettings.receiptFooter) {
    mutableStateOf(storeSettings.receiptFooter)
  }

  var pairedDevices by remember { mutableStateOf<List<PairedBluetoothDevice>>(emptyList()) }
  var bluetoothStatusNote by remember { mutableStateOf<String?>(null) }

  fun refreshPairedPrinters() {
    printerManager.getPairedDevices().fold(
      onSuccess = { list ->
        pairedDevices = list
        bluetoothStatusNote =
          if (list.isEmpty()) {
            "Belum ada perangkat Bluetooth yang dipasangkan (pair) di Pengaturan HP."
          } else {
            "Ditemukan ${list.size} perangkat Bluetooth terpasang. Pilih printer thermal Anda:"
          }
      },
      onFailure = { err ->
        bluetoothStatusNote = err.localizedMessage ?: "Tidak dapat membaca perangkat Bluetooth."
      },
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
      val granted = results.values.any { it } || printerManager.hasBluetoothPermissions()
      if (granted) {
        refreshPairedPrinters()
      } else {
        bluetoothStatusNote =
          "Izin Bluetooth ditolak. Izinkan akses Bluetooth di Pengaturan agar bisa mencetak struk."
      }
    }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    // Store Identity Card
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.size(40.dp),
            ) {
              Icon(
                Icons.Rounded.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(8.dp),
              )
            }
            Column {
              Text(
                text = "Identitas & Nama Toko",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Nama toko tampil di beranda kasir dan bagian atas struk.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          OutlinedTextField(
            value = storeName,
            onValueChange = { storeName = it },
            label = { Text("Nama Toko *") },
            placeholder = { Text("Contoh: Warung Maju Jaya") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("store_name_input"),
          )

          OutlinedTextField(
            value = storeAddress,
            onValueChange = { storeAddress = it },
            label = { Text("Alamat Toko (Opsional)") },
            placeholder = { Text("Jl. Sudirman No. 45, Bandung") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = storePhone,
            onValueChange = { storePhone = it },
            label = { Text("No. HP / WhatsApp Toko") },
            placeholder = { Text("0812-xxxx-xxxx") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = receiptFooter,
            onValueChange = { receiptFooter = it },
            label = { Text("Catatan Kaki Struk") },
            placeholder = { Text("Terima kasih telah berbelanja!") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )

          Button(
            onClick = { onSaveStoreSettings(storeName, storeAddress, storePhone, receiptFooter) },
            enabled = storeName.trim().isNotEmpty() && !isProcessing,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_store_settings_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Simpan Profil Toko")
          }
        }
      }
    }

    // Bluetooth Printer Card
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.size(40.dp),
            ) {
              Icon(
                Icons.Rounded.Bluetooth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(8.dp),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Printer Struk Bluetooth (58mm)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Pasangkan printer thermal di Bluetooth HP, lalu pilih di sini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (savedPrinter.isConfigured) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = ProfitGreen,
                  )
                  Column {
                    Text(
                      text = savedPrinter.name,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = savedPrinter.address,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                TextButton(onClick = onClearPrinter) {
                  Text("Lepas", color = AlertRed)
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                if (printerManager.hasBluetoothPermissions()) {
                  refreshPairedPrinters()
                } else {
                  permissionLauncher.launch(printerManager.requiredPermissions())
                }
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("scan_printers_button"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Cari Printer")
            }

            Button(
              onClick = {
                if (printerManager.hasBluetoothPermissions()) {
                  onTestPrint()
                } else {
                  permissionLauncher.launch(printerManager.requiredPermissions())
                }
              },
              enabled = savedPrinter.isConfigured && !isProcessing,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("test_print_button"),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Tes Cetak")
            }
          }

          if (bluetoothStatusNote != null) {
            Text(
              text = bluetoothStatusNote ?: "",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (pairedDevices.isNotEmpty()) {
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              for (device in pairedDevices) {
                val isSelected = savedPrinter.address == device.address
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clickable { onSelectPrinter(device.name, device.address) }
                      .padding(vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  RadioButton(
                    selected = isSelected,
                    onClick = { onSelectPrinter(device.name, device.address) },
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(device.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                      device.address,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Account Card
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Akun & Cadangan Cloud",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (userEmail.isNotBlank()) "Masuk sebagai: $userEmail" else "Terhubung dengan Google",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.Logout,
              contentDescription = null,
              tint = AlertRed,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Keluar Akun", color = AlertRed)
          }
        }
      }
    }
  }
}
