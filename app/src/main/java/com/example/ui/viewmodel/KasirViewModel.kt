package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetooth.BluetoothPrinterManager
import com.example.bluetooth.PrinterPreferences
import com.example.bluetooth.SavedPrinter
import com.example.data.firebase.KasirRepository
import com.example.data.model.CartItem
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.SaleTransaction
import com.example.data.model.StockMovement
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ReportPeriod(val label: String) {
  TODAY("Hari Ini"),
  WEEK("7 Hari"),
  MONTH("Bulan Ini"),
  ALL("Semua"),
}

data class DailyChartPoint(
  val label: String,
  val revenue: Long,
  val profit: Long,
)

data class TopProductStat(
  val name: String,
  val quantitySold: Long,
  val revenue: Long,
)

data class PaymentBreakdownItem(
  val method: PaymentMethod,
  val count: Int,
  val total: Long,
)

data class FinancialSummary(
  val totalRevenue: Long = 0L,
  val totalCost: Long = 0L,
  val netProfit: Long = 0L,
  val marginPercent: Double = 0.0,
  val transactionCount: Int = 0,
  val averageBasket: Long = 0L,
  val inventoryAssetValue: Long = 0L,
  val restockSpend: Long = 0L,
  val filteredTransactions: List<SaleTransaction> = emptyList(),
  val paymentBreakdown: List<PaymentBreakdownItem> = emptyList(),
  val dailySeries: List<DailyChartPoint> = emptyList(),
  val topProducts: List<TopProductStat> = emptyList(),
)

