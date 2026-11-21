package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MovementType
import com.example.data.model.Product
import com.example.data.model.StockMovement
import com.example.data.model.UiState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.formatDateTime
import com.example.util.formatRupiah

private enum class StokTab(val label: String) {
  PRODUCTS("Daftar Stok"),
  MOVEMENTS("Barang Masuk/Keluar"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StokScreen(
  productsState: UiState<List<Product>>,
  movementsState: UiState<List<StockMovement>>,
  isProcessing: Boolean,
  onAddProduct: (String, String, String, Long, Long, Long, Long, () -> Unit) -> Unit,
  onUpdateProduct: (String, String, String, String, Long, Long, Long, () -> Unit) -> Unit,
  onDeleteProduct: (Product) -> Unit,
  onRecordStockIn: (String, Long, Long?, String, () -> Unit) -> Unit,
  onAdjustStock: (String, Long, String, () -> Unit) -> Unit,
  onSeedStarterCatalog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableStateOf(StokTab.PRODUCTS) }
  var searchQuery by remember { mutableStateOf("") }
  var onlyLowStock by remember { mutableStateOf(false) }

  var showProductSheet by remember { mutableStateOf(false) }
  var editingProduct by remember { mutableStateOf<Product?>(null) }
  var restockTarget by remember { mutableStateOf<Product?>(null) }
  var adjustTarget by remember { mutableStateOf<Product?>(null) }
  var deleteTarget by remember { mutableStateOf<Product?>(null) }

  val products = (productsState as? UiState.Success)?.data ?: emptyList()
  val totalStockUnits = remember(products) { products.sumOf { it.stock } }
  val lowStockCount = remember(products) { products.count { it.stock <= it.minStock } }

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Real-time Summary Strip
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StockStatCard(
          label = "Total Produk",
          value = "${products.size}",
          modifier = Modifier.weight(1f),
        )
        StockStatCard(
          label = "Sisa Unit",
          value = "$totalStockUnits",
          modifier = Modifier.weight(1f),
        )
        StockStatCard(
          label = "Stok Menipis",
          value = "$lowStockCount",
          highlightWarning = lowStockCount > 0,
          modifier = Modifier.weight(1f),
        )
      }

      // Segmented switch: Daftar Stok vs Riwayat Barang Masuk/Keluar
      SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
      ) {
        StokTab.entries.forEachIndexed { index, tab ->
          SegmentedButton(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = StokTab.entries.size),
            icon = {
              Icon(
                imageVector =
                  if (tab == StokTab.PRODUCTS) Icons.Rounded.Inventory2 else Icons.Rounded.History,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
          ) {
            Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }

      when (selectedTab) {
        StokTab.PRODUCTS -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Cari stok barang...") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              singleLine = true,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            FilterChip(
              selected = onlyLowStock,
              onClick = { onlyLowStock = !onlyLowStock },
              leadingIcon = {
                Icon(
                  Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text("Menipis") },
            )
          }

          when (productsState) {
            is UiState.Loading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
              }
            }
            is UiState.Error -> {
              Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(productsState.message, color = MaterialTheme.colorScheme.error)
              }
            }
            is UiState.Success -> {
              val filtered =
                remember(products, searchQuery, onlyLowStock) {
                  products.filter { p ->
                    val matchSearch =
                      searchQuery.isBlank() ||
                        p.name.contains(searchQuery.trim(), ignoreCase = true) ||
                        p.category.contains(searchQuery.trim(), ignoreCase = true)
                    val matchLow = !onlyLowStock || p.stock <= p.minStock
                    matchSearch && matchLow
                  }
                }

              if (products.isEmpty()) {
                Column(
                  modifier = Modifier.fillMaxSize().padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Text(
                    text = "Belum ada produk tersimpan.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Text(
                    text = "Tekan + Produk Baru untuk mulai mencatat barang masuk dan stok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(16.dp))
                  OutlinedButton(
                    onClick = onSeedStarterCatalog,
                    enabled = !isProcessing,
                  ) {
                    Text("Isi 6 Contoh Produk Warung/Kafe")
                  }
                }
              } else {
                LazyColumn(
                  contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.fillMaxSize(),
                ) {
                  items(filtered, key = { it.id }) { product ->
                    StokProductCard(
                      product = product,
                      onStockIn = { restockTarget = product },
                      onAdjustStock = { adjustTarget = product },
                      onEdit = {
                        editingProduct = product
                        showProductSheet = true
                      },
                      onDelete = { deleteTarget = product },
                    )
                  }
                }
              }
            }
          }
        }
        StokTab.MOVEMENTS -> {
          when (movementsState) {
            is UiState.Loading -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
              }
            }
            is UiState.Error -> {
              Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(movementsState.message, color = MaterialTheme.colorScheme.error)
              }
            }
            is UiState.Success -> {
              val movements = movementsState.data
              if (movements.isEmpty()) {
                Box(
                  modifier = Modifier.fillMaxSize().padding(24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Belum ada pergerakan barang masuk atau keluar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              } else {
                LazyColumn(
                  contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxSize(),
                ) {
                  items(movements, key = { it.id }) { move ->
                    StockMovementRow(move)
                  }
                }
              }
            }
          }
        }
      }
    }

    FloatingActionButton(
      onClick = {
        editingProduct = null
        showProductSheet = true
      },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag("add_product_fab"),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Produk Baru", style = MaterialTheme.typography.labelLarge)
      }
    }
  }

  // Add/Edit Product Modal Sheet
  if (showProductSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showProductSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      ProductFormSheet(
        existing = editingProduct,
        isProcessing = isProcessing,
        onSave = { name, category, unit, cost, sell, initialStock, minStock ->
          val existing = editingProduct
          if (existing == null) {
            onAddProduct(name, category, unit, cost, sell, initialStock, minStock) {
              showProductSheet = false
            }
          } else {
            onUpdateProduct(existing.id, name, category, unit, cost, sell, minStock) {
              showProductSheet = false
            }
          }
        },
      )
    }
  }

  // Record Incoming Goods (Barang Masuk) Dialog
  restockTarget?.let { target ->
    StockInDialog(
      product = target,
      isProcessing = isProcessing,
      onDismiss = { restockTarget = null },
      onConfirm = { qtyAdded, newUnitCost, note ->
        onRecordStockIn(target.id, qtyAdded, newUnitCost, note) { restockTarget = null }
      },
    )
  }

  // Adjust Stock Dialog
  adjustTarget?.let { target ->
    AdjustStockDialog(
      product = target,
      isProcessing = isProcessing,
      onDismiss = { adjustTarget = null },
      onConfirm = { newStock, note ->
        onAdjustStock(target.id, newStock, note) { adjustTarget = null }
      },
    )
  }

  // Delete Confirmation Dialog
  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Hapus Produk?") },
      text = {
        Text("Produk '${target.name}' akan dihapus dari katalog kasir. Riwayat penjualan lama tetap aman.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteProduct(target)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
        ) {
          Text("Hapus")
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) {
          Text("Batal")
        }
      },
    )
  }
}

