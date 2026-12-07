package com.example.ui.camera

import android.net.Uri
import java.util.Locale

data class UpiQrPayment(
  val payload: String,
  val payeeId: String,
  val payeeName: String?,
  val amount: Double?
)

fun parseUpiQrPayment(payload: String): UpiQrPayment? {
  val value = payload.trim()
  if (value.isEmpty()) return null

  val uri = Uri.parse(value)
  val scheme = uri.scheme?.lowercase(Locale.ROOT)
  if (scheme != "upi" && scheme != "tg") return null
  if (uri.host?.lowercase(Locale.ROOT) !in setOf("pay", "payment")) return null

  val payeeId = uri.getQueryParameter("pa")
    ?.trim()
    ?.takeIf { it.contains('@') && it.none(Char::isWhitespace) }
    ?: return null

  val rawAmount = uri.getQueryParameter("am")
  val amount = rawAmount?.toDoubleOrNull()
  if (rawAmount != null && (amount == null || !amount.isFinite() || amount <= 0.0)) return null

  val payeeName = uri.getQueryParameter("pn")?.trim()?.takeIf(String::isNotEmpty)
  return UpiQrPayment(value, payeeId, payeeName, amount)
}