class KasirViewModel(
  private val repository: KasirRepository,
  private val printerPreferences: PrinterPreferences,
  private val printerManager: BluetoothPrinterManager,
  private val currentUserId: String,
) : ViewModel() {

  private fun <T> Flow<T>.asUiState(tag: String, errorFallback: String): StateFlow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(tag, errorFallback, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: errorFallback))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val storeSettingsState: StateFlow<UiState<StoreSettings>> =
    repository
      .observeStoreSettings(currentUserId)
      .map { it ?: StoreSettings(userId = currentUserId, storeName = "Toko Saya") }
      .asUiState("KasirVM", "Gagal memuat profil toko")

  val productsState: StateFlow<UiState<List<Product>>> =
    repository
      .observeProducts(currentUserId)
      .asUiState("KasirVM", "Gagal memuat daftar produk")

  val transactionsState: StateFlow<UiState<List<SaleTransaction>>> =
    repository
      .observeTransactions(currentUserId)
      .asUiState("KasirVM", "Gagal memuat riwayat transaksi")

  val stockMovementsState: StateFlow<UiState<List<StockMovement>>> =
    repository
      .observeStockMovements(currentUserId)
      .asUiState("KasirVM", "Gagal memuat riwayat stok")

  val savedPrinter: StateFlow<SavedPrinter> =
    printerPreferences.savedPrinter.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = SavedPrinter(),
    )

  private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())

  val cartItems: StateFlow<List<CartItem>> =
    combine(productsState, _cartQuantities) { prodState, qtyMap ->
        val products = (prodState as? UiState.Success)?.data ?: emptyList()
        val productMap = products.associateBy { it.id }
        qtyMap.entries.mapNotNull { (productId, qty) ->
          val product = productMap[productId]
          if (product != null && qty > 0 && product.stock > 0L) {
            CartItem(product = product, quantity = qty.coerceAtMost(product.stock.toInt()))
          } else {
            null
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
      )

  private val _selectedPeriod = MutableStateFlow(ReportPeriod.TODAY)
  val selectedPeriod: StateFlow<ReportPeriod> = _selectedPeriod.asStateFlow()

  val financialSummary: StateFlow<FinancialSummary> =
    combine(transactionsState, productsState, stockMovementsState, _selectedPeriod) {
        txState,
        prodState,
        moveState,
        period ->
        val transactions = (txState as? UiState.Success)?.data ?: emptyList()
        val products = (prodState as? UiState.Success)?.data ?: emptyList()
        val movements = (moveState as? UiState.Success)?.data ?: emptyList()
        computeFinancialSummary(transactions, products, movements, period)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FinancialSummary(),
      )

  private val _isProcessing = MutableStateFlow(false)
  val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  private val _receiptToShow = MutableStateFlow<SaleTransaction?>(null)
  val receiptToShow: StateFlow<SaleTransaction?> = _receiptToShow.asStateFlow()

  fun consumeSnackbar() {
    _snackbarMessage.value = null
  }

  fun showMessage(message: String) {
    _snackbarMessage.value = message
  }

  fun setReportPeriod(period: ReportPeriod) {
    _selectedPeriod.value = period
  }

  fun showReceipt(transaction: SaleTransaction) {
    _receiptToShow.value = transaction
  }

  fun dismissReceipt() {
    _receiptToShow.value = null
  }

  fun addToCart(product: Product) {
    if (product.stock <= 0L) {
      _snackbarMessage.value = "Stok ${product.name} sedang habis."
      return
    }
    val current = _cartQuantities.value.toMutableMap()
    val existingQty = current[product.id] ?: 0
    if (existingQty >= product.stock) {
      _snackbarMessage.value = "Maksimal sesuai sisa stok (${product.stock} ${product.unit})."
      return
    }
    current[product.id] = existingQty + 1
    _cartQuantities.value = current
  }

  fun decrementFromCart(productId: String) {
    val current = _cartQuantities.value.toMutableMap()
    val existingQty = current[productId] ?: 0
    if (existingQty <= 1) {
      current.remove(productId)
    } else {
      current[productId] = existingQty - 1
    }
    _cartQuantities.value = current
  }

  fun removeFromCart(productId: String) {
    val current = _cartQuantities.value.toMutableMap()
    current.remove(productId)
    _cartQuantities.value = current
  }

  fun clearCart() {
    _cartQuantities.value = emptyMap()
  }

  fun checkoutSale(
    paymentMethod: PaymentMethod,
    amountPaid: Long,
    customerName: String,
    onSuccess: () -> Unit,
  ) {
    val items = cartItems.value
    if (items.isEmpty()) {
      _snackbarMessage.value = "Keranjang masih kosong."
      return
    }
    val storeName =
      (storeSettingsState.value as? UiState.Success)?.data?.storeName ?: "Toko Saya"

    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.checkoutSale(
          userId = currentUserId,
          storeName = storeName,
          cartItems = items,
          paymentMethod = paymentMethod,
          amountPaid = amountPaid,
          customerName = customerName,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = { tx ->
          _cartQuantities.value = emptyMap()
          _receiptToShow.value = tx
          onSuccess()
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Transaksi gagal diproses."
        },
      )
    }
  }

  fun saveStoreSettings(
    storeName: String,
    storeAddress: String,
    storePhone: String,
    receiptFooter: String,
  ) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.saveStoreSettings(
          userId = currentUserId,
          storeName = storeName,
          storeAddress = storeAddress,
          storePhone = storePhone,
          receiptFooter = receiptFooter,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = { _snackbarMessage.value = "Profil toko berhasil diperbarui." },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan profil toko."
        },
      )
    }
  }

  fun addProduct(
    name: String,
    category: String,
    unit: String,
    costPrice: Long,
    sellPrice: Long,
    initialStock: Long,
    minStock: Long,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.addProduct(
          userId = currentUserId,
          name = name,
          category = category,
          unit = unit,
          costPrice = costPrice,
          sellPrice = sellPrice,
          initialStock = initialStock,
          minStock = minStock,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = {
          _snackbarMessage.value = "Produk '$name' berhasil ditambahkan."
          onDone()
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal menambah produk."
        },
      )
    }
  }

  fun updateProduct(
    productId: String,
    name: String,
    category: String,
    unit: String,
    costPrice: Long,
    sellPrice: Long,
    minStock: Long,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.updateProduct(
          userId = currentUserId,
          productId = productId,
          name = name,
          category = category,
          unit = unit,
          costPrice = costPrice,
          sellPrice = sellPrice,
          minStock = minStock,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = {
          _snackbarMessage.value = "Produk '$name' diperbarui."
          onDone()
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal memperbarui produk."
        },
      )
    }
  }

  fun deleteProduct(product: Product) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result = repository.deleteProduct(currentUserId, product.id)
      _isProcessing.value = false
      result.fold(
        onSuccess = {
          removeFromCart(product.id)
          _snackbarMessage.value = "Produk '${product.name}' dihapus."
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus produk."
        },
      )
    }
  }

  fun recordStockIn(
    productId: String,
    quantityAdded: Long,
    newUnitCost: Long?,
    note: String,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.recordStockIn(
          userId = currentUserId,
          productId = productId,
          quantityAdded = quantityAdded,
          newUnitCost = newUnitCost,
          note = note,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = {
          _snackbarMessage.value = "Barang masuk (+$quantityAdded) berhasil dicatat."
          onDone()
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal mencatat barang masuk."
        },
      )
    }
  }

  fun adjustStock(
    productId: String,
    newStock: Long,
    note: String,
    onDone: () -> Unit,
  ) {
    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        repository.adjustStock(
          userId = currentUserId,
          productId = productId,
          newStock = newStock,
          note = note,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = {
          _snackbarMessage.value = "Stok berhasil disesuaikan menjadi $newStock."
          onDone()
        },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal menyesuaikan stok."
        },
      )
    }
  }

  fun seedStarterCatalog() {
    viewModelScope.launch {
      _isProcessing.value = true
      val result = repository.seedStarterCatalog(currentUserId)
      _isProcessing.value = false
      result.fold(
        onSuccess = { _snackbarMessage.value = "6 contoh produk siap dipakai!" },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal mengisi contoh produk."
        },
      )
    }
  }

  fun selectPrinter(name: String, address: String) {
    viewModelScope.launch {
      printerPreferences.savePrinter(name, address)
      _snackbarMessage.value = "Printer '$name' disimpan sebagai printer utama."
    }
  }

  fun clearPrinter() {
    viewModelScope.launch {
      printerPreferences.clearPrinter()
      _snackbarMessage.value = "Printer Bluetooth dihapus."
    }
  }

  fun printTransactionReceipt(transaction: SaleTransaction) {
    val printer = savedPrinter.value
    if (!printer.isConfigured) {
      _snackbarMessage.value = "Belum ada printer dipilih. Atur printer di tab Toko."
      return
    }
    val settings =
      (storeSettingsState.value as? UiState.Success)?.data
        ?: StoreSettings(userId = currentUserId, storeName = "Toko Saya")

    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        printerManager.printTransactionReceipt(
          printerAddress = printer.address,
          transaction = transaction,
          storeSettings = settings,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = { _snackbarMessage.value = "Struk sedang dicetak ke ${printer.name}!" },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal mencetak struk."
        },
      )
    }
  }

  fun printTestReceipt() {
    val printer = savedPrinter.value
    if (!printer.isConfigured) {
      _snackbarMessage.value = "Pilih printer Bluetooth terlebih dahulu."
      return
    }
    val settings =
      (storeSettingsState.value as? UiState.Success)?.data
        ?: StoreSettings(userId = currentUserId, storeName = "Toko Saya")

    viewModelScope.launch {
      _isProcessing.value = true
      val result =
        printerManager.printTestReceipt(
          printerAddress = printer.address,
          storeSettings = settings,
        )
      _isProcessing.value = false
      result.fold(
        onSuccess = { _snackbarMessage.value = "Tes cetak berhasil dikirim ke ${printer.name}!" },
        onFailure = { err ->
          _snackbarMessage.value = err.localizedMessage ?: "Gagal melakukan tes cetak."
        },
      )
    }
  }

  fun buildReceiptText(transaction: SaleTransaction): String {
    val settings =
      (storeSettingsState.value as? UiState.Success)?.data
        ?: StoreSettings(userId = currentUserId, storeName = "Toko Saya")
    return printerManager.buildPlainTextReceipt(transaction, settings)
  }

  private fun computeFinancialSummary(
    transactions: List<SaleTransaction>,
    products: List<Product>,
    movements: List<StockMovement>,
    period: ReportPeriod,
  ): FinancialSummary {
    val cutoffMillis = periodStartMillis(period)

    val filteredTx =
      transactions.filter { tx ->
        val ms = (tx.createdAt ?: Timestamp.now()).toDate().time
        ms >= cutoffMillis
      }

    val totalRevenue = filteredTx.sumOf { it.totalAmount }
    val totalCost = filteredTx.sumOf { it.totalCost }
    val netProfit = filteredTx.sumOf { it.profit }
    val marginPercent = if (totalRevenue > 0L) (netProfit.toDouble() / totalRevenue) * 100.0 else 0.0
    val txCount = filteredTx.size
    val avgBasket = if (txCount > 0) totalRevenue / txCount else 0L

    val inventoryAssetValue = products.sumOf { it.stock * it.costPrice }

    val restockSpend =
      movements
        .filter { move ->
          val ms = (move.createdAt ?: Timestamp.now()).toDate().time
          move.movementType == MovementType.IN.name && move.quantityDelta > 0L && ms >= cutoffMillis
        }
        .sumOf { it.quantityDelta * it.unitCost }

    val paymentBreakdown =
      PaymentMethod.entries.map { method ->
        val matching = filteredTx.filter { PaymentMethod.fromRaw(it.paymentMethod) == method }
        PaymentBreakdownItem(
          method = method,
          count = matching.size,
          total = matching.sumOf { it.totalAmount },
        )
      }

    // 7-day rolling chart series for visual clarity
    val idLocale = Locale.forLanguageTag("id-ID")
    val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabelFmt = SimpleDateFormat("dd/MM", idLocale)
    val cal = Calendar.getInstance()
    val daySlots =
      (6 downTo 0).map { daysAgo ->
        val c = cal.clone() as Calendar
        c.add(Calendar.DAY_OF_YEAR, -daysAgo)
        dayKeyFmt.format(c.time) to dayLabelFmt.format(c.time)
      }
    val txByDay =
      transactions.groupBy { tx ->
        dayKeyFmt.format((tx.createdAt ?: Timestamp.now()).toDate())
      }
    val dailySeries =
      daySlots.map { (key, label) ->
        val dayTx = txByDay[key] ?: emptyList()
        DailyChartPoint(
          label = label,
          revenue = dayTx.sumOf { it.totalAmount },
          profit = dayTx.sumOf { it.profit },
        )
      }

    val productStatsMap = mutableMapOf<String, Pair<Long, Long>>()
    for (tx in filteredTx) {
      for (item in tx.items) {
        val prev = productStatsMap[item.productName] ?: (0L to 0L)
        productStatsMap[item.productName] =
          (prev.first + item.quantity) to (prev.second + item.subtotal)
      }
    }
    val topProducts =
      productStatsMap.entries
        .map { (name, pair) -> TopProductStat(name, pair.first, pair.second) }
        .sortedByDescending { it.revenue }
        .take(5)

    return FinancialSummary(
      totalRevenue = totalRevenue,
      totalCost = totalCost,
      netProfit = netProfit,
      marginPercent = marginPercent,
      transactionCount = txCount,
      averageBasket = avgBasket,
      inventoryAssetValue = inventoryAssetValue,
      restockSpend = restockSpend,
      filteredTransactions = filteredTx,
      paymentBreakdown = paymentBreakdown,
      dailySeries = dailySeries,
      topProducts = topProducts,
    )
  }

  private fun periodStartMillis(period: ReportPeriod): Long {
    val cal = Calendar.getInstance()
    return when (period) {
      ReportPeriod.TODAY -> {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      ReportPeriod.WEEK -> {
        cal.add(Calendar.DAY_OF_YEAR, -6)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      ReportPeriod.MONTH -> {
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
      }
      ReportPeriod.ALL -> 0L
    }
  }
}