@Composable
private fun StockStatCard(
  label: String,
  value: String,
  highlightWarning: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (highlightWarning) WarningAmberContainer else MaterialTheme.colorScheme.surface
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color =
          if (highlightWarning) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color =
          if (highlightWarning) WarningAmber else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun StokProductCard(
  product: Product,
  onStockIn: () -> Unit,
  onAdjustStock: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val isOut = product.stock <= 0L
  val isLow = product.stock in 1L..product.minStock
  val marginPerUnit = product.sellPrice - product.costPrice

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth().testTag("stok_product_card_${product.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = product.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${product.category} • Satuan ${product.unit}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        val stockBg =
          when {
            isOut -> AlertRedContainer
            isLow -> WarningAmberContainer
            else -> MaterialTheme.colorScheme.primaryContainer
          }
        val stockFg =
          when {
            isOut -> AlertRed
            isLow -> WarningAmber
            else -> MaterialTheme.colorScheme.primary
          }
        Surface(color = stockBg, shape = RoundedCornerShape(10.dp)) {
          Text(
            text = "Sisa: ${product.stock} ${product.unit}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = stockFg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Modal: ${formatRupiah(product.costPrice)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Jual: ${formatRupiah(product.sellPrice)}",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Laba: ${formatRupiah(marginPerUnit)}",
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = if (marginPerUnit >= 0) ProfitGreen else AlertRed,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onStockIn,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier.weight(1f).testTag("stock_in_button_${product.id}"),
        ) {
          Icon(Icons.Rounded.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Barang Masuk", style = MaterialTheme.typography.labelLarge)
        }

        OutlinedButton(
          onClick = onAdjustStock,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.Tune, contentDescription = "Sesuaikan stok", modifier = Modifier.size(18.dp))
        }

        IconButton(onClick = onEdit) {
          Icon(Icons.Rounded.Edit, contentDescription = "Edit ${product.name}")
        }

        IconButton(onClick = onDelete) {
          Icon(
            Icons.Rounded.DeleteOutline,
            contentDescription = "Hapus ${product.name}",
            tint = AlertRed,
          )
        }
      }
    }
  }
}

