package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentMethod
import com.example.data.model.SaleTransaction
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitGreen
import com.example.ui.viewmodel.DailyChartPoint
import com.example.ui.viewmodel.FinancialSummary
import com.example.ui.viewmodel.ReportPeriod
import com.example.util.formatCompactRupiah
import com.example.util.formatDateTime
import com.example.util.formatRupiah
import java.util.Locale

@Composable
fun LaporanScreen(
  summary: FinancialSummary,
  selectedPeriod: ReportPeriod,
  onSelectPeriod: (ReportPeriod) -> Unit,
  onSelectTransaction: (SaleTransaction) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier.fillMaxSize(),
  ) {
    // Period filter row
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ReportPeriod.entries) { period ->
          FilterChip(
            selected = selectedPeriod == period,
            onClick = { onSelectPeriod(period) },
            label = { Text(period.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            modifier = Modifier.testTag("report_period_${period.name}"),
          )
        }
      }
    }

    // Hero Net Profit & Revenue Card
    item {
      Card(
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      MaterialTheme.colorScheme.primary,
                      MaterialTheme.colorScheme.tertiary,
                    )
                )
              )
              .padding(20.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Laba Bersih (${selectedPeriod.label})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
              )
              Surface(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50),
              ) {
                Text(
                  text =
                    "Margin ${String.format(Locale.forLanguageTag("id-ID"), "%.1f%%", summary.marginPercent)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = formatRupiah(summary.netProfit),
              style = MaterialTheme.typography.displaySmall,
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimary,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text(
                  text = "Omzet Penjualan",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                )
                Text(
                  text = formatRupiah(summary.totalRevenue),
                  style = MaterialTheme.typography.titleMedium,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Total Modal (HPP)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                )
                Text(
                  text = formatRupiah(summary.totalCost),
                  style = MaterialTheme.typography.titleMedium,
                  fontFamily = JetBrainsMonoFamily,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }
      }
    }

    // Key KPIs Grid
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ReportKpiCard(
          icon = Icons.AutoMirrored.Rounded.ReceiptLong,
          label = "Jumlah Transaksi",
          value = "${summary.transactionCount} trx",
          subValue = "Rata-rata ${formatCompactRupiah(summary.averageBasket)}",
          modifier = Modifier.weight(1f),
        )
        ReportKpiCard(
          icon = Icons.Rounded.ShoppingCartCheckout,
          label = "Belanja Barang Masuk",
          value = formatCompactRupiah(summary.restockSpend),
          subValue = "Nilai stok: ${formatCompactRupiah(summary.inventoryAssetValue)}",
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 7-Day Revenue vs Profit Chart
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
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Tren 7 Hari Terakhir",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              LegendDot(color = MaterialTheme.colorScheme.primary, label = "Omzet")
              LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Laba")
            }
          }

          DailyRevenueChart(
            points = summary.dailySeries,
            revenueColor = MaterialTheme.colorScheme.primary,
            profitColor = MaterialTheme.colorScheme.secondary,
            gridColor = MaterialTheme.colorScheme.outlineVariant,
          )
        }
      }
    }

    // Payment Method Breakdown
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Rounded.AccountBalanceWallet,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Rincian Metode Pembayaran",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          for (item in summary.paymentBreakdown) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${item.method.label} (${item.count} trx)",
                style = MaterialTheme.typography.bodyMedium,
              )
              Text(
                text = formatRupiah(item.total),
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }

    // Top Selling Products
    if (summary.topProducts.isNotEmpty()) {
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
              text = "Produk Terlaris",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            summary.topProducts.forEachIndexed { idx, prod ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${idx + 1}. ${prod.name} (${prod.quantitySold} terjual)",
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = formatRupiah(prod.revenue),
                  style = MaterialTheme.typography.titleSmall,
                  fontFamily = JetBrainsMonoFamily,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }
    }

    // Recent Transactions Header
    item {
      Text(
        text = "Riwayat Transaksi (Ketuk untuk Cetak Ulang)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp),
      )
    }

    if (summary.filteredTransactions.isEmpty()) {
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Belum ada transaksi penjualan pada periode ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
          )
        }
      }
    } else {
      items(summary.filteredTransactions, key = { it.id }) { tx ->
        TransactionHistoryCard(tx = tx, onClick = { onSelectTransaction(tx) })
      }
    }
  }
}

@Composable
private fun ReportKpiCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
  subValue: String,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = subValue,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
    Text(text = label, style = MaterialTheme.typography.labelSmall)
  }
}

@Composable
private fun DailyRevenueChart(
  points: List<DailyChartPoint>,
  revenueColor: Color,
  profitColor: Color,
  gridColor: Color,
) {
  val maxValue = (points.maxOfOrNull { maxOf(it.revenue, it.profit) } ?: 1L).coerceAtLeast(1L)

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
      val count = points.size.coerceAtLeast(1)
      val slotWidth = size.width / count
      val barWidth = (slotWidth * 0.28f).coerceAtMost(28f)
      val chartHeight = size.height - 12f

      // Baseline & mid guide line
      drawLine(
        color = gridColor,
        start = Offset(0f, chartHeight),
        end = Offset(size.width, chartHeight),
        strokeWidth = 2f,
      )
      drawLine(
        color = gridColor.copy(alpha = 0.5f),
        start = Offset(0f, chartHeight * 0.5f),
        end = Offset(size.width, chartHeight * 0.5f),
        strokeWidth = 1.5f,
      )

      points.forEachIndexed { idx, pt ->
        val centerX = idx * slotWidth + slotWidth / 2f
        val revHeight = ((pt.revenue.toFloat() / maxValue.toFloat()) * (chartHeight - 8f)).coerceAtLeast(if (pt.revenue > 0) 6f else 0f)
        val profHeight = ((pt.profit.coerceAtLeast(0L).toFloat() / maxValue.toFloat()) * (chartHeight - 8f)).coerceAtLeast(if (pt.profit > 0) 6f else 0f)

        if (revHeight > 0f) {
          drawRoundRect(
            color = revenueColor,
            topLeft = Offset(centerX - barWidth - 2f, chartHeight - revHeight),
            size = Size(barWidth, revHeight),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
        if (profHeight > 0f) {
          drawRoundRect(
            color = profitColor,
            topLeft = Offset(centerX + 2f, chartHeight - profHeight),
            size = Size(barWidth, profHeight),
            cornerRadius = CornerRadius(6f, 6f),
          )
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      for (pt in points) {
        Text(
          text = pt.label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun TransactionHistoryCard(
  tx: SaleTransaction,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = tx.invoiceNumber,
          style = MaterialTheme.typography.titleSmall,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${formatDateTime(tx.createdAt)} • ${PaymentMethod.fromRaw(tx.paymentMethod).label}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val itemCount = tx.items.sumOf { it.quantity }
        Text(
          text = "$itemCount item${if (tx.customerName.isNotBlank()) " • ${tx.customerName}" else ""}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = formatRupiah(tx.totalAmount),
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Laba +${formatRupiah(tx.profit)}",
          style = MaterialTheme.typography.labelSmall,
          color = ProfitGreen,
        )
      }
    }
  }
}
