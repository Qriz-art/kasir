package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StoreSettings(
  @DocumentId val id: String = "default",
  val userId: String = "",
  val storeName: String = "Toko Saya",
  val storeAddress: String = "",
  val storePhone: String = "",
  val receiptFooter: String = "Terima kasih telah berbelanja!",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val category: String = "Umum",
  val unit: String = "pcs",
  val costPrice: Long = 0L,
  val sellPrice: Long = 0L,
  val stock: Long = 0L,
  val minStock: Long = 5L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SaleLineItem(
  val productId: String = "",
  val productName: String = "",
  val unit: String = "pcs",
  val quantity: Long = 0L,
  val unitCost: Long = 0L,
  val unitPrice: Long = 0L,
  val subtotal: Long = 0L,
)

enum class PaymentMethod(val label: String) {
  TUNAI("Tunai"),
  QRIS("QRIS"),
  TRANSFER("Transfer");

  companion object {
    fun fromRaw(raw: String?): PaymentMethod {
      return entries.firstOrNull { it.name == raw } ?: TUNAI
    }
  }
}

@Keep
@IgnoreExtraProperties
data class SaleTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val invoiceNumber: String = "",
  val storeNameSnapshot: String = "Toko Saya",
  val items: List<SaleLineItem> = emptyList(),
  val totalAmount: Long = 0L,
  val totalCost: Long = 0L,
  val profit: Long = 0L,
  val paymentMethod: String = PaymentMethod.TUNAI.name,
  val amountPaid: Long = 0L,
  val changeAmount: Long = 0L,
  val customerName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class MovementType(val label: String) {
  IN("Barang Masuk"),
  OUT("Terjual"),
  ADJUST("Penyesuaian");

  companion object {
    fun fromRaw(raw: String?): MovementType {
      return entries.firstOrNull { it.name == raw } ?: IN
    }
  }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
  @DocumentId val id: String = "",
  val userId: String = "",
  val productId: String = "",
  val productName: String = "",
  val movementType: String = MovementType.IN.name,
  val quantityDelta: Long = 0L,
  val stockAfter: Long = 0L,
  val unitCost: Long = 0L,
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CartItem(
  val product: Product,
  val quantity: Int,
) {
  val subtotal: Long get() = product.sellPrice * quantity
  val subtotalCost: Long get() = product.costPrice * quantity
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
