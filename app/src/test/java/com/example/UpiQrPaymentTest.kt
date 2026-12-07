package com.example

import com.example.ui.camera.parseUpiQrPayment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpiQrPaymentTest {

  @Test
  fun `parses UPI payee name and amount from QR payload`() {
    val payment = parseUpiQrPayment(
      "upi://pay?pa=bluebottle%40tg&pn=Blue%20Bottle&am=42.50&cu=INR"
    )

    assertEquals("bluebottle@tg", payment?.payeeId)
    assertEquals("Blue Bottle", payment?.payeeName)
    assertEquals(42.50, payment?.amount ?: 0.0, 0.001)
  }

  @Test
  fun `accepts QR payments with no fixed amount`() {
    val payment = parseUpiQrPayment("upi://pay?pa=shop%40tg&pn=Demo%20Shop")

    assertEquals("shop@tg", payment?.payeeId)
    assertNull(payment?.amount)
  }

  @Test
  fun `continues to accept the app demo QR scheme`() {
    val payment = parseUpiQrPayment(
      "tg://pay?pa=merchant@tg&pn=TG%20Demo%20Store&am=125.00"
    )

    assertEquals("merchant@tg", payment?.payeeId)
    assertEquals("TG Demo Store", payment?.payeeName)
    assertEquals(125.00, payment?.amount ?: 0.0, 0.001)
  }

  @Test
  fun `rejects invalid schemes recipients and amounts`() {
    assertNull(parseUpiQrPayment("https://example.test/pay?pa=shop%40tg&am=10"))
    assertNull(parseUpiQrPayment("upi://pay?pa=invalid&am=10"))
    assertNull(parseUpiQrPayment("upi://pay?pa=shop%40tg&am=0"))
    assertNull(parseUpiQrPayment("upi://pay?pa=shop%40tg&am=not-a-number"))
  }
}
