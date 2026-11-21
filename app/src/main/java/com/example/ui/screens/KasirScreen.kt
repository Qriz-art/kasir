package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirScreen(
  productsState: UiState<List<Product>>,
  cartItems: List<CartItem>,
  isProcessing: Boolean,
  onAddToCart: (Product) -> Unit,
  onDecrementCart: (String) -> Unit,
  onRemoveFromCart: (String) -> Unit,
  onClearCart: () -> Unit,
  onCheckout: (PaymentMethod, Long, String, () -> Unit) -> Unit,
  onNavigateToStok: () -> Unit,
  onSeedStarterCatalog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("Semua") }
  var showCheckoutSheet by remember { mutableStateOf(false) }

  val cartMap = remember(cartItems) { cartItems.associate { it.product.id to it.quantity } }
  val cartCount = remember(cartItems) { cartItems.sumOf { it.quantity } }
  val cartTotal = remember(cartItems) { cartItems.sumOf { it.subtotal } }

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Search Bar
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Cari nama barang...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Cari produk") },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("kasir_search_input"),
      )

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
            Text(
              text = productsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }
        is UiState.Success -> {
          val allProducts = productsState.data
          if (allProducts.isEmpty()) {
            EmptyKasirOnboarding(
              isProcessing = isProcessing,
              onGoToStok = onNavigateToStok,
              onSeedStarterCatalog = onSeedStarterCatalog,
            )
          } else {
            val categories =
              remember(allProducts) {
                listOf("Semua") + allProducts.map { it.category }.distinct().sorted()
              }

            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(categories) { category ->
                FilterChip(
                  selected = selectedCategory == category,
                  onClick = { selectedCategory = category },
                  label = { Text(category) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val filtered =
              remember(allProducts, searchQuery, selectedCategory) {
                allProducts.filter { p ->
                  val matchCat =
                    selectedCategory == "Semua" ||
                      p.category.equals(selectedCategory, ignoreCase = true)
                  val matchQuery =
                    searchQuery.isBlank() ||
                      p.name.contains(searchQuery.trim(), ignoreCase = true) ||
                      p.category.contains(searchQuery.trim(), ignoreCase = true)
                  matchCat && matchQuery
                }
              }

            if (filtered.isEmpty()) {
              Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Tidak ada produk yang cocok dengan \"$searchQuery\".",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            } else {
              LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 162.dp),
                contentPadding =
                  PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = if (cartCount > 0) 96.dp else 16.dp,
                  ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
              ) {
                items(filtered, key = { it.id }) { product ->
                  KasirProductCard(
                    product = product,
                    qtyInCart = cartMap[product.id] ?: 0,
                    onTapAdd = { onAddToCart(product) },
                    onTapDecrement = { onDecrementCart(product.id) },
                  )
                }
              }
            }
          }
        }
      }
    }

    // Floating Cart Summary Bar
    AnimatedVisibility(
      visible = cartCount > 0,
      enter = slideInVertically { it },
      exit = slideOutVertically { it },
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable { showCheckoutSheet = true }
            .testTag("open_checkout_bar"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f),
              shape = RoundedCornerShape(12.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ShoppingBag,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "$cartCount item",
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
            Column {
              Text(
                text = "Total Belanja",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
              )
              Text(
                text = formatRupiah(cartTotal),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Surface(
            color = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            shape = RoundedCornerShape(12.dp),
          ) {
            Text(
              text = "Bayar",
              style = MaterialTheme.typography.labelLarge,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            )
          }
        }
      }
    }
  }

  if (showCheckoutSheet && cartItems.isNotEmpty()) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showCheckoutSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      CheckoutSheetContent(
        cartItems = cartItems,
        totalAmount = cartTotal,
        isProcessing = isProcessing,
        onIncrement = onAddToCart,
        onDecrement = onDecrementCart,
        onRemove = onRemoveFromCart,
        onClearCart = {
          onClearCart()
          showCheckoutSheet = false
        },
        onSubmitCheckout = { method, amountPaid, customer ->
          onCheckout(method, amountPaid, customer) { showCheckoutSheet = false }
        },
      )
    }
  }
}

