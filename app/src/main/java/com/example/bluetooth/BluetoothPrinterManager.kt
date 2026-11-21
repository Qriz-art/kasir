package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.PaymentMethod
import com.example.data.model.SaleTransaction
import com.example.data.model.StoreSettings
import com.example.util.formatDateTime
import com.example.util.formatRupiah
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PairedBluetoothDevice(
  val name: String,
  val address: String,
)

class BluetoothPrinterManager(private val context: Context) {

  private val bluetoothAdapter: BluetoothAdapter?
    get() {
      val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
      return manager?.adapter
    }

  fun requiredPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      arrayOf(
        Manifest.permission.BLUETOOTH_CONNECT,
        Manifest.permission.BLUETOOTH_SCAN,
      )
    } else {
      arrayOf(
        Manifest.permission.BLUETOOTH,
        Manifest.permission.BLUETOOTH_ADMIN,
      )
    }
  }

  fun hasBluetoothPermissions(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
        PackageManager.PERMISSION_GRANTED
    }
  }

  fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

  fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

  @SuppressLint("MissingPermission")
  fun getPairedDevices(): Result<List<PairedBluetoothDevice>> {
    val adapter =
      bluetoothAdapter
        ?: return Result.failure(IllegalStateException("Perangkat ini tidak memiliki Bluetooth."))
    if (!hasBluetoothPermissions()) {
      return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
    }
    if (!adapter.isEnabled) {
      return Result.failure(IllegalStateException("Bluetooth masih mati. Nyalakan Bluetooth terlebih dahulu."))
    }
    val bonded =
      adapter.bondedDevices
        ?.map { device ->
          PairedBluetoothDevice(
            name = device.name?.takeIf { it.isNotBlank() } ?: "Printer Bluetooth",
            address = device.address,
          )
        }
        ?.sortedBy { it.name.lowercase() } ?: emptyList()
    return Result.success(bonded)
  }

  @SuppressLint("MissingPermission")
  suspend fun printTransactionReceipt(
    printerAddress: String,
    transaction: SaleTransaction,
    storeSettings: StoreSettings,
  ): Result<Unit> {
    val bytes = buildEscPosReceiptBytes(transaction, storeSettings)
    return sendBytesToPrinter(printerAddress, bytes)
  }

  @SuppressLint("MissingPermission")
  suspend fun printTestReceipt(
    printerAddress: String,
    storeSettings: StoreSettings,
  ): Result<Unit> {
    val bytes = buildEscPosTestBytes(storeSettings)
    return sendBytesToPrinter(printerAddress, bytes)
  }

  @SuppressLint("MissingPermission")
  private suspend fun sendBytesToPrinter(
    printerAddress: String,
    payload: ByteArray,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      val adapter =
        bluetoothAdapter
          ?: return@withContext Result.failure(
            IllegalStateException("Perangkat tidak mendukung Bluetooth.")
          )
      if (!hasBluetoothPermissions()) {
        return@withContext Result.failure(
          SecurityException("Izin Bluetooth diperlukan untuk mencetak struk.")
        )
      }
      if (!adapter.isEnabled) {
        return@withContext Result.failure(
          IllegalStateException("Bluetooth belum aktif. Aktifkan Bluetooth terlebih dahulu.")
        )
      }
      if (printerAddress.isBlank()) {
        return@withContext Result.failure(
          IllegalStateException("Belum ada printer yang dipilih di menu Toko.")
        )
      }

      var socket: android.bluetooth.BluetoothSocket? = null
      try {
        if (adapter.isDiscovering) {
          adapter.cancelDiscovery()
        }
        val device: BluetoothDevice = adapter.getRemoteDevice(printerAddress)
        socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        socket.connect()
        val output = socket.outputStream
        output.write(payload)
        output.flush()
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(
          IllegalStateException(
            "Gagal terhubung ke printer ($printerAddress). Pastikan printer menyala dan dalam jangkauan. (${e.localizedMessage ?: "Connection failed"})"
          )
        )
      } finally {
        try {
          socket?.close()
        } catch (_: Exception) {}
      }
    }

  fun buildPlainTextReceipt(
    transaction: SaleTransaction,
    storeSettings: StoreSettings,
  ): String {
    val storeName =
      transaction.storeNameSnapshot.ifBlank { storeSettings.storeName.ifBlank { "Toko Saya" } }
    val width = 32
    val line = "-".repeat(width)
    val sb = StringBuilder()
    sb.appendLine(centerText(storeName.uppercase(), width))
    if (storeSettings.storeAddress.isNotBlank()) {
      sb.appendLine(centerText(storeSettings.storeAddress, width))
    }
    if (storeSettings.storePhone.isNotBlank()) {
      sb.appendLine(centerText("Telp: ${storeSettings.storePhone}", width))
    }
    sb.appendLine(line)
    sb.appendLine("No: ${transaction.invoiceNumber}")
    sb.appendLine("Tgl: ${formatDateTime(transaction.createdAt)}")
    if (transaction.customerName.isNotBlank()) {
      sb.appendLine("Pelanggan: ${transaction.customerName}")
    }
    sb.appendLine(line)
    for (item in transaction.items) {
      sb.appendLine(item.productName.take(width))
      val left = "  ${item.quantity} ${item.unit} x ${formatRupiah(item.unitPrice)}"
      val right = formatRupiah(item.subtotal)
      sb.appendLine(padColumns(left, right, width))
    }
    sb.appendLine(line)
    sb.appendLine(padColumns("TOTAL", formatRupiah(transaction.totalAmount), width))
    val methodLabel = PaymentMethod.fromRaw(transaction.paymentMethod).label
    sb.appendLine(padColumns("Bayar ($methodLabel)", formatRupiah(transaction.amountPaid), width))
    if (transaction.changeAmount > 0L || methodLabel == PaymentMethod.TUNAI.label) {
      sb.appendLine(padColumns("Kembali", formatRupiah(transaction.changeAmount), width))
    }
    sb.appendLine(line)
    val footer = storeSettings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" }
    sb.appendLine(centerText(footer, width))
    return sb.toString()
  }

  private fun buildEscPosReceiptBytes(
    transaction: SaleTransaction,
    storeSettings: StoreSettings,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    val charset = Charset.forName("UTF-8")
    val storeName =
      transaction.storeNameSnapshot.ifBlank { storeSettings.storeName.ifBlank { "Toko Saya" } }
    val divider = "--------------------------------\n"

    // Initialize printer
    out.write(byteArrayOf(0x1B, 0x40))
    // Align center + bold + double height for store name
    out.write(byteArrayOf(0x1B, 0x61, 0x01))
    out.write(byteArrayOf(0x1B, 0x45, 0x01))
    out.write(byteArrayOf(0x1D, 0x21, 0x11))
    out.write("$storeName\n".toByteArray(charset))
    // Normal size & bold off
    out.write(byteArrayOf(0x1D, 0x21, 0x00))
    out.write(byteArrayOf(0x1B, 0x45, 0x00))

    if (storeSettings.storeAddress.isNotBlank()) {
      out.write("${storeSettings.storeAddress}\n".toByteArray(charset))
    }
    if (storeSettings.storePhone.isNotBlank()) {
      out.write("Telp: ${storeSettings.storePhone}\n".toByteArray(charset))
    }

    // Align left
    out.write(byteArrayOf(0x1B, 0x61, 0x00))
    out.write(divider.toByteArray(charset))
    out.write("No  : ${transaction.invoiceNumber}\n".toByteArray(charset))
    out.write("Tgl : ${formatDateTime(transaction.createdAt)}\n".toByteArray(charset))
    if (transaction.customerName.isNotBlank()) {
      out.write("Plg : ${transaction.customerName}\n".toByteArray(charset))
    }
    out.write(divider.toByteArray(charset))

    for (item in transaction.items) {
      out.write("${item.productName.take(32)}\n".toByteArray(charset))
      val left = " ${item.quantity}x ${formatRupiah(item.unitPrice)}"
      val right = formatRupiah(item.subtotal)
      out.write("${padColumns(left, right, 32)}\n".toByteArray(charset))
    }

    out.write(divider.toByteArray(charset))
    // Bold Total
    out.write(byteArrayOf(0x1B, 0x45, 0x01))
    out.write("${padColumns("TOTAL", formatRupiah(transaction.totalAmount), 32)}\n".toByteArray(charset))
    out.write(byteArrayOf(0x1B, 0x45, 0x00))

    val methodLabel = PaymentMethod.fromRaw(transaction.paymentMethod).label
    out.write(
      "${padColumns("Bayar ($methodLabel)", formatRupiah(transaction.amountPaid), 32)}\n"
        .toByteArray(charset)
    )
    if (transaction.changeAmount > 0L || methodLabel == PaymentMethod.TUNAI.label) {
      out.write(
        "${padColumns("Kembali", formatRupiah(transaction.changeAmount), 32)}\n"
          .toByteArray(charset)
      )
    }
    out.write(divider.toByteArray(charset))

    // Center footer
    out.write(byteArrayOf(0x1B, 0x61, 0x01))
    val footer = storeSettings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" }
    out.write("$footer\n\n\n".toByteArray(charset))
    // Partial paper cut (ignored gracefully by printers without cutter)
    out.write(byteArrayOf(0x1D, 0x56, 0x01))
    return out.toByteArray()
  }

  private fun buildEscPosTestBytes(storeSettings: StoreSettings): ByteArray {
    val out = ByteArrayOutputStream()
    val charset = Charset.forName("UTF-8")
    val storeName = storeSettings.storeName.ifBlank { "KasirKita" }
    out.write(byteArrayOf(0x1B, 0x40))
    out.write(byteArrayOf(0x1B, 0x61, 0x01))
    out.write(byteArrayOf(0x1B, 0x45, 0x01))
    out.write("$storeName\n".toByteArray(charset))
    out.write(byteArrayOf(0x1B, 0x45, 0x00))
    out.write("--------------------------------\n".toByteArray(charset))
    out.write("TES CETAK PRINTER BLUETOOTH\n".toByteArray(charset))
    out.write("Koneksi Printer Berhasil!\n".toByteArray(charset))
    out.write("--------------------------------\n\n\n".toByteArray(charset))
    out.write(byteArrayOf(0x1D, 0x56, 0x01))
    return out.toByteArray()
  }

  private fun centerText(text: String, width: Int): String {
    if (text.length >= width) return text.take(width)
    val pad = (width - text.length) / 2
    return " ".repeat(pad) + text
  }

  private fun padColumns(left: String, right: String, width: Int): String {
    val totalLen = left.length + right.length
    return if (totalLen >= width) {
      "$left $right"
    } else {
      left + " ".repeat(width - totalLen) + right
    }
  }

  companion object {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
  }
}
