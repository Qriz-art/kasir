package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.bluetooth.SavedPrinter
import com.example.data.model.PaymentMethod
import com.example.data.model.SaleTransaction
import com.example.data.model.StoreSettings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.formatDateTime
import com.example.util.formatRupiah

@Composable
fun ReceiptPreviewDialog(
  transaction: SaleTransaction,
  storeSettings: StoreSettings,
  savedPrinter: SavedPrinter,
  plainReceiptText: String,
  isPrinting: Boolean,
  onPrintBluetooth: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val storeName =
    transaction.storeNameSnapshot.ifBlank { storeSettings.storeName.ifBlank { "Toko Saya" } }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 4.dp,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Header bar
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = ProfitGreen,
              modifier = Modifier.size(24.dp),
            )
            Text(
              text = "Struk Transaksi",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_receipt_button"),
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Tutup struk")
          }
        }

        // Thermal paper preview area
        Column(
          modifier =
            Modifier.weight(1f, fill = false)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
          Surface(
            color = Color(0xFFFFFDF8),
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = storeName.uppercase(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color(0xFF1A1C1B),
                textAlign = TextAlign.Center,
              )
              if (storeSettings.storeAddress.isNotBlank()) {
                Text(
                  text = storeSettings.storeAddress,
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 11.sp,
                  color = Color(0xFF4A504E),
                  textAlign = TextAlign.Center,
                )
              }
              if (storeSettings.storePhone.isNotBlank()) {
                Text(
                  text = "Telp: ${storeSettings.storePhone}",
                  fontFamily = JetBrainsMonoFamily,
                  fontSize = 11.sp,
                  color = Color(0xFF4A504E),
                  textAlign = TextAlign.Center,
                )
              }

              Spacer(modifier = Modifier.height(10.dp))
              HorizontalDivider(color = Color(0xFFD0D5D2))
              Spacer(modifier = Modifier.height(8.dp))

              ReceiptMetaRow("No. Struk", transaction.invoiceNumber)
              ReceiptMetaRow("Waktu", formatDateTime(transaction.createdAt))
              if (transaction.customerName.isNotBlank()) {
                ReceiptMetaRow("Pelanggan", transaction.customerName)
              }

              Spacer(modifier = Modifier.height(8.dp))
              HorizontalDivider(color = Color(0xFFD0D5D2))
              Spacer(modifier = Modifier.height(8.dp))

              for (item in transaction.items) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                  Text(
                    text = item.productName,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Color(0xFF1A1C1B),
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "  ${item.quantity} ${item.unit} x ${formatRupiah(item.unitPrice)}",
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.sp,
                      color = Color(0xFF5A6260),
                    )
                    Text(
                      text = formatRupiah(item.subtotal),
                      fontFamily = JetBrainsMonoFamily,
                      fontWeight = FontWeight.Medium,
                      fontSize = 12.sp,
                      color = Color(0xFF1A1C1B),
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(8.dp))
              HorizontalDivider(color = Color(0xFFD0D5D2))
              Spacer(modifier = Modifier.height(8.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "TOTAL",
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp,
                  color = Color(0xFF1A1C1B),
                )
                Text(
                  text = formatRupiah(transaction.totalAmount),
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 14.sp,
                  color = Color(0xFF1A1C1B),
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              ReceiptMetaRow(
                "Bayar (${PaymentMethod.fromRaw(transaction.paymentMethod).label})",
                formatRupiah(transaction.amountPaid),
              )
              ReceiptMetaRow("Kembali", formatRupiah(transaction.changeAmount))

              Spacer(modifier = Modifier.height(10.dp))
              HorizontalDivider(color = Color(0xFFD0D5D2))
              Spacer(modifier = Modifier.height(10.dp))

              Text(
                text = storeSettings.receiptFooter.ifBlank { "Terima kasih telah berbelanja!" },
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = Color(0xFF4A504E),
                textAlign = TextAlign.Center,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
          ) {
            Text(
              text =
                if (savedPrinter.isConfigured) {
                  "Printer Bluetooth siap: ${savedPrinter.name}"
                } else {
                  "Tip: Pilih printer thermal Bluetooth Anda di menu Toko agar cetak struk langsung berjalan."
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Actions
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onPrintBluetooth,
            enabled = !isPrinting,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("print_bluetooth_button"),
          ) {
            Icon(Icons.Rounded.Print, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (isPrinting) "Mengirim ke Printer..." else "Cetak Struk Bluetooth",
              style = MaterialTheme.typography.titleSmall,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val shareIntent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Struk ${transaction.invoiceNumber}")
                    putExtra(Intent.EXTRA_TEXT, plainReceiptText)
                  }
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan Struk"))
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("share_receipt_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Bagikan")
            }

            OutlinedButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("done_receipt_button"),
            ) {
              Text("Selesai")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      fontFamily = JetBrainsMonoFamily,
      fontSize = 11.sp,
      color = Color(0xFF5A6260),
    )
    Text(
      text = value,
      fontFamily = JetBrainsMonoFamily,
      fontSize = 11.sp,
      color = Color(0xFF1A1C1B),
    )
  }
}