@Composable
private fun KasirProductCard(
  product: Product,
  qtyInCart: Int,
  onTapAdd: () -> Unit,
  onTapDecrement: () -> Unit,
) {
  val isOutOfStock = product.stock <= 0L
  val isLowStock = product.stock in 1L..product.minStock
  val remainingPreview = (product.stock - qtyInCart).coerceAtLeast(0L)

  Card(
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (qtyInCart > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surface
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (qtyInCart > 0) 3.dp else 1.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(enabled = !isOutOfStock) { onTapAdd() }
        .testTag("kasir_product_card_${product.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = product.category,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }

        // Real-time stock badge
        val badgeBg =
          when {
            isOutOfStock -> AlertRedContainer
            isLowStock -> WarningAmberContainer
            else -> MaterialTheme.colorScheme.primaryContainer
          }
        val badgeFg =
          when {
            isOutOfStock -> AlertRed
            isLowStock -> WarningAmber
            else -> MaterialTheme.colorScheme.primary
          }
        Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = if (isOutOfStock) "Habis" else "Stok: $remainingPreview",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = badgeFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      Text(
        text = product.name,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.height(44.dp),
      )

      Text(
        text = "${formatRupiah(product.sellPrice)} / ${product.unit}",
        style = MaterialTheme.typography.titleSmall,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )

      if (qtyInCart > 0) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CircleShape,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            IconButton(
              onClick = onTapDecrement,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                Icons.Rounded.Remove,
                contentDescription = "Kurangi ${product.name}",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }

          Text(
            text = "$qtyInCart",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )

          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            IconButton(
              onClick = onTapAdd,
              enabled = remainingPreview > 0L,
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                Icons.Rounded.Add,
                contentDescription = "Tambah ${product.name}",
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      } else {
        Surface(
          color =
            if (isOutOfStock) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = if (isOutOfStock) "Stok Habis" else "+ Tambah",
              style = MaterialTheme.typography.labelLarge,
              color =
                if (isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CheckoutSheetContent(
  cartItems: List<CartItem>,
  totalAmount: Long,
  isProcessing: Boolean,
  onIncrement: (Product) -> Unit,
  onDecrement: (String) -> Unit,
  onRemove: (String) -> Unit,
  onClearCart: () -> Unit,
  onSubmitCheckout: (PaymentMethod, Long, String) -> Unit,
) {
  var selectedMethod by remember { mutableStateOf(PaymentMethod.TUNAI) }
  var cashInput by remember(totalAmount) { mutableStateOf(totalAmount.toString()) }
  var customerName by remember { mutableStateOf("") }

  val parsedCash = cashInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
  val effectivePaid = if (selectedMethod == PaymentMethod.TUNAI) parsedCash else totalAmount
  val changeAmount = (effectivePaid - totalAmount).coerceAtLeast(0L)
  val isCashSufficient = selectedMethod != PaymentMethod.TUNAI || parsedCash >= totalAmount

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Rincian Pembayaran",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      TextButton(onClick = onClearCart) {
        Text("Kosongkan", color = AlertRed)
      }
    }

    // Cart items
    Card(
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (item in cartItems) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = item.product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${formatRupiah(item.product.sellPrice)} x ${item.quantity} = ${formatRupiah(item.subtotal)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(onClick = { onDecrement(item.product.id) }) {
                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi")
              }
              Text(
                text = "${item.quantity}",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
              )
              IconButton(onClick = { onIncrement(item.product) }) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah")
              }
              IconButton(onClick = { onRemove(item.product.id) }) {
                Icon(
                  Icons.Rounded.DeleteOutline,
                  contentDescription = "Hapus item",
                  tint = AlertRed,
                )
              }
            }
          }
        }
      }
    }

    // Payment method selector
    Text(
      text = "Metode Pembayaran",
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PaymentMethod.entries.forEach { method ->
        val selected = selectedMethod == method
        val icon =
          when (method) {
            PaymentMethod.TUNAI -> Icons.Rounded.Payments
            PaymentMethod.QRIS -> Icons.Rounded.QrCode2
            PaymentMethod.TRANSFER -> Icons.Rounded.SwapHoriz
          }
        FilterChip(
          selected = selected,
          onClick = { selectedMethod = method },
          leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          label = { Text(method.label) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    if (selectedMethod == PaymentMethod.TUNAI) {
      OutlinedTextField(
        value = cashInput,
        onValueChange = { input -> cashInput = input.filter { it.isDigit() } },
        label = { Text("Uang Diterima (Rp)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("checkout_cash_input"),
      )

      // Quick cash pills for beginners
      val quickAmounts =
        remember(totalAmount) {
          listOf(totalAmount, 20_000L, 50_000L, 100_000L).distinct().sorted()
        }
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(quickAmounts) { amt ->
          OutlinedButton(
            onClick = { cashInput = amt.toString() },
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (amt == totalAmount) "Uang Pas" else formatRupiah(amt),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }
    }

    OutlinedTextField(
      value = customerName,
      onValueChange = { customerName = it },
      label = { Text("Nama Pelanggan (Opsional)") },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth(),
    )

    HorizontalDivider()

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("Total Tagihan", style = MaterialTheme.typography.titleMedium)
      Text(
        text = formatRupiah(totalAmount),
        style = MaterialTheme.typography.titleLarge,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    }

    if (selectedMethod == PaymentMethod.TUNAI) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Kembalian", style = MaterialTheme.typography.titleSmall)
        Text(
          text = if (isCashSufficient) formatRupiah(changeAmount) else "Uang masih kurang",
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold,
          color = if (isCashSufficient) ProfitGreen else AlertRed,
        )
      }
    }

    Button(
      onClick = { onSubmitCheckout(selectedMethod, effectivePaid, customerName) },
      enabled = !isProcessing && isCashSufficient,
      shape = RoundedCornerShape(16.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      modifier = Modifier.fillMaxWidth().height(54.dp).testTag("confirm_checkout_button"),
    ) {
      if (isProcessing) {
        CircularProgressIndicator(
          modifier = Modifier.size(22.dp),
          color = MaterialTheme.colorScheme.onPrimary,
          strokeWidth = 2.dp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text("Memproses Transaksi...")
      } else {
        Text("Proses & Bayar", style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}

@Composable
private fun EmptyKasirOnboarding(
  isProcessing: Boolean,
  onGoToStok: () -> Unit,
  onSeedStarterCatalog: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_cart_1795277032552),
      contentDescription = "Belum ada barang di katalog kasir",
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(160.dp).clip(RoundedCornerShape(24.dp)),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = "Belum Ada Barang Dijual",
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = "Tambahkan produk pertama Anda di menu Stok, atau muat contoh produk agar bisa langsung mencoba transaksi kasir.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
      onClick = onGoToStok,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("empty_go_to_stok_button"),
    ) {
      Icon(Icons.Rounded.Inventory2, contentDescription = null)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Tambah Produk Sendiri")
    }
    Spacer(modifier = Modifier.height(10.dp))
    OutlinedButton(
      onClick = onSeedStarterCatalog,
      enabled = !isProcessing,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("seed_starter_catalog_button"),
    ) {
      Text(if (isProcessing) "Memuat..." else "Isi 6 Contoh Produk Warung/Kafe")
    }
  }
}
