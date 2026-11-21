package com.example

import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.util.formatCompactRupiah
import com.example.util.formatRupiah
import com.example.util.generateInvoiceNumber
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KasirUnitTest {
  @Test
  fun `formatRupiah formats positive and negative IDR values`() {
    assertEquals("Rp 18.000", formatRupiah(18_000L))
    assertEquals("Rp 0", formatRupiah(0L))
    assertEquals("-Rp 5.000", formatRupiah(-5_000L))
  }

  @Test
  fun `formatCompactRupiah formats millions and thousands`() {
    assertEquals("Rp 1,5 jt", formatCompactRupiah(1_500_000L))
    assertEquals("Rp 25 rb", formatCompactRupiah(25_000L))
  }

  @Test
  fun `enum safe deserialization falls back without throwing`() {
    assertEquals(PaymentMethod.QRIS, PaymentMethod.fromRaw("QRIS"))
    assertEquals(PaymentMethod.TUNAI, PaymentMethod.fromRaw("UNKNOWN_METHOD"))
    assertEquals(MovementType.OUT, MovementType.fromRaw("OUT"))
    assertEquals(MovementType.IN, MovementType.fromRaw(null))
  }

  @Test
  fun `generateInvoiceNumber produces INV prefix`() {
    val invoice = generateInvoiceNumber(Date(1700000000000L))
    assertTrue(invoice.startsWith("INV-"))
  }
}
