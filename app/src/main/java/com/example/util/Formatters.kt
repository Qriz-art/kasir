package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesiaLocale = Locale.forLanguageTag("id-ID")

fun formatRupiah(amount: Long): String {
  val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
  return if (amount < 0) {
    "-Rp ${formatter.format(kotlin.math.abs(amount))}"
  } else {
    "Rp ${formatter.format(amount)}"
  }
}

fun formatCompactRupiah(amount: Long): String {
  val abs = kotlin.math.abs(amount)
  val sign = if (amount < 0) "-" else ""
  return when {
    abs >= 1_000_000_000 -> "${sign}Rp ${String.format(indonesiaLocale, "%.1f M", abs / 1_000_000_000.0)}"
    abs >= 1_000_000 -> "${sign}Rp ${String.format(indonesiaLocale, "%.1f jt", abs / 1_000_000.0)}"
    abs >= 10_000 -> "${sign}Rp ${abs / 1_000} rb"
    else -> formatRupiah(amount)
  }
}

fun formatDateTime(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  return SimpleDateFormat("dd MMM yyyy, HH:mm", indonesiaLocale).format(date)
}

fun formatShortDate(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  return SimpleDateFormat("dd MMM", indonesiaLocale).format(date)
}

fun formatTimeOnly(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  return SimpleDateFormat("HH:mm", indonesiaLocale).format(date)
}

fun generateInvoiceNumber(now: Date = Date()): String {
  val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(now)
  return "INV-$stamp"
}
