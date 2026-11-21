package com.example.bluetooth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.printerDataStore by preferencesDataStore(name = "kasir_printer_prefs")

data class SavedPrinter(
  val name: String = "",
  val address: String = "",
) {
  val isConfigured: Boolean get() = address.isNotBlank()
}

class PrinterPreferences(private val context: Context) {
  private val keyPrinterName = stringPreferencesKey("printer_name")
  private val keyPrinterAddress = stringPreferencesKey("printer_address")

  val savedPrinter: Flow<SavedPrinter> =
    context.printerDataStore.data.map { prefs ->
      SavedPrinter(
        name = prefs[keyPrinterName] ?: "",
        address = prefs[keyPrinterAddress] ?: "",
      )
    }

  suspend fun savePrinter(name: String, address: String) {
    context.printerDataStore.edit { prefs ->
      prefs[keyPrinterName] = name
      prefs[keyPrinterAddress] = address
    }
  }

  suspend fun clearPrinter() {
    context.printerDataStore.edit { prefs ->
      prefs.remove(keyPrinterName)
      prefs.remove(keyPrinterAddress)
    }
  }
}