@Composable
private fun StockMovementRow(move: StockMovement) {
  val type = MovementType.fromRaw(move.movementType)
  val isIncoming = move.quantityDelta > 0L
  val badgeColor =
    when (type) {
      MovementType.IN -> MaterialTheme.colorScheme.primaryContainer
      MovementType.OUT -> AlertRedContainer
      MovementType.ADJUST -> WarningAmberContainer
    }
  val badgeText =
    when (type) {
      MovementType.IN -> MaterialTheme.colorScheme.primary
      MovementType.OUT -> AlertRed
      MovementType.ADJUST -> WarningAmber
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(color = badgeColor, shape = RoundedCornerShape(6.dp)) {
            Text(
              text = type.label,
              style = MaterialTheme.typography.labelSmall,
              color = badgeText,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          Text(
            text = formatDateTime(move.createdAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = move.productName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        if (move.note.isNotBlank()) {
          Text(
            text = move.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = if (isIncoming) "+${move.quantityDelta}" else "${move.quantityDelta}",
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = if (isIncoming) ProfitGreen else AlertRed,
        )
        Text(
          text = "Sisa: ${move.stockAfter}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun ProductFormSheet(
  existing: Product?,
  isProcessing: Boolean,
  onSave: (String, String, String, Long, Long, Long, Long) -> Unit,
) {
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var category by remember(existing) { mutableStateOf(existing?.category ?: "Umum") }
  var unit by remember(existing) { mutableStateOf(existing?.unit ?: "pcs") }
  var costInput by remember(existing) { mutableStateOf(existing?.costPrice?.toString() ?: "") }
  var sellInput by remember(existing) { mutableStateOf(existing?.sellPrice?.toString() ?: "") }
  var stockInput by remember(existing) { mutableStateOf(existing?.stock?.toString() ?: "0") }
  var minStockInput by remember(existing) { mutableStateOf(existing?.minStock?.toString() ?: "5") }

  val cost = costInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val sell = sellInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val stock = stockInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val minStock = minStockInput.filter { it.isDigit() }.toLongOrNull() ?: 5L
  val isValid = name.trim().isNotEmpty() && sellInput.isNotEmpty()

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (existing == null) "Tambah Produk Baru" else "Edit Produk",
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
    )

    OutlinedTextField(
      value = name,
      onValueChange = { name = it },
      label = { Text("Nama Barang *") },
      placeholder = { Text("Contoh: Kopi Susu Gula Aren") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = category,
        onValueChange = { category = it },
        label = { Text("Kategori") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = unit,
        onValueChange = { unit = it },
        label = { Text("Satuan") },
        placeholder = { Text("pcs / cup / kg") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = costInput,
        onValueChange = { costInput = it.filter { ch -> ch.isDigit() } },
        label = { Text("Harga Modal (Rp)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).testTag("product_cost_input"),
      )
      OutlinedTextField(
        value = sellInput,
        onValueChange = { sellInput = it.filter { ch -> ch.isDigit() } },
        label = { Text("Harga Jual (Rp) *") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).testTag("product_sell_input"),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      if (existing == null) {
        OutlinedTextField(
          value = stockInput,
          onValueChange = { stockInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Stok Awal Masuk") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("product_stock_input"),
        )
      }
      OutlinedTextField(
        value = minStockInput,
        onValueChange = { minStockInput = it.filter { ch -> ch.isDigit() } },
        label = { Text("Peringatan Stok Minimum") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f),
      )
    }

    Spacer(modifier = Modifier.height(4.dp))

    Button(
      onClick = { onSave(name, category, unit, cost, sell, stock, minStock) },
      enabled = isValid && !isProcessing,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_product_button"),
    ) {
      Text(if (isProcessing) "Menyimpan..." else "Simpan Produk")
    }
  }
}

@Composable
private fun StockInDialog(
  product: Product,
  isProcessing: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (Long, Long?, String) -> Unit,
) {
  var qtyInput by remember { mutableStateOf("10") }
  var unitCostInput by remember { mutableStateOf(product.costPrice.toString()) }
  var note by remember { mutableStateOf("") }

  val qty = qtyInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val unitCost = unitCostInput.filter { it.isDigit() }.toLongOrNull()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Catat Barang Masuk") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${product.name} (Stok saat ini: ${product.stock} ${product.unit})",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
        )
        OutlinedTextField(
          value = qtyInput,
          onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Jumlah Masuk (${product.unit})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("stock_in_qty_input"),
        )
        OutlinedTextField(
          value = unitCostInput,
          onValueChange = { unitCostInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Harga Beli/Modal per ${product.unit} (Rp)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Keterangan / Supplier (Opsional)") },
          placeholder = { Text("Contoh: Belanja pagi pasar") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(qty, unitCost, note) },
        enabled = qty > 0L && !isProcessing,
        modifier = Modifier.testTag("confirm_stock_in_button"),
      ) {
        Text(if (isProcessing) "Menyimpan..." else "Tambah Stok")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}

@Composable
private fun AdjustStockDialog(
  product: Product,
  isProcessing: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (Long, String) -> Unit,
) {
  var newStockInput by remember { mutableStateOf(product.stock.toString()) }
  var note by remember { mutableStateOf("") }
  val parsed = newStockInput.filter { it.isDigit() }.toLongOrNull()

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Sesuaikan Stok Fisik") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${product.name} (Sistem: ${product.stock} ${product.unit})",
          style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
          value = newStockInput,
          onValueChange = { newStockInput = it.filter { ch -> ch.isDigit() } },
          label = { Text("Jumlah Stok Nyata (${product.unit})") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Alasan Penyesuaian") },
          placeholder = { Text("Contoh: Stok opname harian") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { if (parsed != null) onConfirm(parsed, note) },
        enabled = parsed != null && !isProcessing,
      ) {
        Text("Simpan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Batal") }
    },
  )
}
