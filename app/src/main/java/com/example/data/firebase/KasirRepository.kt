package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.example.data.model.SaleLineItem
import com.example.data.model.SaleTransaction
import com.example.data.model.StockMovement
import com.example.data.model.StoreSettings
import com.example.util.generateInvoiceNumber
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KasirRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(expectedUserId: String? = null): String {
    val uid =
      auth.currentUser?.uid
        ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
    if (expectedUserId != null && uid != expectedUserId) {
      throw IllegalStateException("Sesi pengguna berubah. Operasi dibatalkan.")
    }
    return uid
  }

  private fun userDoc(uid: String) = db.collection("users").document(uid)

  fun observeStoreSettings(userId: String): Flow<StoreSettings?> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/store_settings/default"
    emitAll(
      userDoc(uid)
        .collection("store_settings")
        .document("default")
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) null
          else
            snapshot.toObject(
              StoreSettings::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
        }
        .catch { error ->
          logStreamErrorIfSignedIn(error, uid, OperationType.GET, path)
          throw error
        }
    )
  }

  fun observeProducts(userId: String): Flow<List<Product>> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/products"
    emitAll(
      userDoc(uid)
        .collection("products")
        .orderBy("name", Query.Direction.ASCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            Product::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeTransactions(userId: String): Flow<List<SaleTransaction>> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/transactions"
    emitAll(
      userDoc(uid)
        .collection("transactions")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SaleTransaction::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  fun observeStockMovements(userId: String): Flow<List<StockMovement>> = flow {
    val uid = requireUserId(userId)
    val path = "users/$uid/stock_movements"
    emitAll(
      userDoc(uid)
        .collection("stock_movements")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(150)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            StockMovement::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
          throw error
        }
    )
  }

  private fun logStreamErrorIfSignedIn(
    error: Throwable,
    uid: String,
    operationType: OperationType,
    path: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
  }

  suspend fun saveStoreSettings(
    userId: String,
    storeName: String,
    storeAddress: String,
    storePhone: String,
    receiptFooter: String,
  ): Result<Unit> {
    var docPath = "users/$userId/store_settings/default"
    return try {
      val uid = requireUserId(userId)
      val cleanName = storeName.trim().take(60)
      require(cleanName.isNotBlank()) { "Nama toko wajib diisi" }
      val cleanAddress = storeAddress.trim().take(160)
      val cleanPhone = storePhone.trim().take(30)
      val cleanFooter = receiptFooter.trim().take(120)

      val docRef = userDoc(uid).collection("store_settings").document("default")
      docPath = docRef.path
      val snapshot = docRef.get().await()
      if (snapshot.exists()) {
        docRef
          .update(
            mapOf(
              "storeName" to cleanName,
              "storeAddress" to cleanAddress,
              "storePhone" to cleanPhone,
              "receiptFooter" to cleanFooter,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "storeName" to cleanName,
              "storeAddress" to cleanAddress,
              "storePhone" to cleanPhone,
              "receiptFooter" to cleanFooter,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun addProduct(
    userId: String,
    name: String,
    category: String,
    unit: String,
    costPrice: Long,
    sellPrice: Long,
    initialStock: Long,
    minStock: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/products"
    return try {
      val uid = requireUserId(userId)
      val cleanName = name.trim().take(80)
      val cleanCategory = category.trim().ifBlank { "Umum" }.take(40)
      val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
      require(cleanName.isNotBlank()) { "Nama produk wajib diisi" }
      require(costPrice in 0L..1_000_000_000L) { "Harga modal tidak valid" }
      require(sellPrice in 0L..1_000_000_000L) { "Harga jual tidak valid" }
      require(initialStock in 0L..10_000_000L) { "Stok awal tidak valid" }
      require(minStock in 0L..1_000_000L) { "Batas stok minimum tidak valid" }

      val productRef = userDoc(uid).collection("products").document()
      docPath = productRef.path
      val batch = db.batch()
      batch.set(
        productRef,
        mapOf(
          "userId" to uid,
          "name" to cleanName,
          "category" to cleanCategory,
          "unit" to cleanUnit,
          "costPrice" to costPrice,
          "sellPrice" to sellPrice,
          "stock" to initialStock,
          "minStock" to minStock,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      if (initialStock > 0L) {
        val moveRef = userDoc(uid).collection("stock_movements").document()
        batch.set(
          moveRef,
          mapOf(
            "userId" to uid,
            "productId" to productRef.id,
            "productName" to cleanName,
            "movementType" to MovementType.IN.name,
            "quantityDelta" to initialStock,
            "stockAfter" to initialStock,
            "unitCost" to costPrice,
            "note" to "Stok awal produk",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateProduct(
    userId: String,
    productId: String,
    name: String,
    category: String,
    unit: String,
    costPrice: Long,
    sellPrice: Long,
    minStock: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/products/$productId"
    return try {
      val uid = requireUserId(userId)
      require(productId.isNotBlank()) { "ID produk tidak valid" }
      val cleanName = name.trim().take(80)
      val cleanCategory = category.trim().ifBlank { "Umum" }.take(40)
      val cleanUnit = unit.trim().ifBlank { "pcs" }.take(20)
      require(cleanName.isNotBlank()) { "Nama produk wajib diisi" }
      require(costPrice in 0L..1_000_000_000L) { "Harga modal tidak valid" }
      require(sellPrice in 0L..1_000_000_000L) { "Harga jual tidak valid" }
      require(minStock in 0L..1_000_000L) { "Batas stok minimum tidak valid" }

      val docRef = userDoc(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef
        .update(
          mapOf(
            "name" to cleanName,
            "category" to cleanCategory,
            "unit" to cleanUnit,
            "costPrice" to costPrice,
            "sellPrice" to sellPrice,
            "minStock" to minStock,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
    var docPath = "users/$userId/products/$productId"
    return try {
      val uid = requireUserId(userId)
      require(productId.isNotBlank()) { "ID produk tidak valid" }
      val docRef = userDoc(uid).collection("products").document(productId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun recordStockIn(
    userId: String,
    productId: String,
    quantityAdded: Long,
    newUnitCost: Long?,
    note: String,
  ): Result<Unit> {
    var docPath = "users/$userId/products/$productId"
    return try {
      val uid = requireUserId(userId)
      require(productId.isNotBlank()) { "Produk harus dipilih" }
      require(quantityAdded in 1L..10_000_000L) { "Jumlah barang masuk harus minimal 1" }
      if (newUnitCost != null) {
        require(newUnitCost in 0L..1_000_000_000L) { "Harga beli tidak valid" }
      }
      val cleanNote = note.trim().take(160)

      val productRef = userDoc(uid).collection("products").document(productId)
      docPath = productRef.path
      val moveRef = userDoc(uid).collection("stock_movements").document()

      db.runTransaction { tx ->
          val snap = tx.get(productRef)
          if (!snap.exists()) {
            throw IllegalStateException("Produk tidak ditemukan")
          }
          val productName = snap.getString("name") ?: "Produk"
          val currentStock = snap.getLong("stock") ?: 0L
          val currentCost = snap.getLong("costPrice") ?: 0L
          val updatedStock = (currentStock + quantityAdded).coerceAtMost(10_000_000L)
          val effectiveCost = newUnitCost ?: currentCost

          val updateMap = mutableMapOf<String, Any>(
            "stock" to updatedStock,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          if (newUnitCost != null) {
            updateMap["costPrice"] = newUnitCost
          }
          tx.update(productRef, updateMap)

          tx.set(
            moveRef,
            mapOf(
              "userId" to uid,
              "productId" to productId,
              "productName" to productName,
              "movementType" to MovementType.IN.name,
              "quantityDelta" to quantityAdded,
              "stockAfter" to updatedStock,
              "unitCost" to effectiveCost,
              "note" to cleanNote.ifBlank { "Barang masuk" },
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun adjustStock(
    userId: String,
    productId: String,
    newStock: Long,
    note: String,
  ): Result<Unit> {
    var docPath = "users/$userId/products/$productId"
    return try {
      val uid = requireUserId(userId)
      require(productId.isNotBlank()) { "Produk harus dipilih" }
      require(newStock in 0L..10_000_000L) { "Stok baru tidak valid" }
      val cleanNote = note.trim().take(160)

      val productRef = userDoc(uid).collection("products").document(productId)
      docPath = productRef.path
      val moveRef = userDoc(uid).collection("stock_movements").document()

      db.runTransaction { tx ->
          val snap = tx.get(productRef)
          if (!snap.exists()) {
            throw IllegalStateException("Produk tidak ditemukan")
          }
          val productName = snap.getString("name") ?: "Produk"
          val currentStock = snap.getLong("stock") ?: 0L
          val currentCost = snap.getLong("costPrice") ?: 0L
          val delta = newStock - currentStock

          tx.update(
            productRef,
            mapOf(
              "stock" to newStock,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )

          tx.set(
            moveRef,
            mapOf(
              "userId" to uid,
              "productId" to productId,
              "productName" to productName,
              "movementType" to MovementType.ADJUST.name,
              "quantityDelta" to delta,
              "stockAfter" to newStock,
              "unitCost" to currentCost,
              "note" to cleanNote.ifBlank { "Penyesuaian stok" },
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun checkoutSale(
    userId: String,
    storeName: String,
    cartItems: List<CartItem>,
    paymentMethod: PaymentMethod,
    amountPaid: Long,
    customerName: String,
  ): Result<SaleTransaction> {
    var docPath = "users/$userId/transactions"
    return try {
      val uid = requireUserId(userId)
      require(cartItems.isNotEmpty()) { "Keranjang masih kosong" }
      require(cartItems.size <= 50) { "Maksimal 50 jenis barang per transaksi" }
      val cleanStoreName = storeName.trim().ifBlank { "Toko Saya" }.take(60)
      val cleanCustomer = customerName.trim().take(60)
      val invoiceNo = generateInvoiceNumber()

      val txRef = userDoc(uid).collection("transactions").document()
      docPath = txRef.path

      val completedTx =
        db.runTransaction { tx ->
            // Phase 1: Read ALL product documents first (Firestore requirement)
            val productRefs =
              cartItems.map { item ->
                userDoc(uid).collection("products").document(item.product.id)
              }
            val snapshots = productRefs.map { ref -> tx.get(ref) }

            val lineItems = mutableListOf<SaleLineItem>()
            val movementWrites = mutableListOf<Pair<String, Map<String, Any>>>()
            var totalAmount = 0L
            var totalCost = 0L

            for (i in cartItems.indices) {
              val cartItem = cartItems[i]
              val snap = snapshots[i]
              if (!snap.exists()) {
                throw IllegalStateException("Produk '${cartItem.product.name}' sudah dihapus.")
              }
              val name = snap.getString("name") ?: cartItem.product.name
              val unit = snap.getString("unit") ?: cartItem.product.unit
              val currentStock = snap.getLong("stock") ?: 0L
              val unitCost = snap.getLong("costPrice") ?: cartItem.product.costPrice
              val unitPrice = snap.getLong("sellPrice") ?: cartItem.product.sellPrice
              val qty = cartItem.quantity.toLong()

              if (qty <= 0L) {
                throw IllegalStateException("Jumlah '$name' tidak valid.")
              }
              if (currentStock < qty) {
                throw IllegalStateException(
                  "Stok '$name' tidak mencukupi (tersisa $currentStock $unit)."
                )
              }

              val subtotal = unitPrice * qty
              val subCost = unitCost * qty
              totalAmount += subtotal
              totalCost += subCost

              val newStock = currentStock - qty
              lineItems.add(
                SaleLineItem(
                  productId = snap.id,
                  productName = name,
                  unit = unit,
                  quantity = qty,
                  unitCost = unitCost,
                  unitPrice = unitPrice,
                  subtotal = subtotal,
                )
              )

              // Update product stock in real-time
              tx.update(
                productRefs[i],
                mapOf(
                  "stock" to newStock,
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )

              val moveId = userDoc(uid).collection("stock_movements").document().id
              movementWrites.add(
                moveId to
                  mapOf(
                    "userId" to uid,
                    "productId" to snap.id,
                    "productName" to name,
                    "movementType" to MovementType.OUT.name,
                    "quantityDelta" to -qty,
                    "stockAfter" to newStock,
                    "unitCost" to unitCost,
                    "note" to "Penjualan $invoiceNo",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                  )
              )
            }

            val effectivePaid =
              if (paymentMethod == PaymentMethod.TUNAI) amountPaid else totalAmount
            if (effectivePaid < totalAmount) {
              throw IllegalStateException("Jumlah bayar kurang dari total belanja.")
            }
            val change = (effectivePaid - totalAmount).coerceAtLeast(0L)
            val profit = totalAmount - totalCost

            val serializedItems =
              lineItems.map { item ->
                mapOf(
                  "productId" to item.productId,
                  "productName" to item.productName,
                  "unit" to item.unit,
                  "quantity" to item.quantity,
                  "unitCost" to item.unitCost,
                  "unitPrice" to item.unitPrice,
                  "subtotal" to item.subtotal,
                )
              }

            tx.set(
              txRef,
              mapOf(
                "userId" to uid,
                "invoiceNumber" to invoiceNo,
                "storeNameSnapshot" to cleanStoreName,
                "items" to serializedItems,
                "totalAmount" to totalAmount,
                "totalCost" to totalCost,
                "profit" to profit,
                "paymentMethod" to paymentMethod.name,
                "amountPaid" to effectivePaid,
                "changeAmount" to change,
                "customerName" to cleanCustomer,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )

            for ((moveId, movePayload) in movementWrites) {
              tx.set(userDoc(uid).collection("stock_movements").document(moveId), movePayload)
            }

            SaleTransaction(
              id = txRef.id,
              userId = uid,
              invoiceNumber = invoiceNo,
              storeNameSnapshot = cleanStoreName,
              items = lineItems,
              totalAmount = totalAmount,
              totalCost = totalCost,
              profit = profit,
              paymentMethod = paymentMethod.name,
              amountPaid = effectivePaid,
              changeAmount = change,
              customerName = cleanCustomer,
              createdAt = Timestamp.now(),
              updatedAt = Timestamp.now(),
            )
          }
          .await()

      Result.success(completedTx)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun seedStarterCatalog(userId: String): Result<Unit> {
    var docPath = "users/$userId/products"
    return try {
      val uid = requireUserId(userId)
      val starterItems =
        listOf(
          Triple("Kopi Susu Gula Aren", "Minuman", Triple("cup", 8000L, 18000L) to 30L),
          Triple("Es Teh Manis", "Minuman", Triple("gelas", 2000L, 6000L) to 45L),
          Triple("Air Mineral 600ml", "Minuman", Triple("botol", 2200L, 5000L) to 48L),
          Triple("Roti Bakar Cokelat Keju", "Makanan", Triple("porsi", 7500L, 16000L) to 20L),
          Triple("Indomie Goreng Spesial", "Makanan", Triple("porsi", 5500L, 13000L) to 25L),
          Triple("Minyak Goreng 1L", "Sembako", Triple("pouch", 15500L, 18500L) to 15L),
        )

      val batch = db.batch()
      for ((name, category, pricingAndStock) in starterItems) {
        val (unitAndPrices, stock) = pricingAndStock
        val (unit, cost, sell) = unitAndPrices
        val prodRef = userDoc(uid).collection("products").document()
        docPath = prodRef.path
        batch.set(
          prodRef,
          mapOf(
            "userId" to uid,
            "name" to name,
            "category" to category,
            "unit" to unit,
            "costPrice" to cost,
            "sellPrice" to sell,
            "stock" to stock,
            "minStock" to 5L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        val moveRef = userDoc(uid).collection("stock_movements").document()
        batch.set(
          moveRef,
          mapOf(
            "userId" to uid,
            "productId" to prodRef.id,
            "productName" to name,
            "movementType" to MovementType.IN.name,
            "quantityDelta" to stock,
            "stockAfter" to stock,
            "unitCost" to cost,
            "note" to "Stok awal contoh produk",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }
}
